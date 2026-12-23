package com.emedical.common;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/** Keeps uploaded files on disk under random names. The database stores only the name. */
@Component
public class FileStorage {

    public enum FileType {
        PDF("pdf", MediaType.APPLICATION_PDF, "%PDF-".getBytes(StandardCharsets.US_ASCII)),
        JPG("jpg", MediaType.IMAGE_JPEG, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
        PNG("png", MediaType.IMAGE_PNG, new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});

        private final String extension;
        private final MediaType mediaType;
        private final byte[] signature;

        FileType(String extension, MediaType mediaType, byte[] signature) {
            this.extension = extension;
            this.mediaType = mediaType;
            this.signature = signature;
        }

        private boolean matches(byte[] content) {
            if (content.length < signature.length) {
                return false;
            }
            for (int i = 0; i < signature.length; i++) {
                if (content[i] != signature[i]) {
                    return false;
                }
            }
            return true;
        }
    }

    public record StoredFile(String path, String originalName) {
    }

    private static final long MAX_BYTES = 5 * 1024 * 1024;

    private final Path root;

    public FileStorage(@Value("${emedical.storage.dir}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
    }

    /** Checks the real content, not the name or type that the browser claims. */
    public StoredFile store(MultipartFile file, Set<FileType> allowed) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Choose a file first.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.badRequest("The file is bigger than 5 MB. Choose a smaller one.");
        }
        try {
            byte[] content = file.getBytes();
            FileType type = allowed.stream().filter(candidate -> candidate.matches(content)).findFirst()
                    .orElseThrow(() -> ApiException.badRequest(allowed.size() == 1
                            ? "Upload a PDF file." : "Upload a PDF, JPG or PNG file."));
            String name = UUID.randomUUID() + "." + type.extension;
            Files.createDirectories(root);
            Path target = root.resolve(name);
            deleteIfRolledBack(target);
            Files.write(target, content);
            return new StoredFile(name, cleanName(file.getOriginalFilename(), type));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public ResponseEntity<Resource> download(String storedPath, String downloadName) {
        Path path = root.resolve(storedPath).normalize();
        if (!path.startsWith(root) || !Files.isRegularFile(path)) {
            throw ApiException.notFound("File");
        }
        MediaType type = MediaType.APPLICATION_OCTET_STREAM;
        for (FileType candidate : FileType.values()) {
            if (storedPath.endsWith("." + candidate.extension)) {
                type = candidate.mediaType;
            }
        }
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(downloadName, StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(path));
    }

    private static String cleanName(String original, FileType type) {
        String name = original == null ? "" : original.substring(
                Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1)
                .replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty()) {
            return "file." + type.extension;
        }
        return name.length() <= 255 ? name : name.substring(name.length() - 255);
    }

    private static void deleteIfRolledBack(Path target) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        Files.deleteIfExists(target);
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    }
                }
            }
        });
    }
}

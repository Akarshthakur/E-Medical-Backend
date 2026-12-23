package com.emedical;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.net.BindException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.SpringApplication;

/**
 * Starts the API with its own PostgreSQL and the demo people, so nothing has to be installed.
 * Run it with: mvnw spring-boot:test-run
 * The data stays in the .devdb folder. For local use only.
 */
public class DevServer {

    private static final Path DATA = Path.of(".devdb").toAbsolutePath();

    public static void main(String[] args) throws Exception {
        try (ServerSocket ignored = new ServerSocket(8080)) {
            stopLeftoverDatabase();
        } catch (BindException exception) {
            System.err.println("Port 8080 is busy. Is the server already running?");
            System.exit(1);
        }
        EmbeddedPostgres postgres = EmbeddedPostgres.builder()
                .setDataDirectory(DATA)
                .setCleanDataDirectory(false)
                .start();
        System.setProperty("spring.datasource.url", postgres.getJdbcUrl("postgres", "postgres"));
        System.setProperty("spring.datasource.username", "postgres");
        System.setProperty("spring.datasource.password", "postgres");
        if (System.getenv("JWT_SECRET") == null) {
            // A new secret at every start, so everyone has to log in again
            System.setProperty("emedical.jwt.secret", UUID.randomUUID() + "-" + UUID.randomUUID());
        }
        SpringApplication app = new SpringApplication(EmedicalApplication.class);
        app.setAdditionalProfiles("demo");
        app.run(args);
    }

    /**
     * If the last server was closed by force, its PostgreSQL is still running and blocks the data folder.
     * Process numbers are reused, so the start time must match too before anything is stopped.
     */
    private static void stopLeftoverDatabase() throws Exception {
        Path pidFile = DATA.resolve("postmaster.pid");
        if (!Files.exists(pidFile)) {
            return;
        }
        List<String> lines = Files.readAllLines(pidFile);
        long started = Long.parseLong(lines.get(2).trim());
        ProcessHandle database = ProcessHandle.of(Long.parseLong(lines.get(0).trim()))
                .filter(process -> process.info().command().orElse("").contains("postgres"))
                .filter(process -> process.info().startInstant()
                        .map(start -> Math.abs(start.getEpochSecond() - started) <= 10).orElse(false))
                .orElse(null);
        if (database == null) {
            return;
        }
        List<ProcessHandle> all = new ArrayList<>(database.descendants().toList());
        all.add(database);
        all.forEach(ProcessHandle::destroyForcibly);
        for (ProcessHandle process : all) {
            process.onExit().get(10, TimeUnit.SECONDS);
        }
    }
}

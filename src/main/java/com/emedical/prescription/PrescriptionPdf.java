package com.emedical.prescription;

import com.emedical.common.ApiException;
import com.emedical.common.HospitalTime;
import com.emedical.prescription.PrescriptionView.ItemView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Draws a prescription as a simple A4 PDF. */
@Component
public class PrescriptionPdf {

    private static final float MARGIN = 56;
    private static final float WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH).withZone(HospitalTime.ZONE);

    private record Line(String text, PDFont font, float size) {
        float height() {
            return size * 1.5f;
        }
    }

    public byte[] render(PrescriptionView prescription) {
        PDFont normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        List<Line> lines = new ArrayList<>();
        try {
            var visit = prescription.visit();
            add(lines, "Medora", bold, 20);
            add(lines, "Prescription", bold, 14);
            add(lines, " ", normal, 11);
            add(lines, visit.doctor().fullName() + ", " + visit.doctor().qualification(), bold, 11);
            add(lines, visit.doctor().department(), normal, 11);
            add(lines, "Date: " + DATE.format(prescription.createdAt()), normal, 11);
            add(lines, " ", normal, 11);
            add(lines, "Patient: " + visit.patientName(), normal, 11);
            add(lines, "UHID: " + visit.uhid(), normal, 11);
            add(lines, "Diagnosis: " + prescription.diagnosis(), normal, 11);
            add(lines, " ", normal, 11);
            add(lines, "Medicines", bold, 13);
            int number = 1;
            for (ItemView item : prescription.items()) {
                add(lines, number++ + ". " + item.medicineName(), bold, 11);
                add(lines, item.dosage() + ". Days: " + item.days() + ". Quantity: " + item.quantity(), normal, 11);
            }
            if (prescription.advice() != null && !prescription.advice().isBlank()) {
                add(lines, " ", normal, 11);
                add(lines, "Advice", bold, 13);
                add(lines, prescription.advice(), normal, 11);
            }
            return draw(lines);
        } catch (IllegalArgumentException exception) {
            // The built-in PDF fonts have no Hindi letters. Never drop or replace medical text silently.
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "PDF_TEXT",
                    "This prescription has letters that the PDF cannot show. Use the print button instead.");
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /** Splits long text into lines that fit the page. */
    private static void add(List<Line> lines, String text, PDFont font, float size) throws IOException {
        for (String paragraph : text.split("\\R")) {
            String current = "";
            for (String word : paragraph.replaceAll("\\p{Cntrl}", " ").split(" ")) {
                String rest = word;
                while (width(rest, font, size) > WIDTH) { // one very long word
                    int fits = rest.length() - 1;
                    while (width(rest.substring(0, fits), font, size) > WIDTH) {
                        fits--;
                    }
                    if (!current.isEmpty()) {
                        lines.add(new Line(current, font, size));
                        current = "";
                    }
                    lines.add(new Line(rest.substring(0, fits), font, size));
                    rest = rest.substring(fits);
                }
                String longer = current.isEmpty() ? rest : current + " " + rest;
                if (width(longer, font, size) > WIDTH) {
                    lines.add(new Line(current, font, size));
                    longer = rest;
                }
                current = longer;
            }
            lines.add(new Line(current, font, size));
        }
    }

    private static float width(String text, PDFont font, float size) throws IOException {
        return font.getStringWidth(text) / 1000 * size;
    }

    private static byte[] draw(List<Line> lines) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            int next = 0;
            while (next < lines.size()) {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                float y = PDRectangle.A4.getHeight() - MARGIN;
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    while (next < lines.size() && y - lines.get(next).height() > MARGIN) {
                        Line line = lines.get(next++);
                        y -= line.height();
                        content.beginText();
                        content.setFont(line.font(), line.size());
                        content.newLineAtOffset(MARGIN, y);
                        content.showText(line.text());
                        content.endText();
                    }
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}

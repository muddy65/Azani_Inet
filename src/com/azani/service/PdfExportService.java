package com.azani.service;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.Component;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates multi-page PDF 1.4 documents without external JAR dependencies.
 */
public final class PdfExportService {

    private static final float MARGIN = 36f;
    private static final float FOOTER_MARGIN = 36f;
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter FILE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private PdfExportService() {}

    /** Groups related label/value pairs rendered before a detail report table. */
    public static final class DetailSection {
        public final String heading;
        public final List<String[]> entries; // Each element is [label, value].

        public DetailSection(String heading, List<String[]> entries) {
            this.heading = heading;
            this.entries = entries;
        }
    }

    /** Prompts the user to pick a destination .pdf file and confirms before overwriting. */
    public static Path choosePdfDestination(Component parent, String suggestedTitle) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save Report as PDF");
        chooser.setFileFilter(new FileNameExtensionFilter("PDF Documents (*.pdf)", "pdf"));

        String safeBase = suggestedTitle.replaceAll("[^A-Za-z0-9._-]+", "_").replaceAll("^_+|_+$", "");
        if (safeBase.isEmpty()) safeBase = "Azani_Report";
        String defaultName = safeBase + "_" + LocalDateTime.now().format(FILE_DATE_FORMAT) + ".pdf";
        chooser.setSelectedFile(new File(defaultName));

        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        File selected = chooser.getSelectedFile();
        if (!selected.getName().toLowerCase().endsWith(".pdf")) {
            selected = new File(selected.getParentFile(), selected.getName() + ".pdf");
        }

        if (selected.exists()) {
            int overwrite = JOptionPane.showConfirmDialog(
                    parent,
                    "File \"" + selected.getName() + "\" already exists. Overwrite it?",
                    "Confirm Overwrite",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (overwrite != JOptionPane.YES_OPTION) {
                return null;
            }
        }
        return selected.toPath();
    }

    /** Extracts column headers and string rows from a Swing table model. */
    public static String[] extractHeaders(DefaultTableModel model) {
        String[] headers = new String[model.getColumnCount()];
        for (int c = 0; c < model.getColumnCount(); c++) {
            headers[c] = model.getColumnName(c);
        }
        return headers;
    }

    /** Extracts displayable cell strings from a Swing table model. */
    public static List<String[]> extractRows(DefaultTableModel model) {
        List<String[]> rows = new ArrayList<>(model.getRowCount());
        int cols = model.getColumnCount();
        for (int r = 0; r < model.getRowCount(); r++) {
            String[] row = new String[cols];
            for (int c = 0; c < cols; c++) {
                Object val = model.getValueAt(r, c);
                row[c] = val == null ? "" : String.valueOf(val);
            }
            rows.add(row);
        }
        return rows;
    }

    /** Exports a standard report table to PDF (automatically uses landscape for wide tables). */
    public static void exportTableReport(Path outputFile, String title, String subtitle,
                                         String[] headers, List<String[]> rows) throws IOException {
        boolean landscape = headers.length >= 6;
        float pageWidth = landscape ? 842f : 595f;
        float pageHeight = landscape ? 595f : 842f;

        PdfDocumentBuilder doc = new PdfDocumentBuilder(pageWidth, pageHeight);
        doc.drawReportHeader(title, subtitle);
        doc.drawTable(headers, rows, null);
        doc.writeTo(outputFile);
    }

    /** Exports an institution detail summary followed by a small payments table to PDF. */
    public static void exportDetailsAndTableReport(Path outputFile, String title, String subtitle,
                                                   List<DetailSection> sections, String tableHeading,
                                                   String[] headers, List<String[]> rows,
                                                   String footerSummary) throws IOException {
        PdfDocumentBuilder doc = new PdfDocumentBuilder(595f, 842f);
        doc.drawReportHeader(title, subtitle);

        if (sections != null) {
            for (DetailSection section : sections) {
                doc.drawDetailSection(section);
            }
        }

        if (tableHeading != null && !tableHeading.isBlank()) {
            doc.drawSectionHeading(tableHeading);
        }
        doc.drawTable(headers, rows, footerSummary);
        doc.writeTo(outputFile);
    }

    /** Stateful page-layout and PDF 1.4 stream writer. */
    private static final class PdfDocumentBuilder {
        private final float pageWidth;
        private final float pageHeight;
        private final float contentWidth;
        private final List<StringBuilder> pages = new ArrayList<>();
        private StringBuilder currentPage;
        private float cursorY;

        PdfDocumentBuilder(float pageWidth, float pageHeight) {
            this.pageWidth = pageWidth;
            this.pageHeight = pageHeight;
            this.contentWidth = pageWidth - 2 * MARGIN;
            startNewPage();
        }

        private void startNewPage() {
            currentPage = new StringBuilder();
            pages.add(currentPage);
            cursorY = pageHeight - MARGIN;
        }

        private void ensureSpace(float requiredHeight) {
            if (cursorY - requiredHeight < FOOTER_MARGIN + 14f) {
                startNewPage();
            }
        }

        void drawReportHeader(String title, String subtitle) {
            // Top accent rule
            currentPage.append(String.format("0.055 0.647 0.914 rg %.2f %.2f %.2f 3 re f\n",
                    MARGIN, cursorY - 3f, contentWidth));
            cursorY -= 22f;

            drawText(MARGIN, cursorY, 17f, true, 0.059f, 0.090f, 0.165f, title);
            cursorY -= 16f;

            String generatedLine = "Generated: " + LocalDateTime.now().format(TIMESTAMP_FORMAT)
                    + (subtitle != null && !subtitle.isBlank() ? "   |   " + subtitle : "");
            drawText(MARGIN, cursorY, 9f, false, 0.392f, 0.455f, 0.545f, generatedLine);
            cursorY -= 10f;

            currentPage.append(String.format("0.886 0.910 0.941 RG 0.7 w %.2f %.2f m %.2f %.2f l S\n",
                    MARGIN, cursorY, MARGIN + contentWidth, cursorY));
            cursorY -= 16f;
        }

        void drawSectionHeading(String heading) {
            ensureSpace(26f);
            drawText(MARGIN, cursorY, 11f, true, 0.055f, 0.647f, 0.914f, heading);
            cursorY -= 6f;
            currentPage.append(String.format("0.886 0.910 0.941 RG 0.5 w %.2f %.2f m %.2f %.2f l S\n",
                    MARGIN, cursorY, MARGIN + contentWidth, cursorY));
            cursorY -= 12f;
        }

        void drawDetailSection(DetailSection section) {
            drawSectionHeading(section.heading);
            float colWidth = (contentWidth - 16f) / 2f;
            float fontSize = 9.5f;
            float lineHeight = 13f;

            // Render entries two per row in a clean label/value grid.
            for (int i = 0; i < section.entries.size(); i += 2) {
                String[] left = section.entries.get(i);
                String[] right = (i + 1 < section.entries.size()) ? section.entries.get(i + 1) : null;

                List<String> leftLines = wrapText(left[1], colWidth - 98f, fontSize, false);
                List<String> rightLines = right == null
                        ? List.of()
                        : wrapText(right[1], colWidth - 98f, fontSize, false);
                int maxLines = Math.max(1, Math.max(leftLines.size(), rightLines.size()));
                float rowHeight = maxLines * lineHeight + 5f;

                ensureSpace(rowHeight);

                drawKeyValueCell(MARGIN, cursorY, left[0], leftLines, fontSize, lineHeight);
                if (right != null) {
                    drawKeyValueCell(MARGIN + colWidth + 16f, cursorY, right[0], rightLines, fontSize, lineHeight);
                }
                cursorY -= rowHeight;
            }
            cursorY -= 8f;
        }

        private void drawKeyValueCell(float x, float y, String label, List<String> valueLines,
                                      float fontSize, float lineHeight) {
            drawText(x, y, fontSize, true, 0.392f, 0.455f, 0.545f, label + ":");
            float valX = x + 98f;
            for (int l = 0; l < valueLines.size(); l++) {
                drawText(valX, y - l * lineHeight, fontSize, false, 0.059f, 0.090f, 0.165f, valueLines.get(l));
            }
        }

        void drawTable(String[] headers, List<String[]> rows, String footerSummary) {
            if (headers == null || headers.length == 0) return;

            float[] colWidths = computeColumnWidths(headers, rows, contentWidth);
            float headerFontSize = headers.length >= 8 ? 8f : 9f;
            float cellFontSize = headers.length >= 8 ? 7.8f : 8.5f;
            float lineHeight = cellFontSize + 3.2f;
            float cellPaddingX = 5f;
            float cellPaddingY = 5f;

            drawTableHeaderRow(headers, colWidths, headerFontSize, cellPaddingX, cellPaddingY);

            if (rows == null || rows.isEmpty()) {
                float emptyHeight = 24f;
                ensureSpace(emptyHeight);
                currentPage.append(String.format("0.886 0.910 0.941 RG 0.5 w %.2f %.2f %.2f %.2f re S\n",
                        MARGIN, cursorY - emptyHeight, contentWidth, emptyHeight));
                drawText(MARGIN + 8f, cursorY - 15f, cellFontSize, false, 0.392f, 0.455f, 0.545f,
                        "No records found.");
                cursorY -= emptyHeight;
            } else {
                for (int r = 0; r < rows.size(); r++) {
                    String[] row = rows.get(r);
                    List<List<String>> wrappedCells = new ArrayList<>(headers.length);
                    int maxLines = 1;
                    for (int c = 0; c < headers.length; c++) {
                        String val = c < row.length && row[c] != null ? row[c] : "";
                        List<String> lines = wrapText(val, Math.max(18f, colWidths[c] - 2 * cellPaddingX), cellFontSize, false);
                        wrappedCells.add(lines);
                        maxLines = Math.max(maxLines, lines.size());
                    }

                    float rowHeight = maxLines * lineHeight + 2 * cellPaddingY;
                    if (cursorY - rowHeight < FOOTER_MARGIN + 14f) {
                        startNewPage();
                        drawTableHeaderRow(headers, colWidths, headerFontSize, cellPaddingX, cellPaddingY);
                    }

                    // Alternate row tint for readability.
                    if (r % 2 == 1) {
                        currentPage.append(String.format("0.973 0.980 0.988 rg %.2f %.2f %.2f %.2f re f\n",
                                MARGIN, cursorY - rowHeight, contentWidth, rowHeight));
                    }

                    float x = MARGIN;
                    for (int c = 0; c < headers.length; c++) {
                        List<String> lines = wrappedCells.get(c);
                        for (int l = 0; l < lines.size(); l++) {
                            float textY = cursorY - cellPaddingY - cellFontSize - l * lineHeight + 1.5f;
                            drawText(x + cellPaddingX, textY, cellFontSize, false, 0.059f, 0.090f, 0.165f, lines.get(l));
                        }
                        x += colWidths[c];
                    }

                    // Bottom horizontal border
                    currentPage.append(String.format("0.886 0.910 0.941 RG 0.4 w %.2f %.2f m %.2f %.2f l S\n",
                            MARGIN, cursorY - rowHeight, MARGIN + contentWidth, cursorY - rowHeight));
                    cursorY -= rowHeight;
                }
            }

            if (footerSummary != null && !footerSummary.isBlank()) {
                cursorY -= 12f;
                ensureSpace(18f);
                drawText(MARGIN, cursorY, 10f, true, 0.059f, 0.090f, 0.165f, footerSummary);
                cursorY -= 14f;
            }
        }

        private void drawTableHeaderRow(String[] headers, float[] colWidths, float fontSize,
                                        float paddingX, float paddingY) {
            float lineHeight = fontSize + 3f;
            List<List<String>> wrappedHeaders = new ArrayList<>(headers.length);
            int maxLines = 1;
            for (int c = 0; c < headers.length; c++) {
                List<String> lines = wrapText(headers[c], Math.max(18f, colWidths[c] - 2 * paddingX), fontSize, true);
                wrappedHeaders.add(lines);
                maxLines = Math.max(maxLines, lines.size());
            }
            float rowHeight = maxLines * lineHeight + 2 * paddingY;
            ensureSpace(rowHeight + 16f);

            // Dark navy header background matching the dashboard theme.
            currentPage.append(String.format("0.102 0.125 0.173 rg %.2f %.2f %.2f %.2f re f\n",
                    MARGIN, cursorY - rowHeight, contentWidth, rowHeight));

            float x = MARGIN;
            for (int c = 0; c < headers.length; c++) {
                List<String> lines = wrappedHeaders.get(c);
                for (int l = 0; l < lines.size(); l++) {
                    float textY = cursorY - paddingY - fontSize - l * lineHeight + 1.5f;
                    drawText(x + paddingX, textY, fontSize, true, 1f, 1f, 1f, lines.get(l));
                }
                x += colWidths[c];
            }
            cursorY -= rowHeight;
        }

        private float[] computeColumnWidths(String[] headers, List<String[]> rows, float totalWidth) {
            int cols = headers.length;
            float[] weights = new float[cols];
            for (int c = 0; c < cols; c++) {
                weights[c] = Math.max(4f, headers[c].length() * 1.1f);
            }
            if (rows != null) {
                for (String[] row : rows) {
                    for (int c = 0; c < cols && c < row.length; c++) {
                        int len = row[c] == null ? 0 : Math.min(34, row[c].length());
                        weights[c] = Math.max(weights[c], len);
                    }
                }
            }
            float sum = 0f;
            for (float w : weights) sum += w;
            float[] widths = new float[cols];
            float minCol = Math.min(42f, totalWidth / cols);
            float remaining = totalWidth;
            for (int c = 0; c < cols; c++) {
                widths[c] = Math.max(minCol, totalWidth * (weights[c] / sum));
                remaining -= widths[c];
            }
            // Normalize if minCol clamping pushed the sum above totalWidth.
            if (Math.abs(remaining) > 0.5f) {
                float actualSum = totalWidth - remaining;
                for (int c = 0; c < cols; c++) {
                    widths[c] = widths[c] * (totalWidth / actualSum);
                }
            }
            return widths;
        }

        private void drawText(float x, float y, float fontSize, boolean bold,
                              float r, float g, float b, String text) {
            String safe = escapePdfText(sanitizeText(text));
            currentPage.append(String.format("BT /%s %.2f Tf %.3f %.3f %.3f rg %.2f %.2f Td (%s) Tj ET\n",
                    bold ? "F2" : "F1", fontSize, r, g, b, x, y, safe));
        }

        private List<String> wrapText(String text, float maxWidth, float fontSize, boolean bold) {
            String clean = sanitizeText(text);
            if (clean.isEmpty()) return List.of("");

            List<String> lines = new ArrayList<>();
            String[] words = clean.split("\\s+");
            StringBuilder line = new StringBuilder();
            for (String word : words) {
                if (line.isEmpty()) {
                    if (estimateWidth(word, fontSize, bold) <= maxWidth) {
                        line.append(word);
                    } else {
                        appendBrokenWord(lines, line, word, maxWidth, fontSize, bold);
                    }
                } else {
                    String candidate = line + " " + word;
                    if (estimateWidth(candidate, fontSize, bold) <= maxWidth) {
                        line.append(' ').append(word);
                    } else {
                        lines.add(line.toString());
                        line.setLength(0);
                        if (estimateWidth(word, fontSize, bold) <= maxWidth) {
                            line.append(word);
                        } else {
                            appendBrokenWord(lines, line, word, maxWidth, fontSize, bold);
                        }
                    }
                }
            }
            if (!line.isEmpty()) lines.add(line.toString());
            return lines.isEmpty() ? List.of("") : lines;
        }

        private void appendBrokenWord(List<String> lines, StringBuilder current, String word,
                                      float maxWidth, float fontSize, boolean bold) {
            for (int i = 0; i < word.length(); i++) {
                char ch = word.charAt(i);
                if (estimateWidth(current.toString() + ch, fontSize, bold) > maxWidth && !current.isEmpty()) {
                    lines.add(current.toString());
                    current.setLength(0);
                }
                current.append(ch);
            }
        }

        private float estimateWidth(String text, float fontSize, boolean bold) {
            float factor = bold ? 1.07f : 1.0f;
            float width = 0f;
            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                if (ch == 'i' || ch == 'l' || ch == 'I' || ch == '.' || ch == ',' || ch == ':' || ch == ' ') {
                    width += 0.28f;
                } else if (ch == 'W' || ch == 'M' || ch == 'm' || ch == 'w' || ch == '@') {
                    width += 0.78f;
                } else if (Character.isUpperCase(ch)) {
                    width += 0.62f;
                } else {
                    width += 0.52f;
                }
            }
            return width * fontSize * factor;
        }

        private String sanitizeText(String text) {
            if (text == null) return "";
            String normalized = text
                    .replace('\u2014', '-') // em dash
                    .replace('\u2013', '-') // en dash
                    .replace('\u2026', '.') // ellipsis
                    .replace('\u2018', '\'')
                    .replace('\u2019', '\'')
                    .replace('\u201C', '"')
                    .replace('\u201D', '"')
                    .replace('\n', ' ')
                    .replace('\r', ' ');
            StringBuilder sb = new StringBuilder(normalized.length());
            for (int i = 0; i < normalized.length(); i++) {
                char ch = normalized.charAt(i);
                sb.append((ch >= 32 && ch <= 126) ? ch : ' ');
            }
            return sb.toString().trim();
        }

        private String escapePdfText(String text) {
            return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
        }

        void writeTo(Path outputFile) throws IOException {
            int totalPages = pages.size();
            for (int i = 0; i < totalPages; i++) {
                currentPage = pages.get(i);
                String footerLeft = "Azani ISP Management System";
                String footerRight = "Page " + (i + 1) + " of " + totalPages;
                drawText(MARGIN, 20f, 8.5f, false, 0.392f, 0.455f, 0.545f, footerLeft);
                float rightX = pageWidth - MARGIN - estimateWidth(footerRight, 8.5f, false);
                drawText(rightX, 20f, 8.5f, false, 0.392f, 0.455f, 0.545f, footerRight);
            }

            List<byte[]> objects = new ArrayList<>();
            StringBuilder kids = new StringBuilder();
            for (int i = 0; i < totalPages; i++) {
                int pageObjId = 6 + i * 2;
                kids.append(pageObjId).append(" 0 R ");
            }

            // 1: Catalog, 2: Pages, 3: Helvetica, 4: Helvetica-Bold
            objects.add("<< /Type /Catalog /Pages 2 0 R >>\n".getBytes(StandardCharsets.ISO_8859_1));
            objects.add(("<< /Type /Pages /Kids [ " + kids + "] /Count " + totalPages + " >>\n")
                    .getBytes(StandardCharsets.ISO_8859_1));
            objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>\n"
                    .getBytes(StandardCharsets.ISO_8859_1));
            objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>\n"
                    .getBytes(StandardCharsets.ISO_8859_1));

            for (int i = 0; i < totalPages; i++) {
                byte[] streamBytes = pages.get(i).toString().getBytes(StandardCharsets.ISO_8859_1);
                String contentObj = "<< /Length " + streamBytes.length + " >>\nstream\n"
                        + pages.get(i) + "endstream\n";
                objects.add(contentObj.getBytes(StandardCharsets.ISO_8859_1));

                int contentObjId = 5 + i * 2;
                String pageObj = String.format(
                        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %.0f %.0f] "
                                + "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents %d 0 R >>\n",
                        pageWidth, pageHeight, contentObjId);
                objects.add(pageObj.getBytes(StandardCharsets.ISO_8859_1));
            }

            ByteArrayOutputStream pdf = new ByteArrayOutputStream();
            pdf.write("%PDF-1.4\n".getBytes(StandardCharsets.ISO_8859_1));

            List<Integer> offsets = new ArrayList<>(objects.size());
            for (int i = 0; i < objects.size(); i++) {
                offsets.add(pdf.size());
                String header = (i + 1) + " 0 obj\n";
                pdf.write(header.getBytes(StandardCharsets.ISO_8859_1));
                pdf.write(objects.get(i));
                pdf.write("endobj\n".getBytes(StandardCharsets.ISO_8859_1));
            }

            int xrefOffset = pdf.size();
            StringBuilder xref = new StringBuilder();
            xref.append("xref\n0 ").append(objects.size() + 1).append("\n");
            xref.append("0000000000 65535 f \n");
            for (int offset : offsets) {
                xref.append(String.format("%010d 00000 n \n", offset));
            }
            xref.append("trailer\n<< /Size ").append(objects.size() + 1).append(" /Root 1 0 R >>\n");
            xref.append("startxref\n").append(xrefOffset).append("\n%%EOF\n");
            pdf.write(xref.toString().getBytes(StandardCharsets.ISO_8859_1));

            if (outputFile.getParent() != null) {
                Files.createDirectories(outputFile.getParent());
            }
            Files.write(outputFile, pdf.toByteArray());
        }
    }
}

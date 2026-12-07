package com.notatoko;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Menulis file .xlsx (zip berisi XML) tanpa library tambahan. */
final class XlsxExporter {

    private static final String HEAD =
            "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";
    private static final String MAIN =
            "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String REL =
            "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String PKG_REL =
            "http://schemas.openxmlformats.org/package/2006/relationships";
    private static final String TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.";

    // Indeks gaya, sesuai urutan cellXfs di styles()
    private static final int TITLE = 1;
    private static final int SUBTITLE = 2;
    private static final int HEADER = 3;
    private static final int HEADER_TOTAL = 4;
    private static final int TEXT = 5;
    private static final int NUMBER = 6;
    private static final int TEXT_BAND = 7;
    private static final int NUMBER_BAND = 8;

    private XlsxExporter() { }

    static void write(PoReport report, OutputStream out) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            put(zip, "[Content_Types].xml", HEAD
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"" + TYPE + "sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"" + TYPE + "worksheet+xml\"/>"
                    + "<Override PartName=\"/xl/styles.xml\" ContentType=\"" + TYPE + "styles+xml\"/>"
                    + "</Types>");
            put(zip, "_rels/.rels", HEAD
                    + "<Relationships xmlns=\"" + PKG_REL + "\">"
                    + "<Relationship Id=\"rId1\" Type=\"" + REL + "/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");
            put(zip, "xl/workbook.xml", HEAD
                    + "<workbook xmlns=\"" + MAIN + "\" xmlns:r=\"" + REL + "\">"
                    + "<sheets><sheet name=\"Rekap PO\" sheetId=\"1\" r:id=\"rId1\"/></sheets>"
                    + "</workbook>");
            put(zip, "xl/_rels/workbook.xml.rels", HEAD
                    + "<Relationships xmlns=\"" + PKG_REL + "\">"
                    + "<Relationship Id=\"rId1\" Type=\"" + REL + "/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                    + "<Relationship Id=\"rId2\" Type=\"" + REL + "/styles\" Target=\"styles.xml\"/>"
                    + "</Relationships>");
            put(zip, "xl/styles.xml", styles());
            put(zip, "xl/worksheets/sheet1.xml", sheet(report));
        }
    }

    private static String sheet(PoReport report) {
        int n = report.outlets.size();
        String lastOutlet = column(n);
        String totalCol = column(n + 1);
        String butirCol = column(n + 2);

        StringBuilder x = new StringBuilder(HEAD);
        x.append("<worksheet xmlns=\"").append(MAIN).append("\">")
                .append("<sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr>")
                .append("<sheetViews><sheetView workbookViewId=\"0\" showGridLines=\"0\"/></sheetViews>")
                .append("<cols>")
                .append(width(1, 1, 18))
                .append(width(2, n + 1, 17))
                .append(width(n + 2, n + 2, 24))
                .append(width(n + 3, n + 3, 18))
                .append("</cols><sheetData>");

        x.append("<row r=\"1\" ht=\"22\" customHeight=\"1\">")
                .append(text("A1", PoReport.TITLE, TITLE)).append("</row>");
        x.append("<row r=\"2\">").append(text("A2", PoReport.SUBTITLE, SUBTITLE)).append("</row>");

        x.append("<row r=\"4\" ht=\"34\" customHeight=\"1\">")
                .append(text("A4", PoReport.COL_PRODUCT, HEADER));
        for (int i = 0; i < n; i++) {
            x.append(text(column(i + 1) + 4, report.outlets.get(i), HEADER));
        }
        x.append(text(totalCol + 4, PoReport.COL_TOTAL, HEADER_TOTAL))
                .append(text(butirCol + 4, PoReport.COL_BUTIR, HEADER_TOTAL))
                .append("</row>");

        for (EggProduct p : EggProduct.values()) {
            int row = 5 + p.ordinal();
            boolean band = p.ordinal() % 2 == 1;
            int textStyle = band ? TEXT_BAND : TEXT;
            int numberStyle = band ? NUMBER_BAND : NUMBER;

            x.append("<row r=\"").append(row).append("\" ht=\"18\" customHeight=\"1\">")
                    .append(text("A" + row, p.displayName, textStyle));
            for (int i = 0; i < n; i++) {
                x.append("<c r=\"").append(column(i + 1)).append(row)
                        .append("\" s=\"").append(numberStyle).append("\"><v>")
                        .append(report.qty(p, i)).append("</v></c>");
            }
            long total = report.total(p);
            x.append(formula(totalCol + row, "SUM(B" + row + ":" + lastOutlet + row + ")",
                    total, numberStyle));
            if (p.hasButir()) {
                x.append(formula(butirCol + row, totalCol + row + "*" + p.butirPerQty,
                        total * p.butirPerQty, numberStyle));
            } else {
                x.append("<c r=\"").append(butirCol).append(row)
                        .append("\" s=\"").append(numberStyle).append("\"/>");
            }
            x.append("</row>");
        }

        x.append("</sheetData>")
                .append("<pageMargins left=\"0.3\" right=\"0.3\" top=\"0.5\" bottom=\"0.5\" header=\"0.2\" footer=\"0.2\"/>")
                .append("<pageSetup paperSize=\"9\" orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/>")
                .append("</worksheet>");
        return x.toString();
    }

    private static String styles() {
        StringBuilder x = new StringBuilder(HEAD);
        x.append("<styleSheet xmlns=\"").append(MAIN).append("\">")
                .append("<fonts count=\"5\">")
                .append(font("", 11, "FF000000"))
                .append(font("<b/>", 15, "FF1F4E78"))
                .append(font("<i/>", 10, "FF595959"))
                .append(font("<b/>", 11, "FFFFFFFF"))
                .append(font("", 11, "FF000000"))
                .append("</fonts>")
                .append("<fills count=\"5\">")
                .append("<fill><patternFill patternType=\"none\"/></fill>")
                .append("<fill><patternFill patternType=\"gray125\"/></fill>")
                .append(fill("FF1F4E78"))
                .append(fill("FF2F5597"))
                .append(fill("FFF2F4F9"))
                .append("</fills>")
                .append("<borders count=\"2\"><border/><border>")
                .append("<left style=\"thin\"><color rgb=\"FFD0D5DD\"/></left>")
                .append("<right style=\"thin\"><color rgb=\"FFD0D5DD\"/></right>")
                .append("<top style=\"thin\"><color rgb=\"FFD0D5DD\"/></top>")
                .append("<bottom style=\"thin\"><color rgb=\"FFD0D5DD\"/></bottom>")
                .append("</border></borders>")
                .append("<cellStyleXfs count=\"1\"><xf/></cellStyleXfs>")
                .append("<cellXfs count=\"9\">")
                .append(xf(0, 0, 0, 0, ""))
                .append(xf(1, 0, 0, 0, ""))
                .append(xf(2, 0, 0, 0, ""))
                .append(xf(3, 2, 1, 0, "center"))
                .append(xf(3, 3, 1, 0, "center"))
                .append(xf(4, 0, 1, 0, ""))
                .append(xf(4, 0, 1, 3, ""))
                .append(xf(4, 4, 1, 0, ""))
                .append(xf(4, 4, 1, 3, ""))
                .append("</cellXfs>")
                .append("<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>")
                .append("</styleSheet>");
        return x.toString();
    }

    private static String font(String flags, int size, String color) {
        return "<font>" + flags + "<sz val=\"" + size + "\"/><color rgb=\"" + color
                + "\"/><name val=\"Calibri\"/></font>";
    }

    private static String fill(String color) {
        return "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"" + color
                + "\"/></patternFill></fill>";
    }

    private static String xf(int font, int fill, int border, int numFmt, String align) {
        String alignment = align.isEmpty()
                ? "<alignment vertical=\"center\"/>"
                : "<alignment horizontal=\"" + align + "\" vertical=\"center\" wrapText=\"1\"/>";
        return "<xf numFmtId=\"" + numFmt + "\" fontId=\"" + font + "\" fillId=\"" + fill
                + "\" borderId=\"" + border + "\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\""
                + " applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">" + alignment + "</xf>";
    }

    private static String width(int from, int to, int width) {
        return "<col min=\"" + from + "\" max=\"" + to + "\" width=\"" + width
                + "\" customWidth=\"1\"/>";
    }

    private static String text(String ref, String value, int style) {
        return "<c r=\"" + ref + "\" s=\"" + style + "\" t=\"inlineStr\"><is><t>"
                + escape(value) + "</t></is></c>";
    }

    private static String formula(String ref, String formula, long value, int style) {
        return "<c r=\"" + ref + "\" s=\"" + style + "\"><f>" + formula + "</f><v>"
                + value + "</v></c>";
    }

    /** 0 = A, 25 = Z, 26 = AA. */
    private static String column(int index) {
        StringBuilder name = new StringBuilder();
        for (int i = index; i >= 0; i = i / 26 - 1) {
            name.insert(0, (char) ('A' + i % 26));
        }
        return name.toString();
    }

    private static String escape(String s) {
        return s.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "")
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}

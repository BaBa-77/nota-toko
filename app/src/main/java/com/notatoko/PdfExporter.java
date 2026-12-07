package com.notatoko;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.text.NumberFormat;
import java.util.Locale;

/** PDF A4 mendatar. Maksimal 10 outlet per halaman; kolom total ada di halaman terakhir. */
final class PdfExporter {

    private static final int PAGE_W = 842;
    private static final int PAGE_H = 595;
    private static final int MARGIN = 24;
    private static final int PER_PAGE = 10;
    private static final float PRODUCT_W = 90;
    private static final float TOTAL_W = 80;
    private static final float HEADER_H = 38;
    private static final float ROW_H = 20;

    private static final int NAVY = 0xFF1F4E78;
    private static final int BLUE = 0xFF2F5597;
    private static final int BAND = 0xFFF2F4F9;
    private static final int GRID = 0xFFD0D5DD;

    private PdfExporter() { }

    static void write(PoReport report, OutputStream out) throws IOException {
        PdfDocument doc = new PdfDocument();
        try {
            int n = report.outlets.size();
            int pages = Math.max(1, (n + PER_PAGE - 1) / PER_PAGE);
            for (int page = 0; page < pages; page++) {
                PdfDocument.Page p = doc.startPage(
                        new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, page + 1).create());
                int from = page * PER_PAGE;
                int to = Math.min(n, from + PER_PAGE);
                draw(p.getCanvas(), report, from, to, page == pages - 1, page + 1, pages);
                doc.finishPage(p);
            }
            doc.writeTo(out);
        } finally {
            doc.close();
        }
    }

    private static void draw(Canvas canvas, PoReport report, int from, int to,
                             boolean withTotals, int page, int pages) {
        canvas.drawText(PoReport.TITLE, MARGIN, 40, paint(15, NAVY, Typeface.BOLD));
        canvas.drawText(PoReport.SUBTITLE, MARGIN, 56, paint(9, 0xFF595959, Typeface.ITALIC));
        if (pages > 1) {
            canvas.drawText("Halaman " + page + " / " + pages, PAGE_W - MARGIN - 70, 40,
                    paint(9, 0xFF595959, Typeface.NORMAL));
        }

        float outletW = (PAGE_W - 2 * MARGIN - PRODUCT_W - 2 * TOTAL_W) / PER_PAGE;
        float y = 74;
        float x = MARGIN;

        x += header(canvas, PoReport.COL_PRODUCT, x, y, PRODUCT_W, NAVY);
        for (int i = from; i < to; i++) {
            x += header(canvas, report.outlets.get(i), x, y, outletW, NAVY);
        }
        if (withTotals) {
            x += header(canvas, PoReport.COL_TOTAL, x, y, TOTAL_W, BLUE);
            header(canvas, PoReport.COL_BUTIR, x, y, TOTAL_W, BLUE);
        }
        y += HEADER_H;

        NumberFormat number = NumberFormat.getIntegerInstance(Locale.US);
        for (EggProduct product : EggProduct.values()) {
            int fill = product.ordinal() % 2 == 1 ? BAND : 0xFFFFFFFF;
            x = MARGIN;
            x += cell(canvas, product.displayName, x, y, PRODUCT_W, fill, false);
            for (int i = from; i < to; i++) {
                x += cell(canvas, number.format(report.qty(product, i)), x, y, outletW, fill, true);
            }
            if (withTotals) {
                long total = report.total(product);
                x += cell(canvas, number.format(total), x, y, TOTAL_W, fill, true);
                String butir = product.hasButir()
                        ? number.format(total * product.butirPerQty) : "";
                cell(canvas, butir, x, y, TOTAL_W, fill, true);
            }
            y += ROW_H;
        }
    }

    private static float header(Canvas canvas, String text, float x, float y, float w, int fill) {
        box(canvas, x, y, w, HEADER_H, fill);
        TextPaint paint = new TextPaint(paint(8, 0xFFFFFFFF, Typeface.BOLD));
        int width = (int) w - 4;
        StaticLayout layout = StaticLayout.Builder
                .obtain(text, 0, text.length(), paint, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(3)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build();
        canvas.save();
        canvas.clipRect(x, y, x + w, y + HEADER_H);
        canvas.translate(x + 2, y + Math.max(2, (HEADER_H - layout.getHeight()) / 2));
        layout.draw(canvas);
        canvas.restore();
        return w;
    }

    private static float cell(Canvas canvas, String text, float x, float y, float w,
                              int fill, boolean alignRight) {
        box(canvas, x, y, w, ROW_H, fill);
        Paint paint = paint(9, 0xFF000000, Typeface.NORMAL);
        // Angka yang sangat besar dikecilkan agar tetap muat di kolom.
        float needed = paint.measureText(text);
        if (needed > w - 8) paint.setTextSize(9 * (w - 8) / needed);
        paint.setTextAlign(alignRight ? Paint.Align.RIGHT : Paint.Align.LEFT);
        canvas.drawText(text, alignRight ? x + w - 4 : x + 4, y + 13.5f, paint);
        return w;
    }

    private static void box(Canvas canvas, float x, float y, float w, float h, int fill) {
        Paint paint = new Paint();
        paint.setColor(fill);
        canvas.drawRect(x, y, x + w, y + h, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.5f);
        paint.setColor(GRID);
        canvas.drawRect(x, y, x + w, y + h, paint);
    }

    private static Paint paint(float size, int color, int style) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(size);
        paint.setColor(color);
        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, style));
        return paint;
    }
}

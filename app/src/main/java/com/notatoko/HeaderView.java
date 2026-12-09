package com.notatoko;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Bagian atas: judul kelompok dan rekap total qty serta butir. */
class HeaderView {
    final LinearLayout view;
    final EditText titleInput;

    private final Ui ui;
    private final TextView activeCount;
    private final TextView grandTotal;
    private final TextView[] qtyCells = new TextView[EggProduct.values().length];
    private final TextView[] butirCells = new TextView[EggProduct.values().length];

    HeaderView(Ui ui) {
        this.ui = ui;
        view = ui.column();
        view.setBackgroundColor(Ui.CARD);
        view.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));

        LinearLayout top = ui.row();
        LinearLayout left = ui.column();
        TextView title = ui.text(ui.ctx.getString(R.string.rekap_title), 13, Ui.SKY, true);
        Ui.oneLine(title);
        left.addView(title);
        activeCount = ui.text("", 11, Ui.CYAN_LABEL, false);
        left.addView(activeCount);
        grandTotal = ui.mono("", 12, Ui.GOLD, true);
        left.addView(grandTotal);
        top.addView(left, ui.weight(1, Ui.WRAP, 0));

        titleInput = ui.input("", ui.ctx.getString(R.string.hint_group_title), 13, Ui.GOLD);
        titleInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        top.addView(titleInput, ui.weight(1, ui.dp(48), 10));
        view.addView(top);

        LinearLayout names = ui.row();
        LinearLayout qty = ui.row();
        LinearLayout butir = ui.row();
        for (EggProduct p : EggProduct.values()) {
            int i = p.ordinal();

            TextView name = ui.text(p.shortLabel, 11, Ui.HEADER_TEXT, true);
            name.setGravity(Gravity.CENTER);
            name.setBackground(ui.box(Ui.HEADER, Ui.HEADER_BORDER, 0));
            names.addView(name, ui.weight(1, Ui.MATCH, 0));

            qtyCells[i] = ui.mono("0", 15, Ui.GOLD, true);
            qtyCells[i].setGravity(Gravity.CENTER);
            qtyCells[i].setBackground(ui.box(Ui.CELL, Ui.BORDER, 0));
            qty.addView(qtyCells[i], ui.weight(1, Ui.MATCH, 0));

            butirCells[i] = ui.mono("-", 12, p.hasButir() ? Ui.CYAN : Ui.MUTED, p.hasButir());
            butirCells[i].setGravity(Gravity.CENTER);
            butirCells[i].setIncludeFontPadding(false);
            butirCells[i].setMaxLines(2);
            butirCells[i].setPadding(0, 0, 0, 0);
            butirCells[i].setBackground(ui.box(Ui.BUTIR_CELL, Ui.BORDER, 0));
            butir.addView(butirCells[i], ui.weight(1, Ui.MATCH, 0));
        }
        view.addView(names, ui.full(ui.dp(40), 8));
        view.addView(qty, ui.full(ui.dp(34), 0));
        view.addView(butir, ui.full(ui.dp(42), 0));
    }

    void update(List<NotaDraft> cards) {
        long[] totals = new long[EggProduct.values().length];
        long harga = 0;
        for (NotaDraft card : cards) {
            for (EggProduct p : EggProduct.values()) {
                totals[p.ordinal()] += card.qtyInt(p);
            }
            harga += card.totalHargaInt();
        }
        for (EggProduct p : EggProduct.values()) {
            int i = p.ordinal();
            qtyCells[i].setText(String.valueOf(totals[i]));
            if (p.hasButir()) {
                String main = (totals[i] * p.butirPerQty) + " butir";
                SpannableString text = new SpannableString(main + "\n(x" + p.butirPerQty + ")");
                text.setSpan(new RelativeSizeSpan(0.85f), main.length() + 1, text.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                // Angka besar dikecilkan supaya "angka butir" tetap satu baris.
                int len = main.length();
                butirCells[i].setTextSize(len <= 9 ? 11 : len <= 10 ? 10 : len <= 12 ? 8.5f : 7.5f);
                butirCells[i].setText(text);
            }
        }
        activeCount.setText(ui.ctx.getString(R.string.rekap_active_count, cards.size()));
        grandTotal.setText(harga > 0 ? Ui.rupiah(harga) : "");
    }
}

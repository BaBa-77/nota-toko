package com.notatoko;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Menjumlahkan qty dan butir dari beberapa kelompok SQLite yang dicentang. */
class CombinedRecapDialog {

    private final Ui ui;
    private final Dialog dialog;
    private final List<NotaRepository.Group> groups;
    private final List<CheckBox> checks = new ArrayList<>();
    private final TextView[] qtyCells = new TextView[EggProduct.values().length];
    private final TextView[] butirCells = new TextView[EggProduct.values().length];
    private TextView summary;

    CombinedRecapDialog(Activity activity, Ui ui, List<NotaRepository.Group> groups) {
        this.ui = ui;
        this.groups = groups;
        dialog = new Dialog(activity);
        dialog.setCanceledOnTouchOutside(false);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
    }

    void dismiss() {
        dialog.dismiss();
    }

    void show() {
        LinearLayout root = ui.column();
        root.setBackground(ui.box(Ui.BG, Ui.BORDER, 16));
        root.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        root.addView(ui.text(ui.ctx.getString(R.string.recap_title), 18, Ui.GOLD, true));

        LinearLayout actions = ui.row();
        TextView all = ui.button(ui.ctx.getString(R.string.recap_select_all), Ui.CELL, Ui.TEXT);
        all.setOnClickListener(v -> setAll(true));
        actions.addView(all, ui.weight(1, ui.dp(40), 0));
        TextView none = ui.button(ui.ctx.getString(R.string.recap_select_none), Ui.CELL, Ui.TEXT);
        none.setOnClickListener(v -> setAll(false));
        actions.addView(none, ui.weight(1, ui.dp(40), 8));
        root.addView(actions, ui.full(Ui.WRAP, 8));

        LinearLayout list = ui.column();
        for (NotaRepository.Group g : groups) {
            CheckBox box = new CheckBox(ui.ctx);
            box.setText(g.namaKelompok + "\n" + g.tableCount + " tabel");
            box.setTextColor(Ui.TEXT);
            box.setTextSize(13);
            box.setTypeface(ui.sans);
            box.setButtonTintList(ColorStateList.valueOf(Ui.SKY));
            box.setMinHeight(ui.dp(48));
            box.setOnCheckedChangeListener((button, checked) -> update());
            checks.add(box);
            list.addView(box, ui.full(Ui.WRAP, 4));
        }
        ScrollView scroll = new ScrollView(ui.ctx);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1));

        root.addView(ui.divider(), ui.full(ui.dp(1), 8));
        summary = ui.text("", 12, Ui.CYAN_LABEL, false);
        root.addView(summary, ui.full(Ui.WRAP, 6));
        root.addView(tableRow("Jenis Telur", "Total Qty", "Butir",
                Ui.HEADER, Ui.HEADER_TEXT, null), ui.full(ui.dp(28), 6));
        for (EggProduct p : EggProduct.values()) {
            root.addView(tableRow(p.displayName, "0", "-", Ui.CELL, Ui.TEXT, p),
                    ui.full(ui.dp(28), 0));
        }

        TextView close = ui.button(ui.ctx.getString(R.string.action_close), Ui.INDIGO, Ui.TEXT);
        close.setOnClickListener(v -> dialog.dismiss());
        root.addView(close, ui.full(ui.dp(44), 10));

        update();
        dialog.setContentView(root);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(0));
            int width = ui.ctx.getResources().getDisplayMetrics().widthPixels;
            int height = ui.ctx.getResources().getDisplayMetrics().heightPixels;
            window.setLayout((int) (width * 0.94f), (int) (height * 0.9f));
        }
    }

    /** Baris tabel. Jika product diisi, sel angkanya disimpan untuk diperbarui. */
    private LinearLayout tableRow(String name, String qty, String butir,
                                  int fill, int color, EggProduct product) {
        LinearLayout row = ui.row();
        TextView[] cells = {
                ui.text(name, 13, color, product == null),
                ui.mono(qty, 13, product == null ? color : Ui.GOLD, true),
                ui.mono(butir, 13, product == null ? color : Ui.CYAN, true),
        };
        for (int i = 0; i < cells.length; i++) {
            cells[i].setGravity(Gravity.CENTER_VERTICAL | (i == 0 ? Gravity.START : Gravity.END));
            cells[i].setPadding(ui.dp(8), 0, ui.dp(8), 0);
            cells[i].setBackground(ui.box(fill, Ui.BORDER, 0));
            row.addView(cells[i], ui.weight(i == 0 ? 40 : 30, Ui.MATCH, 0));
        }
        if (product != null) {
            qtyCells[product.ordinal()] = cells[1];
            butirCells[product.ordinal()] = cells[2];
        }
        return row;
    }

    private void setAll(boolean checked) {
        for (CheckBox box : checks) box.setChecked(checked);
    }

    private void update() {
        // Dipanggil juga saat daftar masih dibuat; tabel belum ada pada saat itu.
        if (summary == null || qtyCells[0] == null) return;

        List<NotaRepository.Group> selected = new ArrayList<>();
        for (int i = 0; i < checks.size(); i++) {
            if (checks.get(i).isChecked()) selected.add(groups.get(i));
        }

        long[] totals = new long[EggProduct.values().length];
        int tables = 0;
        for (NotaRepository.Group g : selected) {
            tables += g.tableCount;
            for (NotaRepository.Nota nota : g.notas) {
                for (NotaRepository.Item item : nota.items) {
                    EggProduct p = EggProduct.fromName(item.namaBarang);
                    if (p != null) totals[p.ordinal()] += item.qty;
                }
            }
        }

        NumberFormat number = NumberFormat.getIntegerInstance(new Locale("in", "ID"));
        for (EggProduct p : EggProduct.values()) {
            int i = p.ordinal();
            qtyCells[i].setText(number.format(totals[i]));
            butirCells[i].setText(p.hasButir() ? number.format(totals[i] * p.butirPerQty) : "-");
        }
        summary.setText(selected.size() + " kelompok dipilih • " + tables + " tabel nota");
    }
}

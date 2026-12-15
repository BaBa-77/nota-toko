package com.notatoko;

import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Satu kartu tabel nota. Perubahan ketikan langsung ditulis ke NotaDraft. */
final class CardView {

    private CardView() { }

    static LinearLayout create(Ui ui, NotaDraft draft, PriceSettings prices,
                               Runnable onChanged, Runnable onClear) {
        // Diisi setelah kolom Total Harga dibuat, dipakai saat qty berubah.
        final EditText[] totalBox = new EditText[1];
        LinearLayout card = ui.column();
        card.setBackground(ui.box(Ui.CARD, Ui.BORDER, 12));
        card.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8));

        // Nomor dan nama toko
        LinearLayout top = ui.row();
        top.addView(ui.text(ui.ctx.getString(R.string.card_no_format, draft.nomorUrut),
                16, Ui.GOLD, true));
        TextView label = ui.text(ui.ctx.getString(R.string.label_tuan_toko_colon), 13, Ui.TEXT, true);
        label.setPadding(ui.dp(20), 0, ui.dp(8), 0);
        top.addView(label);
        EditText toko = ui.input(draft.tuanToko,
                ui.ctx.getString(R.string.hint_tuan_toko), 13, Ui.TEXT);
        Ui.onChange(toko, v -> draft.tuanToko = v);
        top.addView(toko, ui.weight(1, ui.dp(36), 0));
        card.addView(top);

        // Tombol Kosongkan (vertikal) dan tabel barang
        LinearLayout middle = ui.row();
        FrameLayout clear = new FrameLayout(ui.ctx);
        clear.setBackground(ui.box(Ui.CORAL_RESET, Ui.BORDER, 8));
        clear.setOnClickListener(v -> onClear.run());
        clear.setContentDescription(ui.ctx.getString(R.string.action_clear_card));
        TextView clearText = ui.text(ui.ctx.getString(R.string.action_clear_card), 13, Ui.TEXT, true);
        clearText.setGravity(Gravity.CENTER);
        clearText.setSingleLine(true);
        clearText.setRotation(-90);
        clear.addView(clearText, new FrameLayout.LayoutParams(ui.dp(120), ui.dp(36), Gravity.CENTER));
        middle.addView(clear, new LinearLayout.LayoutParams(ui.dp(48), Ui.MATCH));

        LinearLayout table = ui.column();
        LinearLayout head = ui.row();
        head.addView(headerCell(ui, R.string.header_qty, Gravity.CENTER), ui.weight(32, Ui.MATCH, 0));
        head.addView(headerCell(ui, R.string.header_nama_barang, Gravity.CENTER_VERTICAL),
                ui.weight(68, Ui.MATCH, 0));
        table.addView(head, ui.full(ui.dp(28), 0));

        for (EggProduct p : EggProduct.values()) {
            LinearLayout line = ui.row();
            EditText qty = ui.numberInput(draft.qty[p.ordinal()], 15, Ui.TEXT);
            // Data lama tersimpan tanpa titik ribuan; tampilkan dengan format yang sama.
            String initialQty = qty.getText().toString().replaceAll("[^0-9]", "");
            if (!initialQty.isEmpty()) qty.setText(Ui.groupThousands(initialQty));
            Ui.digitsOnly(qty, 9);
            Ui.formatOnBlur(qty);
            qty.setGravity(Gravity.CENTER);
            qty.setBackground(ui.box(Ui.CELL, Ui.BORDER, 0));
            qty.setPadding(ui.dp(4), 0, ui.dp(4), 0);
            qty.setContentDescription("Qty " + p.displayName);
            line.addView(qty, ui.weight(32, Ui.MATCH, 0));

            LinearLayout nameCell = ui.row();
            nameCell.setBackground(ui.box(Ui.CARD, Ui.BORDER, 0));
            nameCell.setPadding(ui.dp(12), 0, ui.dp(10), 0);
            nameCell.addView(ui.text(p.displayName, 14, Ui.TEXT, false), ui.weight(1, Ui.WRAP, 0));
            TextView butir = ui.mono("", 11, Ui.CYAN, false);
            nameCell.addView(butir);
            line.addView(nameCell, ui.weight(68, Ui.MATCH, 0));

            showButir(butir, draft, p);
            Ui.onChange(qty, v -> {
                draft.qty[p.ordinal()] = v;
                showButir(butir, draft, p);
                if (totalBox[0] != null) {
                    autoFillTotal(draft, prices, totalBox[0]);
                } else {
                    onChanged.run();
                }
            });
            table.addView(line, ui.full(ui.dp(36), 0));
        }
        middle.addView(table, ui.weight(1, Ui.WRAP, 8));
        card.addView(middle, ui.full(Ui.WRAP, 6));

        // Total harga
        LinearLayout bottom = ui.row();
        bottom.addView(ui.text(ui.ctx.getString(R.string.label_total_harga) + " :", 13, Ui.TEXT, true),
                ui.weight(45, Ui.WRAP, 0));
        EditText total = ui.priceInput(draft.totalHarga, 16, Ui.GOLD);
        // Data lama tersimpan tanpa titik ribuan; tampilkan dengan format yang sama.
        String initialDigits = total.getText().toString().replaceAll("[^0-9]", "");
        if (!initialDigits.isEmpty()) total.setText(Ui.groupThousands(initialDigits));
        totalBox[0] = total;
        total.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        total.setImeOptions(EditorInfo.IME_ACTION_DONE);
        total.setContentDescription(ui.ctx.getString(R.string.label_total_harga));
        Ui.digitsOnly(total, 12);
        Ui.formatOnBlur(total);
        Ui.onChange(total, v -> {
            draft.totalHarga = v;
            onChanged.run();
        });
        bottom.addView(total, ui.weight(55, ui.dp(38), 10));
        card.addView(bottom, ui.full(Ui.WRAP, 6));
        return card;
    }

    private static View headerCell(Ui ui, int textRes, int gravity) {
        TextView t = ui.text(ui.ctx.getString(textRes), 14, Ui.HEADER_TEXT, true);
        t.setGravity(gravity);
        t.setPadding(ui.dp(12), 0, ui.dp(12), 0);
        t.setBackground(ui.box(Ui.HEADER, Ui.HEADER_BORDER, 0));
        return t;
    }

    /** Total Harga = jumlah (qty x harga satuan) semua barang; tetap bisa diedit manual. */
    private static void autoFillTotal(NotaDraft draft, PriceSettings prices, EditText total) {
        double sum = 0;
        for (EggProduct product : EggProduct.values()) {
            sum += draft.qtyInt(product) * prices.get(product);
        }
        long rounded = Math.round(sum);
        total.setText(rounded > 0 ? Ui.groupThousands(String.valueOf(rounded)) : "");
    }

    private static void showButir(TextView view, NotaDraft draft, EggProduct p) {
        long butir = (long) draft.qtyInt(p) * p.butirPerQty;
        view.setText(butir > 0 ? butir + " btr" : "");
    }
}

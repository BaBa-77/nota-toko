package com.notatoko;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Dialog untuk mengatur harga satuan tiap jenis telur. */
final class PriceDialog {

    private PriceDialog() { }

    static void show(Activity activity, Ui ui, PriceSettings prices) {
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(20), ui.dp(4), ui.dp(20), 0);

        TextView hint = ui.text(
                "Harga ini dipakai untuk mengisi Total Harga secara otomatis saat qty diubah. "
                        + "Kosongkan jika tidak dipakai.",
                12, Ui.MUTED, false);
        root.addView(hint, ui.full(LinearLayout.LayoutParams.WRAP_CONTENT, 0));

        List<EditText> inputs = new ArrayList<>();
        for (EggProduct p : EggProduct.values()) {
            LinearLayout row = ui.row();
            TextView label = ui.text(p.displayName, 14, Ui.TEXT, false);
            row.addView(label, ui.weight(1, Ui.WRAP, 0));

            long current = prices.get(p);
            EditText input = ui.priceInput(
                    current > 0 ? Ui.groupThousands(String.valueOf(current)) : "", 15, Ui.GOLD);
            Ui.digitsWithThousands(input);
            row.addView(input, ui.weight(1, ui.dp(44), 8));

            inputs.add(input);
            root.addView(row, ui.full(LinearLayout.LayoutParams.WRAP_CONTENT, 10));
        }

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(root);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.price_dialog_title)
                .setView(scroll)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm_save, (d, w) -> {
                    EggProduct[] products = EggProduct.values();
                    for (int i = 0; i < products.length; i++) {
                        String digits = inputs.get(i).getText().toString()
                                .replaceAll("[^0-9]", "");
                        prices.set(products[i], digits.isEmpty() ? 0 : Long.parseLong(digits));
                    }
                    Toast.makeText(activity, R.string.price_dialog_saved, Toast.LENGTH_SHORT).show();
                })
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
    }
}

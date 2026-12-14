package com.notatoko;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Set;

/** Pop-up saat nama kelompok yang diimport sudah ada: ganti, ubah nama, atau tambah {2}. */
final class ImportConflictDialog {

    interface Listener {
        /** title null = dilewati. */
        void onResult(int action, String title);
    }

    static final int SKIP = 0;
    static final int REPLACE = 1;
    static final int RENAME = 2;
    static final int AUTO = 3;

    private ImportConflictDialog() { }

    static void show(Activity activity, Ui ui, NotaRepository.ImportItem item,
                     NotaRepository repo, Set<String> claimed, Listener listener) {
        String autoTitle = autoTitle(item.title, repo, claimed);

        LinearLayout box = ui.column();
        box.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0);
        TextView info = new TextView(activity);
        info.setText("Kelompok \"" + item.title + "\" (" + item.tableCount
                + " tabel) sudah ada. Pilih tindakan:");
        info.setPadding(0, 0, 0, ui.dp(8));
        box.addView(info);

        RadioGroup group = new RadioGroup(activity);
        group.addView(radio(activity, ui, REPLACE, "Ganti database sebelumnya"));
        group.addView(radio(activity, ui, RENAME, "Ganti nama kelompok"));
        RadioButton auto = radio(activity, ui, AUTO, "Otomatis ditambah suffix:\n" + autoTitle);
        group.addView(auto);
        box.addView(group);

        EditText name = ui.input(item.title, "Nama kelompok baru", 15, Ui.TEXT);
        name.setVisibility(View.GONE);
        LinearLayout.LayoutParams np = ui.full(ui.dp(48), 4);
        box.addView(name, np);
        group.setOnCheckedChangeListener((g, id) ->
                name.setVisibility(id == RENAME ? View.VISIBLE : View.GONE));
        auto.setChecked(true);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(box);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Nama kelompok sudah ada")
                .setView(scroll)
                .setCancelable(false)
                .setNegativeButton("Lewati", (d, w) -> listener.onResult(SKIP, null))
                .setPositiveButton("Lanjut", null)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        // Dipasang setelah show() agar dialog tidak tertutup saat nama baru tidak valid.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int choice = group.getCheckedRadioButtonId();
            if (choice == REPLACE) {
                dialog.dismiss();
                listener.onResult(REPLACE, item.title);
            } else if (choice == AUTO) {
                dialog.dismiss();
                listener.onResult(AUTO, autoTitle);
            } else {
                String typed = name.getText().toString().trim();
                String error = validate(typed, repo, claimed);
                if (error != null) {
                    name.setError(error);
                    return;
                }
                dialog.dismiss();
                listener.onResult(RENAME, typed);
            }
        });
    }

    private static RadioButton radio(Activity activity, Ui ui, int id, String text) {
        RadioButton r = new RadioButton(activity);
        r.setId(id);
        r.setText(text);
        r.setMinHeight(ui.dp(44));
        return r;
    }

    private static String validate(String title, NotaRepository repo, Set<String> claimed) {
        if (title.isEmpty()) return "Nama tidak boleh kosong";
        String file = NotaRepository.fileNameFor(title);
        if (repo.exists(file) || claimed.contains(file)) return "Nama ini sudah dipakai";
        return null;
    }

    /** "Nama {2}", lalu {3}, dan seterusnya sampai belum dipakai. */
    private static String autoTitle(String base, NotaRepository repo, Set<String> claimed) {
        int n = 2;
        while (true) {
            String candidate = base + " {" + n + "}";
            String file = NotaRepository.fileNameFor(candidate);
            if (!repo.exists(file) && !claimed.contains(file)) return candidate;
            n++;
        }
    }
}

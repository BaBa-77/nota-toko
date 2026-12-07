package com.notatoko;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.drawable.ColorDrawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Daftar file SQLite dan rincian isi satu kelompok. */
class HistoryDialog {

    interface Actions {
        void open(String fileName);
        void delete(String fileName);
        void load(NotaRepository.Group group);
        void back();
    }

    private final Ui ui;
    private final Actions actions;
    private final Dialog dialog;
    private boolean showingDetail;

    HistoryDialog(Activity activity, Ui ui, final Actions actions) {
        this.ui = ui;
        this.actions = actions;
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                if (keyCode == KeyEvent.KEYCODE_BACK && showingDetail) {
                    if (event.getAction() == KeyEvent.ACTION_UP) actions.back();
                    return true;
                }
                return false;
            }
        });
    }

    boolean isShowing() {
        return dialog.isShowing();
    }

    void dismiss() {
        dialog.dismiss();
    }

    void showList(List<NotaRepository.Group> groups) {
        showingDetail = false;
        LinearLayout root = root();
        root.addView(ui.text(ui.ctx.getString(R.string.history_title), 18, Ui.GOLD, true));
        root.addView(ui.text(ui.ctx.getString(R.string.history_group_count, groups.size()),
                11, Ui.MUTED, false));
        root.addView(ui.divider(), ui.full(ui.dp(1), 8));

        LinearLayout list = ui.column();
        if (groups.isEmpty()) {
            TextView empty = ui.text(ui.ctx.getString(R.string.history_empty), 15, Ui.MUTED, false);
            empty.setPadding(0, ui.dp(36), 0, ui.dp(36));
            list.addView(empty);
        }
        for (final NotaRepository.Group g : groups) {
            LinearLayout item = ui.row();
            item.setBackground(ui.box(Ui.CARD, Ui.BORDER, 10));
            item.setPadding(ui.dp(14), ui.dp(10), ui.dp(4), ui.dp(10));
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    actions.open(g.fileName);
                }
            });

            LinearLayout info = ui.column();
            TextView name = ui.text(g.namaKelompok, 15, Ui.GOLD, true);
            TextView file = ui.mono(g.fileName + " • "
                    + ui.ctx.getString(R.string.history_tables_count, g.tableCount),
                    11, Ui.CYAN_LABEL, false);
            TextView sum = ui.text(g.totalQty + " qty • " + Ui.rupiah(g.totalHarga),
                    11, Ui.MUTED, false);
            Ui.oneLine(name);
            Ui.oneLine(file);
            info.addView(name);
            info.addView(file);
            info.addView(sum);
            info.addView(ui.text(g.waktuSimpan, 11, Ui.MUTED, false));
            item.addView(info, ui.weight(1, Ui.WRAP, 0));

            TextView delete = ui.button("Hapus", Ui.CARD, Ui.CORAL);
            delete.setContentDescription(ui.ctx.getString(R.string.action_delete_history));
            delete.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    actions.delete(g.fileName);
                }
            });
            item.addView(delete, new LinearLayout.LayoutParams(Ui.WRAP, ui.dp(48)));
            list.addView(item, ui.full(Ui.WRAP, 10));
        }
        addScroll(root, list);

        TextView close = ui.button(ui.ctx.getString(R.string.action_close), Ui.INDIGO, Ui.TEXT);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        root.addView(close, ui.full(ui.dp(48), 12));
        show(root);
    }

    void showDetail(final NotaRepository.Group group) {
        showingDetail = true;
        LinearLayout root = root();

        LinearLayout top = ui.row();
        TextView back = ui.button("←", Ui.CELL, Ui.TEXT);
        back.setContentDescription(ui.ctx.getString(R.string.action_back_list));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                actions.back();
            }
        });
        top.addView(back, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        LinearLayout titles = ui.column();
        TextView name = ui.text(group.namaKelompok, 17, Ui.GOLD, true);
        TextView file = ui.mono(group.fileName + " • "
                + ui.ctx.getString(R.string.history_tables_count, group.tableCount),
                11, Ui.MUTED, false);
        Ui.oneLine(name);
        Ui.oneLine(file);
        titles.addView(name);
        titles.addView(file);
        top.addView(titles, ui.weight(1, Ui.WRAP, 8));
        root.addView(top);
        root.addView(ui.divider(), ui.full(ui.dp(1), 8));

        LinearLayout list = ui.column();
        for (NotaRepository.Nota nota : group.notas) {
            LinearLayout box = ui.column();
            box.setBackground(ui.box(Ui.CARD, Ui.BORDER, 10));
            box.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));

            LinearLayout head = ui.row();
            head.addView(ui.text("Nota #" + nota.nomorUrut + " | " + nota.tuanToko,
                    14, Ui.GOLD, true), ui.weight(1, Ui.WRAP, 0));
            head.addView(ui.mono(Ui.rupiah(nota.totalHarga), 13, Ui.TEXT, true));
            box.addView(head);

            for (NotaRepository.Item item : nota.items) {
                LinearLayout line = ui.row();
                line.addView(ui.mono("- " + item.namaBarang + ": " + item.qty, 13, Ui.TEXT, false),
                        ui.weight(1, Ui.WRAP, 0));
                if (item.totalButir != null) {
                    line.addView(ui.mono("-> " + item.totalButir + " butir", 13, Ui.CYAN, false));
                }
                box.addView(line, ui.full(Ui.WRAP, 2));
            }
            list.addView(box, ui.full(Ui.WRAP, 10));
        }
        addScroll(root, list);

        LinearLayout buttons = ui.row();
        TextView load = ui.button(ui.ctx.getString(R.string.action_load_group), Ui.SKY, Ui.TEXT);
        load.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                actions.load(group);
            }
        });
        buttons.addView(load, ui.weight(55, ui.dp(48), 0));
        TextView close = ui.button(ui.ctx.getString(R.string.action_close), Ui.INDIGO, Ui.TEXT);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        buttons.addView(close, ui.weight(45, ui.dp(48), 8));
        root.addView(buttons, ui.full(Ui.WRAP, 12));
        show(root);
    }

    private LinearLayout root() {
        LinearLayout root = ui.column();
        root.setBackground(ui.box(Ui.BG, Ui.BORDER, 16));
        root.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        return root;
    }

    private void addScroll(LinearLayout root, View content) {
        ScrollView scroll = new ScrollView(ui.ctx);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1));
    }

    private void show(View content) {
        dialog.setContentView(content);
        if (!dialog.isShowing()) dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(0));
            int width = ui.ctx.getResources().getDisplayMetrics().widthPixels;
            int height = ui.ctx.getResources().getDisplayMetrics().heightPixels;
            window.setLayout((int) (width * 0.94f), (int) (height * 0.85f));
        }
    }
}

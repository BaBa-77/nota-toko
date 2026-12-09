package com.notatoko;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Jendela tab di bagian paling atas: ikon, judul, tombol tutup, dan tombol tambah. */
class TabBar {

    interface Listener {
        void onSelect(int index);
        void onClose(int index);
        void onAdd();
    }

    private static final int ICON = 0xFFD8D8D0;
    private static final int ACTIVE_BORDER = 0xFFD2D2BE;
    private static final int ACTIVE_FILL = 0xFF161616;
    private static final int SEPARATOR = 0xFF3C3C3C;
    private static final int ADD_FILL = 0xFF2C2C2C;

    final LinearLayout view;
    private final Ui ui;
    private final Listener listener;
    private final LinearLayout strip;
    private final HorizontalScrollView scroller;

    TabBar(Ui ui, Listener listener) {
        this.ui = ui;
        this.listener = listener;
        view = ui.row();
        view.setBackgroundColor(Color.parseColor("#0E0E0E"));
        view.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6));

        scroller = new HorizontalScrollView(ui.ctx);
        scroller.setHorizontalScrollBarEnabled(false);
        strip = ui.row();
        scroller.addView(strip);
        view.addView(scroller, new LinearLayout.LayoutParams(0, Ui.WRAP, 1));

        ImageView add = new ImageView(ui.ctx);
        add.setImageResource(R.drawable.ic_add);
        add.setColorFilter(0xFFF0F0F0);
        add.setBackground(ui.box(ADD_FILL, 0, 20));
        add.setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10));
        add.setContentDescription("Tambah tab");
        add.setOnClickListener(v -> listener.onAdd());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40));
        p.setMarginStart(ui.dp(6));
        view.addView(add, p);
    }

    void render(List<String> labels, int active) {
        strip.removeAllViews();
        View activeView = null;
        for (int i = 0; i < labels.size(); i++) {
            if (i > 0 && i != active && i - 1 != active) {
                View sep = new View(ui.ctx);
                sep.setBackgroundColor(SEPARATOR);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ui.dp(1), ui.dp(22));
                sp.gravity = Gravity.CENTER_VERTICAL;
                strip.addView(sep, sp);
            }
            View tab = tab(i, labels.get(i), i == active);
            strip.addView(tab, new LinearLayout.LayoutParams(ui.dp(150), ui.dp(44)));
            if (i == active) activeView = tab;
        }
        final View target = activeView;
        if (target != null) {
            scroller.post(() -> scroller.smoothScrollTo(Math.max(0, target.getLeft() - ui.dp(24)), 0));
        }
    }

    private View tab(int index, String label, boolean active) {
        LinearLayout tab = ui.row();
        tab.setPadding(ui.dp(12), 0, ui.dp(4), 0);
        if (active) tab.setBackground(ui.box(ACTIVE_FILL, ACTIVE_BORDER, 12));
        tab.setClickable(true);
        tab.setOnClickListener(v -> listener.onSelect(index));

        ImageView home = new ImageView(ui.ctx);
        home.setImageResource(R.drawable.ic_home);
        home.setColorFilter(ICON);
        tab.addView(home, new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20)));

        TextView title = ui.text(label, 14, 0xFFEDEDE6, true);
        Ui.oneLine(title);
        LinearLayout.LayoutParams tp = ui.weight(1, Ui.WRAP, 8);
        tab.addView(title, tp);

        ImageView close = new ImageView(ui.ctx);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(ICON);
        close.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        close.setContentDescription("Tutup tab " + label);
        close.setOnClickListener(v -> listener.onClose(index));
        tab.addView(close, new LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)));
        return tab;
    }
}

package com.notatoko;

import java.util.ArrayList;
import java.util.List;

/** Isi satu tab: daftar tabel nota dan judul kelompoknya. */
class TabState {
    final int number;
    final List<NotaDraft> cards = new ArrayList<>();
    String title = "";

    TabState(int number) {
        this.number = number;
        cards.add(new NotaDraft(1));
    }

    String label() {
        String t = title.trim();
        return t.isEmpty() ? "Halaman " + number : t;
    }

    /** Belum ada judul dan belum ada isian sama sekali. */
    boolean isBlank() {
        if (!title.trim().isEmpty()) return false;
        for (NotaDraft d : cards) {
            if (d.hasData()) return false;
        }
        return true;
    }
}

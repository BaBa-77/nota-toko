package com.notatoko;

import java.util.Arrays;

/** Isi satu tabel nota di form. */
public class NotaDraft {
    public int nomorUrut;
    public String tuanToko = "";
    public final String[] qty = new String[EggProduct.values().length];
    public String totalHarga = "";

    public NotaDraft(int nomorUrut) {
        this.nomorUrut = nomorUrut;
        Arrays.fill(qty, "");
    }

    public static int parse(String text) {
        String digits = text.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return 0;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public int qtyInt(EggProduct p) {
        return parse(qty[p.ordinal()]);
    }

    public int totalHargaInt() {
        return parse(totalHarga);
    }

    public boolean hasData() {
        if (!tuanToko.trim().isEmpty() || totalHargaInt() > 0) return true;
        for (EggProduct p : EggProduct.values()) {
            if (qtyInt(p) > 0) return true;
        }
        return false;
    }

    public void clear() {
        tuanToko = "";
        totalHarga = "";
        Arrays.fill(qty, "");
    }

    /** Salinan agar thread penyimpanan tidak membaca data yang sedang diketik. */
    public NotaDraft copy() {
        NotaDraft c = new NotaDraft(nomorUrut);
        c.tuanToko = tuanToko;
        c.totalHarga = totalHarga;
        System.arraycopy(qty, 0, c.qty, 0, qty.length);
        return c;
    }
}

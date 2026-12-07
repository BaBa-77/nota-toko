package com.notatoko;

import java.util.ArrayList;
import java.util.List;

/** Data rekap PO: satu kolom per outlet, satu baris per jenis telur. */
public class PoReport {
    public static final String TITLE = "REKAP PURCHASE ORDER (PO) TELUR";
    public static final String SUBTITLE =
            "Rincian Pesanan per Outlet & Perhitungan Keperluan Butir";
    public static final String COL_PRODUCT = "Jenis Telur";
    public static final String COL_TOTAL = "Total Pesanan (Satuan)";
    public static final String COL_BUTIR = "Keperluan Butir";

    public final List<String> outlets = new ArrayList<>();
    private final List<NotaDraft> drafts = new ArrayList<>();

    public PoReport(List<NotaDraft> source) {
        for (NotaDraft d : source) {
            drafts.add(d.copy());
            String name = d.tuanToko.trim();
            outlets.add(name.isEmpty() ? "No. " + d.nomorUrut : name);
        }
    }

    public int qty(EggProduct p, int outlet) {
        return drafts.get(outlet).qtyInt(p);
    }

    public long total(EggProduct p) {
        long sum = 0;
        for (NotaDraft d : drafts) sum += d.qtyInt(p);
        return sum;
    }
}

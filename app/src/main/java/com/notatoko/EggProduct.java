package com.notatoko;

/** Daftar barang. butirPerQty = 0 berarti tidak dihitung butirnya. */
public enum EggProduct {
    CURAH("T. Curah", "T. Curah", 0),
    ASIN("T. Asin", "T. Asin", 3),
    NEGRI_PACK("T. Negri Pack", "T. Negri\nPack", 0),
    PUYUH("T. Puyuh", "T. Puyuh", 20),
    KAMPUNG("T. Kampung", "T. Kampung", 6);

    public final String displayName;
    public final String shortLabel;
    public final int butirPerQty;

    EggProduct(String displayName, String shortLabel, int butirPerQty) {
        this.displayName = displayName;
        this.shortLabel = shortLabel;
        this.butirPerQty = butirPerQty;
    }

    public boolean hasButir() {
        return butirPerQty > 0;
    }

    public static EggProduct fromName(String name) {
        for (EggProduct p : values()) {
            if (p.displayName.equals(name)) return p;
        }
        return null;
    }
}

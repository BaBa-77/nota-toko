package com.notatoko;

import android.content.Context;
import android.content.SharedPreferences;

/** Harga satuan tiap jenis telur (boleh pecahan), disimpan terpisah dari data nota. */
class PriceSettings {
    private static final String PREFS_NAME = "harga_barang";

    private final SharedPreferences prefs;

    PriceSettings(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    double get(EggProduct p) {
        return prefs.getFloat(p.name(), 0f);
    }

    void set(EggProduct p, double value) {
        prefs.edit().putFloat(p.name(), (float) Math.max(0, value)).apply();
    }
}

package com.notatoko;

import android.content.Context;
import android.content.SharedPreferences;

/** Harga satuan tiap jenis telur, disimpan terpisah dari data nota. */
class PriceSettings {
    private static final String PREFS_NAME = "harga_barang";

    private final SharedPreferences prefs;

    PriceSettings(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    long get(EggProduct p) {
        return prefs.getLong(p.name(), 0);
    }

    void set(EggProduct p, long value) {
        prefs.edit().putLong(p.name(), Math.max(0, value)).apply();
    }
}

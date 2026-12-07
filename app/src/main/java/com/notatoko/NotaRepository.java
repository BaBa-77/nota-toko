package com.notatoko;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.FilenameFilter;
import java.util.Comparator;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Satu kelompok nota = satu file .db di folder privat aplikasi. */
public class NotaRepository {

    public static class Item {
        public String namaBarang;
        public int qty;
        public Integer totalButir;
    }

    public static class Nota {
        public int id;
        public int nomorUrut;
        public String tuanToko;
        public int totalHarga;
        public final List<Item> items = new ArrayList<>();
    }

    public static class Group {
        public String fileName;
        public String namaKelompok;
        public String waktuSimpan = "";
        public int tableCount;
        public int totalQty;
        public long totalHarga;
        public final List<Nota> notas = new ArrayList<>();
    }

    private final File dir;

    public NotaRepository(Context context) {
        dir = new File(context.getApplicationContext().getFilesDir(), "nota_sqlite");
        if (!dir.exists()) dir.mkdirs();
    }

    public List<Group> listGroups() {
        List<Group> result = new ArrayList<>();
        File[] files = dir.listFiles(new FilenameFilter() {
            @Override
            public boolean accept(File d, String name) {
                return name.toLowerCase(Locale.ROOT).endsWith(".db");
            }
        });
        if (files == null) return result;
        for (File f : files) {
            Group g = load(f.getName());
            if (g != null) result.add(g);
        }
        Collections.sort(result, new Comparator<Group>() {
            @Override
            public int compare(Group a, Group b) {
                return b.waktuSimpan.compareTo(a.waktuSimpan);
            }
        });
        return result;
    }

    /** Menyimpan ke file sesuai nama kelompok. Nama yang sama menimpa isi lama. */
    public Group save(String namaKelompok, List<NotaDraft> drafts) {
        Date now = new Date();
        String waktu = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(now);
        String title = namaKelompok.trim();
        if (title.isEmpty()) {
            title = "Kelompok_" + new SimpleDateFormat("ddMMyy_HHmmss", Locale.US).format(now);
        }
        String fileName = fileNameFor(title);

        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(new File(dir, fileName), null);
        try {
            createSchema(db);
            db.beginTransaction();
            try {
                db.delete("nota_detail", null, null);
                db.delete("nota_header", null, null);
                db.delete("nota_meta", null, null);

                ContentValues meta = new ContentValues();
                meta.put("id", 1);
                meta.put("nama_kelompok", title);
                meta.put("waktu_simpan", waktu);
                db.insertOrThrow("nota_meta", null, meta);

                for (NotaDraft draft : drafts) {
                    ContentValues header = new ContentValues();
                    header.put("nomor_urut", draft.nomorUrut);
                    String toko = draft.tuanToko.trim();
                    header.put("tuan_toko", toko.isEmpty() ? "-" : toko);
                    header.put("total_harga", draft.totalHargaInt());
                    header.put("waktu_simpan", waktu);
                    long notaId = db.insertOrThrow("nota_header", null, header);

                    for (EggProduct p : EggProduct.values()) {
                        int qty = draft.qtyInt(p);
                        ContentValues detail = new ContentValues();
                        detail.put("nota_id", notaId);
                        detail.put("nama_barang", p.displayName);
                        detail.put("qty", qty);
                        if (p.hasButir()) {
                            detail.put("total_butir", qty * p.butirPerQty);
                        } else {
                            detail.putNull("total_butir");
                        }
                        db.insertOrThrow("nota_detail", null, detail);
                    }
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } finally {
            db.close();
        }

        Group saved = new Group();
        saved.fileName = fileName;
        saved.namaKelompok = title;
        saved.waktuSimpan = waktu;
        saved.tableCount = drafts.size();
        return saved;
    }

    /** Mengembalikan null jika file tidak ada atau rusak. */
    public Group load(String fileName) {
        File file = new File(dir, fileName);
        if (!file.exists()) return null;
        try {
            SQLiteDatabase db = SQLiteDatabase.openDatabase(
                    file.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            try {
                Group g = new Group();
                g.fileName = fileName;
                g.namaKelompok = fileName.replaceAll("\\.db$", "").replace('_', ' ');

                try (Cursor c = db.rawQuery(
                        "SELECT nama_kelompok, waktu_simpan FROM nota_meta LIMIT 1", null)) {
                    if (c.moveToFirst()) {
                        g.namaKelompok = c.getString(0);
                        g.waktuSimpan = c.getString(1);
                    }
                }

                try (Cursor h = db.rawQuery(
                        "SELECT id, nomor_urut, tuan_toko, total_harga FROM nota_header "
                                + "ORDER BY nomor_urut ASC", null)) {
                    while (h.moveToNext()) {
                        Nota nota = new Nota();
                        nota.id = h.getInt(0);
                        nota.nomorUrut = h.getInt(1);
                        nota.tuanToko = h.getString(2);
                        nota.totalHarga = h.getInt(3);

                        try (Cursor d = db.rawQuery(
                                "SELECT nama_barang, qty, total_butir FROM nota_detail "
                                        + "WHERE nota_id = ? ORDER BY id ASC",
                                new String[]{String.valueOf(nota.id)})) {
                            while (d.moveToNext()) {
                                Item item = new Item();
                                item.namaBarang = d.getString(0);
                                item.qty = d.getInt(1);
                                item.totalButir = d.isNull(2) ? null : d.getInt(2);
                                nota.items.add(item);
                                g.totalQty += item.qty;
                            }
                        }
                        g.totalHarga += nota.totalHarga;
                        g.notas.add(nota);
                    }
                }
                g.tableCount = g.notas.size();
                return g;
            } finally {
                db.close();
            }
        } catch (RuntimeException e) {
            return null;
        }
    }

    public boolean delete(String fileName) {
        return SQLiteDatabase.deleteDatabase(new File(dir, fileName));
    }

    private static String fileNameFor(String title) {
        String s = title.replaceAll("[^a-zA-Z0-9_\\- ]", "").trim().replaceAll("\\s+", "_");
        if (s.length() > 40) s = s.substring(0, 40);
        if (s.isEmpty()) s = "kelompok_nota";
        return s + ".db";
    }

    private static void createSchema(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS nota_meta ("
                + "id INTEGER PRIMARY KEY CHECK (id = 1), "
                + "nama_kelompok TEXT NOT NULL, "
                + "waktu_simpan TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS nota_header ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nomor_urut INTEGER NOT NULL, "
                + "tuan_toko TEXT NOT NULL, "
                + "total_harga INTEGER NOT NULL DEFAULT 0, "
                + "waktu_simpan TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS nota_detail ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nota_id INTEGER NOT NULL, "
                + "nama_barang TEXT NOT NULL, "
                + "qty INTEGER NOT NULL DEFAULT 0, "
                + "total_butir INTEGER, "
                + "FOREIGN KEY (nota_id) REFERENCES nota_header (id) ON DELETE CASCADE)");
    }
}

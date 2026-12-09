package com.notatoko;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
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

    /** Satu database dari file ZIP yang akan diimport. finalTitle null = dilewati. */
    public static class ImportItem {
        public final File temp;
        public final String title;
        public final int tableCount;
        public String finalTitle;

        ImportItem(File temp, String title, int tableCount) {
            this.temp = temp;
            this.title = title;
            this.tableCount = tableCount;
        }
    }

    private static final long MAX_ENTRY_BYTES = 50L * 1024 * 1024;
    private static final int MAX_ENTRIES = 500;

    private final File dir;

    /**
     * Database disimpan di Android/data/(nama paket)/files/nota_sqlite pada penyimpanan
     * internal. Jika penyimpanan itu tidak tersedia, dipakai folder privat aplikasi.
     */
    public NotaRepository(Context context) {
        Context app = context.getApplicationContext();
        File legacy = new File(app.getFilesDir(), "nota_sqlite");
        File external = app.getExternalFilesDir(null);
        File chosen = legacy;
        if (external != null) {
            File candidate = new File(external, "nota_sqlite");
            if (candidate.isDirectory() || candidate.mkdirs()) chosen = candidate;
        }
        dir = chosen;
        if (!dir.exists()) dir.mkdirs();
        if (!dir.equals(legacy)) moveLegacyFiles(legacy);
    }

    /** Memindahkan database lama (versi sebelumnya) ke lokasi baru, tanpa menimpa. */
    private void moveLegacyFiles(File legacy) {
        File[] old = legacy.listFiles();
        if (old == null) return;
        for (File f : old) {
            File target = new File(dir, f.getName());
            if (!f.isFile() || target.exists()) continue;
            try {
                copyFile(f, target);
                f.delete();
            } catch (IOException e) {
                target.delete();
            }
        }
    }

    private File[] dbFiles() {
        File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".db"));
        return files == null ? new File[0] : files;
    }

    public boolean exists(String fileName) {
        return new File(dir, fileName).exists();
    }

    /** Menulis semua file .db ke ZIP. Mengembalikan jumlah database. */
    public int exportZip(OutputStream out) throws IOException {
        int count = 0;
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (File f : dbFiles()) {
                zip.putNextEntry(new ZipEntry(f.getName()));
                try (InputStream in = new FileInputStream(f)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) zip.write(buf, 0, n);
                }
                zip.closeEntry();
                count++;
            }
        }
        return count;
    }

    /**
     * Mengekstrak database valid dari ZIP ke folder sementara. Hanya file .db yang diambil,
     * dan nama foldernya diabaikan sehingga tidak bisa menulis ke luar folder tujuan.
     */
    public List<ImportItem> readZip(InputStream in, File tempDir) throws IOException {
        clearTemp(tempDir);
        tempDir.mkdirs();
        List<ImportItem> items = new ArrayList<>();
        int entries = 0;
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++entries > MAX_ENTRIES) throw new IOException("terlalu banyak file di dalam ZIP");
                String name = entry.getName();
                name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
                if (entry.isDirectory() || name.startsWith(".")
                        || !name.toLowerCase(Locale.ROOT).endsWith(".db")) {
                    continue;
                }
                File temp = new File(tempDir, items.size() + "_" + System.nanoTime() + ".db");
                long total = 0;
                try (OutputStream out = new FileOutputStream(temp)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = zip.read(buf)) > 0) {
                        total += n;
                        if (total > MAX_ENTRY_BYTES) throw new IOException("file di dalam ZIP terlalu besar");
                        out.write(buf, 0, n);
                    }
                }
                Group g = loadFile(temp, name);
                String title = readTitle(temp);
                if (g == null || title == null) {
                    temp.delete();
                    continue;
                }
                items.add(new ImportItem(temp, title, g.tableCount));
            }
        }
        return items;
    }

    private String readTitle(File file) {
        try {
            SQLiteDatabase db = SQLiteDatabase.openDatabase(
                    file.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            try (Cursor c = db.rawQuery("SELECT nama_kelompok FROM nota_meta LIMIT 1", null)) {
                if (!c.moveToFirst()) return null;
                String t = c.getString(0);
                return t == null || t.trim().isEmpty() ? null : t.trim();
            } finally {
                db.close();
            }
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Menyalin database hasil import ke folder database. Nama sama akan ditimpa. */
    public void applyImport(ImportItem item) throws IOException {
        String title = item.finalTitle.trim();
        File target = new File(dir, fileNameFor(title));
        SQLiteDatabase.deleteDatabase(target);
        copyFile(item.temp, target);
        if (!title.equals(item.title)) {
            SQLiteDatabase db = SQLiteDatabase.openDatabase(
                    target.getAbsolutePath(), null, SQLiteDatabase.OPEN_READWRITE);
            try {
                ContentValues v = new ContentValues();
                v.put("nama_kelompok", title);
                db.update("nota_meta", v, null, null);
            } finally {
                db.close();
            }
        }
    }

    public void clearTemp(File tempDir) {
        File[] files = tempDir.listFiles();
        if (files != null) {
            for (File f : files) f.delete();
        }
        tempDir.delete();
    }

    private static void copyFile(File from, File to) throws IOException {
        try (InputStream in = new FileInputStream(from);
             OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    public List<Group> listGroups() {
        List<Group> result = new ArrayList<>();
        for (File f : dbFiles()) {
            Group g = load(f.getName());
            if (g != null) result.add(g);
        }
        Collections.sort(result, (a, b) -> b.waktuSimpan.compareTo(a.waktuSimpan));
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
        return loadFile(new File(dir, fileName), fileName);
    }

    private Group loadFile(File file, String fileName) {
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

    static String fileNameFor(String title) {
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

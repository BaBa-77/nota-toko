import os
import sqlite3
from datetime import datetime
from kivy.app import App
from kivy.core.window import Window
from kivy.metrics import dp, sp
from kivy.properties import NumericProperty
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.button import Button
from kivy.uix.label import Label
from kivy.uix.popup import Popup
from kivy.uix.scrollview import ScrollView
from kivy.utils import platform

DB_FILE = "nota_toko.db"

ATURAN_BUTIR = {
    "T. Curah": None,
    "T. Asin": 6,
    "T. Negri Pack": None,
    "T. Puyuh": 20,
    "T. Kampung": 6,
}


class DatabaseNota:
    def __init__(self, db_path=DB_FILE):
        self.db_path = db_path
        self.buat_tabel()

    def koneksi(self):
        return sqlite3.connect(self.db_path)

    def buat_tabel(self):
        with self.koneksi() as conn:
            cursor = conn.cursor()
            cursor.execute("""
                CREATE TABLE IF NOT EXISTS nota_header (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    nomor_urut INTEGER NOT NULL,
                    tuan_toko TEXT NOT NULL,
                    total_harga INTEGER NOT NULL DEFAULT 0,
                    waktu_simpan TEXT NOT NULL
                )
            """)
            cursor.execute("""
                CREATE TABLE IF NOT EXISTS nota_detail (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    nota_id INTEGER NOT NULL,
                    nama_barang TEXT NOT NULL,
                    qty INTEGER NOT NULL DEFAULT 0,
                    total_butir INTEGER,
                    FOREIGN KEY (nota_id) REFERENCES nota_header (id) ON DELETE CASCADE
                )
            """)
            conn.commit()

    def simpan_batch_nota(self, daftar_nota):
        waktu_sekarang = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        jumlah_tersimpan = 0

        with self.koneksi() as conn:
            cursor = conn.cursor()
            for item in daftar_nota:
                cursor.execute(
                    """
                    INSERT INTO nota_header (nomor_urut, tuan_toko, total_harga, waktu_simpan)
                    VALUES (?, ?, ?, ?)
                    """,
                    (
                        item["nomor_urut"],
                        item["tuan_toko"],
                        item["total_harga"],
                        waktu_sekarang,
                    ),
                )
                nota_id = cursor.lastrowid

                for nama_barang, qty in item["items"].items():
                    pengali = ATURAN_BUTIR.get(nama_barang)
                    butir = (qty * pengali) if pengali is not None else None
                    cursor.execute(
                        """
                        INSERT INTO nota_detail (nota_id, nama_barang, qty, total_butir)
                        VALUES (?, ?, ?, ?)
                        """,
                        (nota_id, nama_barang, qty, butir),
                    )
                jumlah_tersimpan += 1
            conn.commit()

        return jumlah_tersimpan

    def ambil_riwayat_terakhir(self, limit=10):
        with self.koneksi() as conn:
            cursor = conn.cursor()
            cursor.execute(
                """
                SELECT id, nomor_urut, tuan_toko, total_harga, waktu_simpan
                FROM nota_header
                ORDER BY id DESC
                LIMIT ?
                """,
                (limit,),
            )
            headers = cursor.fetchall()

            hasil = []
            for h_id, no_urut, toko, total, waktu in headers:
                cursor.execute(
                    """
                    SELECT nama_barang, qty, total_butir
                    FROM nota_detail
                    WHERE nota_id = ?
                    ORDER BY id ASC
                    """,
                    (h_id,),
                )
                details = cursor.fetchall()
                hasil.append(
                    {
                        "id": h_id,
                        "nomor_urut": no_urut,
                        "tuan_toko": toko,
                        "total_harga": total,
                        "waktu": waktu,
                        "details": details,
                    }
                )
            return hasil


class KartuNota(BoxLayout):
    nomor_urut = NumericProperty(1)

    def reset_kartu(self):
        self.ids.input_tuan_toko.text = ""
        self.ids.qty_curah.text = ""
        self.ids.qty_asin.text = ""
        self.ids.qty_negri.text = ""
        self.ids.qty_puyuh.text = ""
        self.ids.qty_kampung.text = ""
        self.ids.input_total.text = ""


class FormNotaLayout(BoxLayout):
    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        # Di Android, database disimpan di folder data aplikasi
        # agar tidak tertimpa saat aplikasi diperbarui.
        db_path = DB_FILE
        if platform == "android":
            db_path = os.path.join(App.get_running_app().user_data_dir, DB_FILE)
        self.db = DatabaseNota(db_path)
        self.jumlah_nota = 0
        self.tambah_tabel_baru()

    def _ke_int(self, teks):
        teks_bersih = (teks or "").strip()
        return int(teks_bersih) if teks_bersih.isdigit() else 0

    def hitung_total_qty(self):
        total_qty = {
            "curah": 0,
            "asin": 0,
            "negri": 0,
            "puyuh": 0,
            "kampung": 0,
        }

        for kartu in self.ids.wadah_nota.children:
            total_qty["curah"] += self._ke_int(kartu.ids.qty_curah.text)
            total_qty["asin"] += self._ke_int(kartu.ids.qty_asin.text)
            total_qty["negri"] += self._ke_int(kartu.ids.qty_negri.text)
            total_qty["puyuh"] += self._ke_int(kartu.ids.qty_puyuh.text)
            total_qty["kampung"] += self._ke_int(kartu.ids.qty_kampung.text)

        self.ids.total_qty_curah.text = str(total_qty["curah"])
        self.ids.total_qty_asin.text = str(total_qty["asin"])
        self.ids.total_qty_negri.text = str(total_qty["negri"])
        self.ids.total_qty_puyuh.text = str(total_qty["puyuh"])
        self.ids.total_qty_kampung.text = str(total_qty["kampung"])

        self.ids.total_butir_asin.text = str(total_qty["asin"] * 6)
        self.ids.total_butir_puyuh.text = str(total_qty["puyuh"] * 20)
        self.ids.total_butir_kampung.text = str(total_qty["kampung"] * 6)

    def tambah_tabel_baru(self):
        self.jumlah_nota += 1
        nota_baru = KartuNota(nomor_urut=self.jumlah_nota)
        self.ids.wadah_nota.add_widget(nota_baru)
        self.ids.label_info.text = f"Tabel Nota #{self.jumlah_nota} ditambahkan."

    def hapus_tabel_terakhir(self):
        wadah = self.ids.wadah_nota
        if len(wadah.children) > 1:
            wadah.remove_widget(wadah.children[0])
            self.jumlah_nota -= 1
            self.hitung_total_qty()
            self.ids.label_info.text = f"Tabel terakhir dihapus. Total aktif: {self.jumlah_nota} tabel."
        else:
            self.ids.label_info.text = "Minimal harus ada 1 tabel nota!"

    def simpan_semua_nota(self):
        daftar_kartu = list(reversed(self.ids.wadah_nota.children))
        payload_nota = []

        for kartu in daftar_kartu:
            toko = kartu.ids.input_tuan_toko.text.strip() or "-"
            total = self._ke_int(kartu.ids.input_total.text)
            items = {
                "T. Curah": self._ke_int(kartu.ids.qty_curah.text),
                "T. Asin": self._ke_int(kartu.ids.qty_asin.text),
                "T. Negri Pack": self._ke_int(kartu.ids.qty_negri.text),
                "T. Puyuh": self._ke_int(kartu.ids.qty_puyuh.text),
                "T. Kampung": self._ke_int(kartu.ids.qty_kampung.text),
            }
            payload_nota.append(
                {
                    "nomor_urut": kartu.nomor_urut,
                    "tuan_toko": toko,
                    "total_harga": total,
                    "items": items,
                }
            )

        jumlah = self.db.simpan_batch_nota(payload_nota)
        self.ids.label_info.text = f"Tersimpan {jumlah} nota ke {DB_FILE}."
        print(f"[SQLite] {jumlah} nota berhasil disimpan ke '{DB_FILE}'.")

    def lihat_riwayat_db(self):
        riwayat = self.db.ambil_riwayat_terakhir(limit=10)

        daftar = BoxLayout(orientation="vertical", size_hint_y=None, spacing=dp(12))
        daftar.bind(minimum_height=daftar.setter("height"))

        # Satu Label per nota supaya teks panjang tetap tampil di HP.
        for row in riwayat:
            baris = [
                f"Nota #{row['nomor_urut']} | {row['tuan_toko']}",
                f"Total: Rp {row['total_harga']}",
                f"Waktu: {row['waktu']}",
            ]
            for barang, qty, butir in row["details"]:
                info_butir = f" -> {butir} butir" if butir is not None else ""
                baris.append(f"   - {barang}: {qty}{info_butir}")
            daftar.add_widget(self._label_riwayat("\n".join(baris)))

        if not riwayat:
            daftar.add_widget(self._label_riwayat("Belum ada data di database."))

        scroll = ScrollView(do_scroll_x=False)
        scroll.add_widget(daftar)
        tombol_tutup = Button(text="Tutup", size_hint_y=None, height=dp(44))
        isi = BoxLayout(orientation="vertical", padding=dp(8), spacing=dp(8))
        isi.add_widget(scroll)
        isi.add_widget(tombol_tutup)

        popup = Popup(title="Riwayat (10 terakhir)", content=isi, size_hint=(0.95, 0.9))
        tombol_tutup.bind(on_release=popup.dismiss)
        popup.open()
        self.ids.label_info.text = f"Menampilkan {len(riwayat)} data terakhir."

    def _label_riwayat(self, teks):
        label = Label(text=teks, size_hint_y=None, halign="left", font_size=sp(14))
        label.bind(
            width=lambda obj, lebar: setattr(obj, "text_size", (lebar, None)),
            texture_size=lambda obj, ukuran: setattr(obj, "height", ukuran[1]),
        )
        return label


class NotaApp(App):
    def build(self):
        # Geser layar agar kolom yang diketik tidak tertutup keyboard.
        Window.softinput_mode = "below_target"
        return FormNotaLayout()


if __name__ == "__main__":
    NotaApp().run()
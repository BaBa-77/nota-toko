package com.notatoko;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.function.Consumer;

public class MainActivity extends Activity implements HistoryDialog.Actions {

    private static final int MENU_SAVE = 1;
    private static final int MENU_HISTORY = 2;
    private static final int MENU_DELETE_LAST = 3;
    private static final int MENU_EXPORT_PDF = 4;
    private static final int MENU_EXPORT_EXCEL = 5;
    private static final int MENU_RECAP = 6;

    // Kode permintaan untuk dialog "Simpan ke..." bawaan Android
    private static final int REQUEST_PDF = 101;
    private static final int REQUEST_EXCEL = 102;

    private static final String MIME_PDF = "application/pdf";
    private static final String MIME_EXCEL =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final List<NotaDraft> cards = new ArrayList<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private Ui ui;
    private NotaRepository repository;
    private HeaderView header;
    private ScrollView scroll;
    private LinearLayout cardList;
    private HistoryDialog history;
    private CombinedRecapDialog recap;
    private boolean saving;
    private PoReport pendingExport;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new Ui(this);
        repository = new NotaRepository(this);
        history = new HistoryDialog(this, ui, this);
        cards.add(new NotaDraft(1));
        setContentView(buildScreen());
        renderCards();
    }

    @Override
    protected void onDestroy() {
        history.dismiss();
        if (recap != null) recap.dismiss();
        io.shutdown();
        super.onDestroy();
    }

    private View buildScreen() {
        LinearLayout root = ui.column();
        root.setBackgroundColor(Ui.BG);
        // Hindari status bar, tombol navigasi, dan keyboard (wajib sejak Android 15).
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        // Agar kolom input tidak otomatis fokus saat aplikasi dibuka.
        root.setFocusableInTouchMode(true);

        header = new HeaderView(ui);
        root.addView(header.view);
        root.addView(ui.divider(), ui.full(ui.dp(1), 0));

        scroll = new ScrollView(this);
        cardList = ui.column();
        cardList.setPadding(ui.dp(12), 0, ui.dp(12), ui.dp(12));
        scroll.addView(cardList);
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1));

        LinearLayout bar = ui.row();
        bar.setBackgroundColor(Ui.CARD);
        bar.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
        TextView add = ui.button(getString(R.string.action_add_card), Ui.SKY, Ui.TEXT);
        add.setOnClickListener(v -> addCard());
        bar.addView(add, ui.weight(1, ui.dp(48), 0));
        TextView menu = ui.button("☰", Ui.CELL, Ui.TEXT);
        menu.setContentDescription(getString(R.string.action_open_menu));
        menu.setOnClickListener(this::showMenu);
        LinearLayout.LayoutParams menuParams = new LinearLayout.LayoutParams(ui.dp(56), ui.dp(48));
        menuParams.setMarginStart(ui.dp(8));
        bar.addView(menu, menuParams);
        root.addView(bar);
        return root;
    }

    private void renderCards() {
        cardList.removeAllViews();
        for (NotaDraft draft : cards) addCardView(draft);
        header.update(cards);
    }

    private void addCardView(NotaDraft draft) {
        View view = CardView.create(ui, draft, () -> header.update(cards), () -> confirmClear(draft));
        cardList.addView(view, ui.full(Ui.WRAP, 12));
    }

    private void addCard() {
        NotaDraft draft = new NotaDraft(cards.size() + 1);
        cards.add(draft);
        addCardView(draft);
        header.update(cards);
        View last = cardList.getChildAt(cardList.getChildCount() - 1);
        scroll.post(() -> scroll.smoothScrollTo(0, last.getTop()));
        toast("Tabel No. " + draft.nomorUrut + " ditambahkan.");
    }

    private void confirmClear(NotaDraft draft) {
        int no = draft.nomorUrut;
        confirm(getString(R.string.confirm_clear_title, no),
                getString(R.string.confirm_clear_message, no),
                getString(R.string.action_clear_card), () -> {
                    draft.clear();
                    renderCards();
                    toast("Tabel No. " + no + " dikosongkan.");
                });
    }

    private void confirmRemoveLast() {
        if (cards.size() <= 1) {
            toast("Minimal harus ada 1 tabel nota!");
            return;
        }
        int no = cards.get(cards.size() - 1).nomorUrut;
        confirm(getString(R.string.confirm_delete_last_title, no),
                getString(R.string.confirm_delete_last_message, no),
                getString(R.string.action_confirm_delete), () -> {
                    cards.remove(cards.size() - 1);
                    cardList.removeViewAt(cardList.getChildCount() - 1);
                    header.update(cards);
                    toast("Tabel terakhir dihapus. Total aktif: " + cards.size() + " tabel.");
                });
    }

    private void showMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor, Gravity.END);
        Menu menu = popup.getMenu();
        menu.add(0, MENU_SAVE, 0, R.string.action_save_sqlite);
        menu.add(0, MENU_HISTORY, 1, R.string.action_history_sqlite);
        menu.add(0, MENU_RECAP, 2, R.string.action_recap);
        menu.add(0, MENU_EXPORT_PDF, 3, R.string.action_export_pdf);
        menu.add(0, MENU_EXPORT_EXCEL, 4, R.string.action_export_excel);
        menu.add(0, MENU_DELETE_LAST, 5, R.string.action_delete_last);
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case MENU_SAVE:
                    onSaveClicked();
                    return true;
                case MENU_HISTORY:
                    openHistory();
                    return true;
                case MENU_RECAP:
                    openRecap();
                    return true;
                case MENU_EXPORT_PDF:
                    chooseExportFile(REQUEST_PDF, MIME_PDF, ".pdf");
                    return true;
                case MENU_EXPORT_EXCEL:
                    chooseExportFile(REQUEST_EXCEL, MIME_EXCEL, ".xlsx");
                    return true;
                case MENU_DELETE_LAST:
                    confirmRemoveLast();
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private List<NotaDraft> filledCards() {
        List<NotaDraft> filled = new ArrayList<>();
        for (NotaDraft d : cards) {
            if (d.hasData()) filled.add(d.copy());
        }
        return filled;
    }

    private void onSaveClicked() {
        int count = filledCards().size();
        if (count == 0) {
            toast("Tidak ada data nota untuk disimpan. Isi minimal 1 tabel.");
            return;
        }
        String title = header.titleInput.getText().toString().trim();
        if (!title.isEmpty()) {
            save(title);
            return;
        }
        EditText name = ui.input("", getString(R.string.hint_group_name), 15, Ui.TEXT);
        new AlertDialog.Builder(this)
                .setTitle(R.string.save_group_title)
                .setMessage(getString(R.string.save_group_subtitle, count))
                .setView(name)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm_save,
                        (d, w) -> save(name.getText().toString()))
                .show();
    }

    private void save(String title) {
        if (saving) return;
        List<NotaDraft> drafts = filledCards();
        saving = true;
        io.execute(() -> {
            try {
                NotaRepository.Group saved = repository.save(title, drafts);
                runOnUiThread(() -> {
                    saving = false;
                    header.titleInput.setText(saved.namaKelompok);
                    toast("Tersimpan " + saved.tableCount + " tabel berisi data ke "
                            + saved.fileName + ".");
                });
            } catch (RuntimeException e) {
                runOnUiThread(() -> {
                    saving = false;
                    toast("Gagal menyimpan SQLite: " + e.getMessage());
                });
            }
        });
    }

    /** Pengguna memilih sendiri folder tujuan, jadi tidak perlu izin penyimpanan. */
    private void chooseExportFile(int request, String mime, String extension) {
        List<NotaDraft> filled = filledCards();
        if (filled.isEmpty()) {
            toast("Tidak ada data nota untuk diexport. Isi minimal 1 tabel.");
            return;
        }
        pendingExport = new PoReport(filled);

        String title = header.titleInput.getText().toString()
                .replaceAll("[^a-zA-Z0-9_\\- ]", "").trim();
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        String name = "PO Telur " + (title.isEmpty() ? "" : title + " ") + date + extension;

        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mime);
        intent.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(intent, request);
        } catch (ActivityNotFoundException e) {
            toast("HP ini tidak punya pengelola file untuk menyimpan.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQUEST_PDF && request != REQUEST_EXCEL) return;
        PoReport report = pendingExport;
        pendingExport = null;
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (report == null) {
            toast("Export terputus. Silakan ulangi.");
            return;
        }
        Uri uri = data.getData();
        io.execute(() -> {
            String message;
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new IOException("file tidak bisa dibuka");
                if (request == REQUEST_PDF) {
                    PdfExporter.write(report, out);
                    message = "File PDF tersimpan.";
                } else {
                    XlsxExporter.write(report, out);
                    message = "File Excel tersimpan.";
                }
            } catch (IOException | RuntimeException e) {
                message = "Gagal export: " + e.getMessage();
            }
            String shown = message;
            runOnUiThread(() -> toast(shown));
        });
    }

    private void openHistory() {
        inBackground(repository::listGroups, groups -> {
            history.showList(groups);
            toast("Menampilkan " + groups.size() + " file SQLite kelompok nota.");
        });
    }

    private void openRecap() {
        inBackground(repository::listGroups, groups -> {
            if (groups.isEmpty()) {
                toast(getString(R.string.history_empty));
                return;
            }
            if (recap != null) recap.dismiss();
            recap = new CombinedRecapDialog(this, ui, groups);
            recap.show();
        });
    }

    @Override
    public void open(String fileName) {
        inBackground(() -> repository.load(fileName), group -> {
            if (!history.isShowing()) return;
            if (group == null) {
                toast("File " + fileName + " tidak bisa dibaca.");
            } else {
                history.showDetail(group);
            }
        });
    }

    @Override
    public void back() {
        inBackground(repository::listGroups, groups -> {
            if (history.isShowing()) history.showList(groups);
        });
    }

    @Override
    public void delete(String fileName) {
        inBackground(() -> {
            repository.delete(fileName);
            return repository.listGroups();
        }, groups -> {
            if (history.isShowing()) history.showList(groups);
            toast("File " + fileName + " dihapus.");
        });
    }

    @Override
    public void load(NotaRepository.Group group) {
        if (group.notas.isEmpty()) return;
        cards.clear();
        for (NotaRepository.Nota nota : group.notas) {
            NotaDraft draft = new NotaDraft(cards.size() + 1);
            draft.tuanToko = "-".equals(nota.tuanToko) ? "" : nota.tuanToko;
            draft.totalHarga = nota.totalHarga > 0 ? String.valueOf(nota.totalHarga) : "";
            for (NotaRepository.Item item : nota.items) {
                EggProduct p = EggProduct.fromName(item.namaBarang);
                if (p != null && item.qty > 0) draft.qty[p.ordinal()] = String.valueOf(item.qty);
            }
            cards.add(draft);
        }
        header.titleInput.setText(group.namaKelompok);
        renderCards();
        scroll.scrollTo(0, 0);
        history.dismiss();
        toast("Kelompok \"" + group.namaKelompok + "\" dimuat (" + cards.size() + " tabel).");
    }

    /** Jalankan akses database di luar thread UI. */
    private <T> void inBackground(Supplier<T> work, Consumer<T> done) {
        io.execute(() -> {
            T result = work.get();
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) done.accept(result);
            });
        });
    }

    private void confirm(String title, String message, String yes, Runnable action) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(yes, (d, w) -> action.run())
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}

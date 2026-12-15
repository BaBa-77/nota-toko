package com.notatoko;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.function.Consumer;

public class MainActivity extends Activity implements HistoryDialog.Actions {

    private static final int MENU_HISTORY = 2;
    private static final int MENU_DELETE_LAST = 3;
    private static final int MENU_EXPORT_PDF = 4;
    private static final int MENU_EXPORT_EXCEL = 5;
    private static final int MENU_IMPORT_EXPORT = 10;
    private static final int MENU_RECAP = 6;
    private static final int MENU_SAVE_ALL = 7;
    private static final int MENU_EXPORT_DB = 8;
    private static final int MENU_IMPORT_DB = 9;
    private static final int MENU_SET_PRICES = 11;

    // Kode permintaan untuk dialog "Simpan ke..." bawaan Android
    private static final int REQUEST_PDF = 101;
    private static final int REQUEST_EXCEL = 102;
    private static final int REQUEST_EXPORT_DB = 103;
    private static final int REQUEST_IMPORT_DB = 104;

    private static final String MIME_PDF = "application/pdf";
    private static final String MIME_EXCEL =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final List<TabState> tabs = new ArrayList<>();
    private int activeTab;
    private int nextTabNumber = 1;
    private List<NotaDraft> cards;
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private Ui ui;
    private NotaRepository repository;
    private TabBar tabBar;
    private HeaderView header;
    private ScrollView scroll;
    private LinearLayout cardList;
    private HistoryDialog history;
    private CombinedRecapDialog recap;
    private boolean saving;
    private PoReport pendingExport;
    private PriceSettings priceSettings;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new Ui(this);
        repository = new NotaRepository(this);
        priceSettings = new PriceSettings(this);
        history = new HistoryDialog(this, ui, this);
        tabs.add(new TabState(nextTabNumber++));
        cards = tabs.get(0).cards;
        setContentView(buildScreen());
        renderCards();
        refreshTabs();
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

        tabBar = new TabBar(ui, new TabBar.Listener() {
            @Override public void onSelect(int index) { switchTo(index); }
            @Override public void onClose(int index) { confirmCloseTab(index); }
            @Override public void onAdd() { addTab(); }
        });
        root.addView(tabBar.view);

        header = new HeaderView(ui);
        header.titleInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                tabs.get(activeTab).title = s.toString();
                refreshTabs();
            }
        });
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
        TextView save = ui.button(getString(R.string.action_save_short), Ui.EMERALD, Ui.TEXT);
        save.setContentDescription(getString(R.string.action_save_sqlite));
        save.setOnClickListener(v -> onSaveClicked());
        bar.addView(save, ui.weight(1, ui.dp(48), 0));
        TextView add = ui.button(getString(R.string.action_add_card), Ui.SKY, Ui.TEXT);
        add.setOnClickListener(v -> addCard());
        bar.addView(add, ui.weight(1.4f, ui.dp(48), 8));
        TextView menu = ui.button("☰", Ui.CELL, Ui.TEXT);
        menu.setContentDescription(getString(R.string.action_open_menu));
        menu.setOnClickListener(this::showMenu);
        LinearLayout.LayoutParams menuParams = new LinearLayout.LayoutParams(ui.dp(56), ui.dp(48));
        menuParams.setMarginStart(ui.dp(8));
        bar.addView(menu, menuParams);
        root.addView(bar);
        return root;
    }

    private TabState currentTab() {
        return tabs.get(activeTab);
    }

    private void refreshTabs() {
        tabBar.render(tabs, activeTab);
    }

    private void switchTo(int index) {
        activeTab = index;
        cards = tabs.get(index).cards;
        header.titleInput.setText(tabs.get(index).title);
        renderCards();
        scroll.scrollTo(0, 0);
        refreshTabs();
    }

    private void addTab() {
        tabs.add(new TabState(nextTabNumber++));
        switchTo(tabs.size() - 1);
    }

    private void confirmCloseTab(int index) {
        if (tabs.size() <= 1) {
            toast("Minimal harus ada 1 tab!");
            return;
        }
        TabState tab = tabs.get(index);
        confirm(getString(R.string.tab_close_title),
                getString(R.string.tab_close_message, tab.label()),
                getString(R.string.tab_action_close), () -> {
                    int position = tabs.indexOf(tab);
                    if (position < 0) return;
                    tabs.remove(position);
                    if (position < activeTab) {
                        activeTab--;
                        refreshTabs();
                    } else if (position == activeTab) {
                        switchTo(Math.min(position, tabs.size() - 1));
                    } else {
                        refreshTabs();
                    }
                    toast("Tab ditutup.");
                });
    }

    private void renderCards() {
        cardList.removeAllViews();
        for (NotaDraft draft : cards) addCardView(draft);
        header.update(cards);
    }

    private void addCardView(NotaDraft draft) {
        View view = CardView.create(ui, draft, priceSettings,
                () -> header.update(cards), () -> confirmClear(draft));
        cardList.addView(view, ui.full(Ui.WRAP, 10));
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
        menu.add(0, MENU_SAVE_ALL, 0, R.string.action_save_all_tabs);
        menu.add(0, MENU_HISTORY, 1, R.string.action_history_sqlite);
        menu.add(0, MENU_RECAP, 2, R.string.action_recap);
        menu.add(0, MENU_IMPORT_EXPORT, 3, R.string.action_import_export);
        menu.add(0, MENU_SET_PRICES, 4, R.string.action_set_prices);
        menu.add(0, MENU_DELETE_LAST, 5, R.string.action_delete_last);
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case MENU_SAVE_ALL:
                    saveAllTabs();
                    return true;
                case MENU_HISTORY:
                    openHistory();
                    return true;
                case MENU_RECAP:
                    openRecap();
                    return true;
                case MENU_IMPORT_EXPORT:
                    showImportExportMenu(anchor);
                    return true;
                case MENU_SET_PRICES:
                    PriceDialog.show(this, ui, priceSettings);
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

    /** Sub-menu: empat pilihan export dan import dikelompokkan di sini. */
    private void showImportExportMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor, Gravity.END);
        Menu menu = popup.getMenu();
        menu.add(0, MENU_EXPORT_PDF, 0, R.string.action_export_pdf);
        menu.add(0, MENU_EXPORT_EXCEL, 1, R.string.action_export_excel);
        menu.add(0, MENU_EXPORT_DB, 2, R.string.action_export_db);
        menu.add(0, MENU_IMPORT_DB, 3, R.string.action_import_db);
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case MENU_EXPORT_PDF:
                    chooseExportFile(REQUEST_PDF, MIME_PDF, ".pdf");
                    return true;
                case MENU_EXPORT_EXCEL:
                    chooseExportFile(REQUEST_EXCEL, MIME_EXCEL, ".xlsx");
                    return true;
                case MENU_EXPORT_DB:
                    chooseDatabaseExport();
                    return true;
                case MENU_IMPORT_DB:
                    chooseDatabaseImport();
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
        showDialog(new AlertDialog.Builder(this)
                .setTitle(R.string.save_group_title)
                .setMessage(getString(R.string.save_group_subtitle, count))
                .setView(name)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm_save,
                        (d, w) -> save(name.getText().toString()))
                );
    }

    private void save(String title) {
        if (saving) return;
        List<NotaDraft> drafts = filledCards();
        TabState tab = currentTab();
        saving = true;
        io.execute(() -> {
            try {
                NotaRepository.Group saved = repository.save(title, drafts);
                runOnUiThread(() -> {
                    saving = false;
                    tab.title = saved.namaKelompok;
                    if (tab == currentTab()) {
                        header.titleInput.setText(saved.namaKelompok);
                    } else {
                        refreshTabs();
                    }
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

    /** Menyimpan setiap tab yang berisi data; semua tab itu wajib sudah bernama. */
    private void saveAllTabs() {
        if (saving) return;
        List<String> titles = new ArrayList<>();
        List<List<NotaDraft>> data = new ArrayList<>();
        for (TabState t : tabs) {
            List<NotaDraft> filled = new ArrayList<>();
            for (NotaDraft d : t.cards) {
                if (d.hasData()) filled.add(d.copy());
            }
            if (filled.isEmpty()) continue;
            String name = t.title.trim();
            if (name.isEmpty()) {
                toast("Nama kelompok belum diisi pada tab \"" + t.label() + "\".");
                return;
            }
            for (String other : titles) {
                if (other.equalsIgnoreCase(name)) {
                    toast("Nama kelompok \"" + name + "\" dipakai dua tab. Ganti salah satunya.");
                    return;
                }
            }
            titles.add(name);
            data.add(filled);
        }
        if (titles.isEmpty()) {
            toast("Tidak ada tab berisi data untuk disimpan.");
            return;
        }

        saving = true;
        io.execute(() -> {
            int saved = 0;
            String error = null;
            for (int i = 0; i < titles.size(); i++) {
                try {
                    repository.save(titles.get(i), data.get(i));
                    saved++;
                } catch (RuntimeException e) {
                    error = e.getMessage();
                    break;
                }
            }
            int count = saved;
            String failure = error;
            runOnUiThread(() -> {
                saving = false;
                if (failure == null) {
                    toast("Tersimpan " + count + " tab.");
                } else {
                    toast("Tersimpan " + count + " dari " + titles.size()
                            + " tab. Gagal: " + failure);
                }
            });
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
        if (request == REQUEST_EXPORT_DB || request == REQUEST_IMPORT_DB) {
            if (result == RESULT_OK && data != null && data.getData() != null) {
                if (request == REQUEST_EXPORT_DB) {
                    writeDatabaseZip(data.getData());
                } else {
                    startImport(data.getData());
                }
            }
            return;
        }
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

    private void chooseDatabaseExport() {
        inBackground(repository::listGroups, groups -> {
            if (groups.isEmpty()) {
                toast(getString(R.string.history_empty));
                return;
            }
            String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/zip");
            intent.putExtra(Intent.EXTRA_TITLE, "Nota Toko Database " + date + ".zip");
            try {
                startActivityForResult(intent, REQUEST_EXPORT_DB);
            } catch (ActivityNotFoundException e) {
                toast("HP ini tidak punya pengelola file untuk menyimpan.");
            }
        });
    }

    private void chooseDatabaseImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/zip", "application/x-zip-compressed", "application/octet-stream"});
        try {
            startActivityForResult(intent, REQUEST_IMPORT_DB);
        } catch (ActivityNotFoundException e) {
            toast("HP ini tidak punya pengelola file untuk memilih.");
        }
    }

    private void writeDatabaseZip(Uri uri) {
        io.execute(() -> {
            String message;
            try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new IOException("file tidak bisa dibuka");
                int count = repository.exportZip(out);
                message = count + " database diexport ke ZIP.";
            } catch (IOException | RuntimeException e) {
                message = "Gagal export: " + e.getMessage();
            }
            String shown = message;
            runOnUiThread(() -> toast(shown));
        });
    }

    private void startImport(Uri uri) {
        io.execute(() -> {
            List<NotaRepository.ImportItem> items = null;
            String failure = null;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException("file tidak bisa dibuka");
                items = repository.readZip(in, new File(getCacheDir(), "import_tmp"));
            } catch (IOException | RuntimeException e) {
                failure = e.getMessage();
            }
            List<NotaRepository.ImportItem> found = items;
            String error = failure;
            runOnUiThread(() -> {
                if (error != null) {
                    toast("Gagal import: " + error);
                } else if (found.isEmpty()) {
                    toast("Tidak ada database (.db) yang valid di dalam ZIP.");
                } else {
                    processImport(found, 0, new HashSet<String>());
                }
            });
        });
    }

    /** Menentukan nama akhir tiap database satu per satu; yang bentrok ditanyakan dulu. */
    private void processImport(List<NotaRepository.ImportItem> items, int index, Set<String> claimed) {
        if (isFinishing() || isDestroyed()) return;
        if (index >= items.size()) {
            applyImport(items);
            return;
        }
        NotaRepository.ImportItem item = items.get(index);
        String file = NotaRepository.fileNameFor(item.title);
        if (!repository.exists(file) && !claimed.contains(file)) {
            item.finalTitle = item.title;
            claimed.add(file);
            processImport(items, index + 1, claimed);
            return;
        }
        ImportConflictDialog.show(this, ui, item, repository, claimed, (action, title) -> {
            if (title != null) {
                item.finalTitle = title;
                claimed.add(NotaRepository.fileNameFor(title));
            }
            processImport(items, index + 1, claimed);
        });
    }

    private void applyImport(List<NotaRepository.ImportItem> items) {
        io.execute(() -> {
            int added = 0;
            int replaced = 0;
            int skipped = 0;
            String failure = null;
            for (NotaRepository.ImportItem item : items) {
                if (item.finalTitle == null) {
                    skipped++;
                    continue;
                }
                try {
                    boolean existed = repository.exists(NotaRepository.fileNameFor(item.finalTitle));
                    repository.applyImport(item);
                    if (existed) replaced++; else added++;
                } catch (IOException | RuntimeException e) {
                    failure = e.getMessage();
                    break;
                }
            }
            repository.clearTemp(new File(getCacheDir(), "import_tmp"));
            String message = failure == null
                    ? "Import selesai: " + added + " ditambahkan, " + replaced + " diganti, "
                            + skipped + " dilewati."
                    : "Import berhenti: " + failure;
            runOnUiThread(() -> toast(message));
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
        // Kelompok dibuka di tab baru, kecuali tab aktif masih kosong.
        if (!currentTab().isBlank()) addTab();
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
        showDialog(new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(yes, (d, w) -> action.run())
                );
    }

    /** Pop-up tidak menutup saat area di luarnya disentuh; hanya tombolnya yang menutup. */
    private void showDialog(AlertDialog.Builder builder) {
        AlertDialog dialog = builder.create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}

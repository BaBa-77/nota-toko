package com.notatoko;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View.OnFocusChangeListener;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Consumer;

/** Warna, font, dan pembuat komponen tampilan. */
final class Ui {
    static final int BG = 0xFF121318;
    static final int CARD = 0xFF1C1E24;
    static final int CELL = 0xFF282B33;
    static final int BUTIR_CELL = 0xFF1E242E;
    static final int BORDER = 0xFF4C5263;
    static final int HEADER = 0xFFDCE2EC;
    static final int HEADER_BORDER = 0xFF666D7A;
    static final int HEADER_TEXT = 0xFF0D59D9;
    static final int GOLD = 0xFFFFD933;
    static final int CYAN = 0xFF4DE6FF;
    static final int CYAN_LABEL = 0xFF9ECAE8;
    static final int SKY = 0xFF268CE6;
    static final int EMERALD = 0xFF2EAD4B;
    static final int CORAL = 0xFFCC4D4D;
    static final int CORAL_RESET = 0xFF994D4D;
    static final int INDIGO = 0xFF6E57CC;
    static final int TEXT = 0xFFF3F5F8;
    static final int MUTED = 0xFF9AA3B2;

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    final Context ctx;
    final Typeface sans;
    final Typeface mono;

    Ui(Context ctx) {
        this.ctx = ctx;
        // Font dari res/font butuh Android 8; versi lama memakai font sistem.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            sans = ctx.getResources().getFont(R.font.plus_jakarta_sans);
            mono = ctx.getResources().getFont(R.font.jetbrains_mono);
        } else {
            sans = Typeface.SANS_SERIF;
            mono = Typeface.MONOSPACE;
        }
    }

    int dp(float v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    static String rupiah(long value) {
        return "Rp " + NumberFormat.getIntegerInstance(new Locale("in", "ID")).format(value);
    }

    /** "1000000" -> "1.000.000". Input selain digit diabaikan. */
    static String groupThousands(String digits) {
        String clean = digits.replaceAll("[^0-9]", "");
        if (clean.isEmpty()) return "";
        try {
            long value = Long.parseLong(clean);
            return NumberFormat.getIntegerInstance(new Locale("in", "ID")).format(value);
        } catch (NumberFormatException e) {
            return clean;
        }
    }

    /** Jumlah digit (dan koma, jika ada) dalam {@code s} sebelum posisi {@code index}. Titik ribuan diabaikan. */
    private static int unitsBeforeIndex(String s, int index) {
        index = Math.max(0, Math.min(index, s.length()));
        int count = 0;
        for (int i = 0; i < index; i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c) || c == ',') count++;
        }
        return count;
    }

    /** Kebalikan {@link #unitsBeforeIndex}: posisi setelah {@code units} digit/koma pertama. */
    private static int indexAfterUnits(String s, int units) {
        if (units <= 0) return 0;
        int count = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c) || c == ',') {
                count++;
                if (count == units) return i + 1;
            }
        }
        return s.length();
    }

    /** Memasang titik ribuan langsung saat mengetik (contoh: "1000000" -> "1.000.000"). */
    static void digitsWithThousands(final EditText e, final int maxDigits) {
        e.addTextChangedListener(new TextWatcher() {
            private boolean editing;

            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }

            @Override public void afterTextChanged(Editable s) {
                if (editing) return;
                String digits = s.toString().replaceAll("[^0-9]", "");
                if (digits.length() > maxDigits) digits = digits.substring(0, maxDigits);
                String formatted = groupThousands(digits);
                if (!formatted.contentEquals(s)) {
                    editing = true;
                    int unitsBefore = unitsBeforeIndex(s.toString(), e.getSelectionStart());
                    e.setText(formatted);
                    e.setSelection(indexAfterUnits(formatted, unitsBefore));
                    editing = false;
                }
            }
        });
    }

    /**
     * Seperti {@link #digitsWithThousands}, tapi mengizinkan SATU pemisah desimal (',' atau '.'
     * saat mengetik, selalu ditampilkan sebagai ',') dengan maksimal 2 digit di belakangnya.
     * Bagian bulat diberi titik ribuan langsung saat mengetik dan dibatasi 9 digit. Seluruh isi
     * kolom dipilih saat difokus, supaya nilai lama (misalnya harga tersimpan sebelumnya) langsung
     * tertimpa begitu pengguna mulai mengetik, bukan malah disisipi di tengah teks lama.
     */
    static void priceWithThousands(final EditText e) {
        e.setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) e.selectAll();
            }
        });
        e.addTextChangedListener(new TextWatcher() {
            private boolean editing;
            private boolean hasDecimal;

            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                if (editing) return;
                String removed = s.subSequence(start, start + count).toString();
                if (removed.indexOf(',') >= 0) hasDecimal = false;
            }

            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (editing) return;
                String inserted = s.subSequence(start, start + count).toString();
                if (inserted.indexOf(',') >= 0 || inserted.indexOf('.') >= 0) hasDecimal = true;
            }

            @Override public void afterTextChanged(Editable s) {
                if (editing) return;
                String raw = s.toString();
                int sep = raw.indexOf(',');
                if (sep < 0 && hasDecimal) sep = raw.lastIndexOf('.');
                String intPart = (sep < 0 ? raw : raw.substring(0, sep)).replaceAll("[^0-9]", "");
                if (intPart.length() > 9) intPart = intPart.substring(0, 9);
                String decPart = sep < 0 ? "" : raw.substring(sep + 1).replaceAll("[^0-9]", "");
                if (decPart.length() > 2) decPart = decPart.substring(0, 2);
                hasDecimal = sep >= 0;
                String formatted = groupThousands(intPart) + (hasDecimal ? "," + decPart : "");
                if (!formatted.contentEquals(s)) {
                    editing = true;
                    // Hitung posisi kursor berdasar digit (dan pemisah desimal, di posisi `sep`) di
                    // teks lama, bukan unitsBeforeIndex biasa: saat pemisah baru saja diketik sebagai
                    // '.', karakter itu belum berupa ',' sehingga tidak ikut terhitung jika memakai
                    // hitungan umum, dan kursor akan berhenti SEBELUM pemisah, bukan sesudahnya.
                    int cursor = Math.max(0, Math.min(e.getSelectionStart(), raw.length()));
                    int unitsBefore = 0;
                    for (int i = 0; i < cursor; i++) {
                        char c = raw.charAt(i);
                        if (Character.isDigit(c) || i == sep) unitsBefore++;
                    }
                    e.setText(formatted);
                    e.setSelection(indexAfterUnits(formatted, unitsBefore));
                    editing = false;
                }
            }
        });
    }

    /** Harga pecahan -> teks "1.500,50". Nol atau kosong -> "". */
    static String formatPrice(double value) {
        if (value <= 0) return "";
        long whole = (long) value;
        long cents = Math.round((value - whole) * 100);
        if (cents >= 100) {
            whole += 1;
            cents -= 100;
        }
        String intPart = groupThousands(String.valueOf(whole));
        return cents == 0 ? intPart : intPart + "," + (cents < 10 ? "0" + cents : String.valueOf(cents));
    }

    /** Kebalikan {@link #formatPrice}: "1.500,50" -> 1500.5. Koma memisah desimal, titik diabaikan. */
    static double parsePrice(String text) {
        int idx = text.indexOf(',');
        String intPart = (idx < 0 ? text : text.substring(0, idx)).replaceAll("[^0-9]", "");
        String decPart = idx < 0 ? "" : text.substring(idx + 1).replaceAll("[^0-9]", "");
        double value = intPart.isEmpty() ? 0 : Double.parseDouble(intPart);
        if (!decPart.isEmpty()) value += Double.parseDouble(decPart) / Math.pow(10, decPart.length());
        return value;
    }

    GradientDrawable box(int fill, int stroke, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(Math.max(1, dp(1)), stroke);
        return d;
    }

    TextView text(CharSequence value, float sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(sans, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    TextView mono(CharSequence value, float sp, int color, boolean bold) {
        TextView t = text(value, sp, color, bold);
        t.setTypeface(mono, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    static void oneLine(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
    }

    TextView button(CharSequence label, int fill, int textColor) {
        TextView b = text(label, 14, textColor, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(box(fill, 0, 10));
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    EditText input(String value, String hint, float sp, int color) {
        EditText e = new EditText(ctx);
        e.setText(value);
        e.setHint(hint);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        e.setTextColor(color);
        e.setHintTextColor(MUTED);
        e.setTypeface(sans);
        e.setSingleLine(true);
        e.setBackground(box(CELL, BORDER, 8));
        e.setPadding(dp(10), 0, dp(10), 0);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        return e;
    }

    EditText numberInput(String value, float sp, int color) {
        return digitInput(value, sp, color);
    }

    /** Untuk harga: sama seperti numberInput, filter karakter sedikit lebih longgar. */
    EditText priceInput(String value, float sp, int color) {
        return digitInput(value, sp, color);
    }

    /** Untuk harga satuan per barang: boleh diisi angka pecahan (koma). */
    EditText priceDecimalInput(String value, float sp, int color) {
        EditText e = digitInput(value, sp, color);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        return e;
    }

    /**
     * Filter karakter dibuat longgar (bukan batas digit yang sebenarnya): batas digit asli
     * ditegakkan oleh digitsWithThousands()/priceWithThousands(), ini hanya jaga-jaga dari teks tempel yang
     * sangat panjang.
     */
    private EditText digitInput(String value, float sp, int color) {
        EditText e = input(value, "0", sp, color);
        e.setTypeface(mono, Typeface.BOLD);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(18)});
        return e;
    }

    static void onChange(EditText e, Consumer<String> listener) {
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                listener.accept(s.toString());
            }
        });
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBaselineAligned(false);
        return l;
    }

    /** Lebar penuh, dengan jarak atas dalam dp. */
    LinearLayout.LayoutParams full(int height, int topMarginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, height);
        p.topMargin = dp(topMarginDp);
        return p;
    }

    /** Berbagi lebar baris sesuai bobot. */
    LinearLayout.LayoutParams weight(float w, int height, int startMarginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, height, w);
        p.setMarginStart(dp(startMarginDp));
        return p;
    }

    View divider() {
        View v = new View(ctx);
        v.setBackgroundColor(BORDER);
        return v;
    }
}

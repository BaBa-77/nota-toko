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

    /** Memformat EditText dengan titik ribuan sambil diketik, kursor ikut di akhir. */
    static void digitsWithThousands(final EditText e) {
        e.addTextChangedListener(new TextWatcher() {
            private boolean editing;

            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }

            @Override public void afterTextChanged(Editable s) {
                if (editing) return;
                String formatted = groupThousands(s.toString());
                if (!formatted.contentEquals(s)) {
                    editing = true;
                    e.setText(formatted);
                    e.setSelection(formatted.length());
                    editing = false;
                }
            }
        });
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
        return digitInput(value, sp, color, 9);
    }

    /** Untuk harga: filter karakter lebih longgar karena ada titik ribuan. */
    EditText priceInput(String value, float sp, int color) {
        return digitInput(value, sp, color, 14);
    }

    private EditText digitInput(String value, float sp, int color, int maxChars) {
        EditText e = input(value, "0", sp, color);
        e.setTypeface(mono, Typeface.BOLD);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxChars)});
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

package com.elipsi.meowl;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Меню, которое вылезает, если зажать Meowl: вопрос по ДЗ + игры. */
public class CatPanel {

    private static final String[][] CHIPS = {
            {"📚 ДЗ", "Помоги с домашним заданием, объясни по шагам: "},
            {"🧮 Задача", "Реши задачу и объясни решение: "},
            {"✍️ Сочинение", "Помоги написать сочинение на тему: "},
            {"💡 Объясни", "Объясни простыми словами: "},
            {"🌍 Перевод", "Переведи на английский: "},
            {"✅ Проверь", "Проверь ошибки в тексте: "},
    };

    private final CatService svc;
    private final WindowManager wm;
    private final float d;
    private View root;
    private EditText input;
    private TextView stats;

    public CatPanel(CatService svc, WindowManager wm) {
        this.svc = svc;
        this.wm = wm;
        this.d = svc.getResources().getDisplayMetrics().density;
    }

    public boolean isShown() { return root != null; }

    public void show() {
        if (root != null) { refreshStats(); return; }
        Context c = svc;

        LinearLayout card = new LinearLayout(c) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                    if (e.getAction() == KeyEvent.ACTION_UP) post(CatPanel.this::hide);
                    return true;
                }
                return super.dispatchKeyEvent(e);
            }

            @Override
            public boolean dispatchTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                    // пока печатаем, касания клавиатуры не должны закрывать меню
                    if (input == null || !input.hasFocus()) post(CatPanel.this::hide);
                    return true;
                }
                return super.dispatchTouchEvent(e);
            }
        };
        card.setOrientation(LinearLayout.VERTICAL);
        card.setFocusable(true);
        card.setFocusableInTouchMode(true);
        card.setBackground(round(0xFFFFF6EA, 24, 0xFFA8782C));
        int pad = (int) (16 * d);
        card.setPadding(pad, (int) (12 * d), pad, pad);

        // шапка
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("🦉 Assistant Meowl", 20, 0xFF2A1E14, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = text("✕", 22, 0xFF7A6250, true);
        close.setPadding((int) (12 * d), 0, (int) (4 * d), 0);
        close.setOnClickListener(v -> hide());
        head.addView(close);
        card.addView(head);

        ScrollView scroll = new ScrollView(c);
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        card.addView(scroll);

        stats = text("", 13, 0xFF7A6250, false);
        stats.setPadding(0, (int) (2 * d), 0, (int) (10 * d));
        body.addView(stats);
        refreshStats();

        body.addView(text("Спроси что угодно — ДЗ, задачи, перевод:", 14, 0xFF2A1E14, true));

        input = new EditText(c);
        input.setHint("Например: реши 3x + 5 = 20");
        input.setTextSize(16);
        input.setTextColor(0xFF2A1E14);
        input.setHintTextColor(0xFFB0A090);
        input.setMinLines(2);
        input.setMaxLines(5);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setBackground(round(0xFFFFFFFF, 14, 0xFFE2CDB0));
        input.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ip.topMargin = (int) (8 * d);
        body.addView(input, ip);

        // быстрые подсказки
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(c);
        for (String[] ch : CHIPS) {
            TextView t = text(ch[0], 14, 0xFF2A1E14, false);
            t.setBackground(round(0xFFF3E2C7, 16, 0));
            t.setPadding((int) (12 * d), (int) (7 * d), (int) (12 * d), (int) (7 * d));
            t.setOnClickListener(v -> {
                input.setText(ch[1]);
                input.setSelection(input.getText().length());
                focusInput();
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.rightMargin = (int) (6 * d);
            chips.addView(t, cp);
        }
        hs.addView(chips);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = (int) (8 * d);
        body.addView(hs, hp);

        body.addView(button("Спросить у Claude ➜", 0xFFD9673F, 0xFFFFFFFF, 52, v -> {
            String q = input.getText().toString();
            hide();
            svc.ask(q);
        }));
        body.addView(button("📷 Сфоткать ДЗ — открыть Claude", 0xFFF3E2C7, 0xFF2A1E14, 44, v -> {
            hide();
            svc.ask("");
        }));

        TextView play = text("Поиграть:", 14, 0xFF2A1E14, true);
        play.setPadding(0, (int) (14 * d), 0, 0);
        body.addView(play);

        body.addView(row(
                small("🐟 Покормить", "feed"),
                small("🤚 Погладить", "pet"),
                small("💃 Танец", "dance")));
        body.addView(row(
                small("🪽 Полетать", "fly"),
                small("😴 Спать", "sleep"),
                small("🙈 Убрать", "stop")));

        TextView tip = text("Нажми на Meowl — ударишь. Потяни и отпусти — улетит и отскочит от краёв.",
                12, 0xFF9A8470, false);
        tip.setPadding(0, (int) (10 * d), 0, 0);
        body.addView(tip);

        int sw = svc.getResources().getDisplayMetrics().widthPixels;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                (int) Math.min(sw - 24 * d, 440 * d),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_DIM_BEHIND
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = (int) (60 * d);
        lp.dimAmount = 0.35f;
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN;
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        root = card;
        try {
            wm.addView(card, lp);
            card.requestFocus();
        } catch (Exception e) {
            root = null;
        }
    }

    public void hide() {
        if (root == null) return;
        try {
            InputMethodManager imm = (InputMethodManager) svc.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && input != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (Exception ignored) { }
        try { wm.removeView(root); } catch (Exception ignored) { }
        root = null;
        input = null;
        stats = null;
    }

    public void refreshStats() {
        if (stats == null) return;
        stats.setText("🐟 Сытость " + Math.round(svc.hunger) + "%   😊 Настроение "
                + Math.round(svc.mood) + "%   👊 Ударов: " + svc.hits);
    }

    private void focusInput() {
        if (input == null) return;
        input.requestFocus();
        input.postDelayed(() -> {
            if (input == null) return;
            InputMethodManager imm = (InputMethodManager) svc.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        }, 150);
    }

    // ---------- мелкие помощники для разметки ----------

    private GradientDrawable round(int color, float radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * d);
        if (strokeColor != 0) g.setStroke((int) (2 * d), strokeColor);
        return g;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(svc);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView button(String s, int bg, int fg, int heightDp, View.OnClickListener l) {
        TextView b = text(s, 16, fg, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(bg, 16, 0));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (heightDp * d));
        p.topMargin = (int) (10 * d);
        b.setLayoutParams(p);
        return b;
    }

    private TextView small(String s, String action) {
        TextView b = text(s, 14, 0xFF2A1E14, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(0xFFF3E2C7, 14, 0));
        b.setOnClickListener(v -> {
            hide();
            svc.doAction(action);
        });
        return b;
    }

    private LinearLayout row(View... views) {
        LinearLayout r = new LinearLayout(svc);
        for (int i = 0; i < views.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, (int) (46 * d), 1f);
            if (i > 0) p.leftMargin = (int) (6 * d);
            r.addView(views[i], p);
        }
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = (int) (8 * d);
        r.setLayoutParams(rp);
        return r;
    }
}

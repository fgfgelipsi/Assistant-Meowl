package com.elipsi.meowl;

import android.content.ClipData;
import android.content.ClipboardManager;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Меню, которое вылезает, если зажать Meowl: чат с ответами, скины и игры. */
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
    private TextView stats, title;
    private LinearLayout chatBox;
    private ScrollView scroll;
    private TextView sendBtn;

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
        title = text("🦉 " + svc.getName(), 20, 0xFF2A1E14, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView newChat = text("🧹", 20, 0xFF7A6250, false);
        newChat.setPadding((int) (8 * d), 0, (int) (8 * d), 0);
        newChat.setOnClickListener(v -> svc.clearChat());
        head.addView(newChat);
        TextView close = text("✕", 22, 0xFF7A6250, true);
        close.setPadding((int) (10 * d), 0, (int) (4 * d), 0);
        close.setOnClickListener(v -> hide());
        head.addView(close);
        card.addView(head);

        scroll = new ScrollView(c);
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        int sh = svc.getResources().getDisplayMetrics().heightPixels;
        card.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        stats = text("", 13, 0xFF7A6250, false);
        stats.setPadding(0, (int) (2 * d), 0, (int) (8 * d));
        body.addView(stats);
        refreshStats();

        // чат
        chatBox = new LinearLayout(c);
        chatBox.setOrientation(LinearLayout.VERTICAL);
        body.addView(chatBox);

        input = new EditText(c);
        input.setHint("Спроси что угодно: ДЗ, задачи, перевод…");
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

        LinearLayout askRow = new LinearLayout(c);
        sendBtn = button("Спросить ➜", 0xFFD9673F, 0xFFFFFFFF, v -> {
            String q = input.getText().toString();
            if (q.trim().isEmpty() || svc.busy) return;
            input.setText("");
            hideKeyboard();
            svc.askAi(q, null);
        });
        TextView photoBtn = button("📷 Фото ДЗ", 0xFFF3E2C7, 0xFF2A1E14, v -> {
            String q = input.getText().toString();
            if (svc.busy) return;
            input.setText("");
            hide();
            svc.pickPhoto(q);
        });
        LinearLayout.LayoutParams a1 = new LinearLayout.LayoutParams(0, (int) (50 * d), 1.4f);
        LinearLayout.LayoutParams a2 = new LinearLayout.LayoutParams(0, (int) (50 * d), 1f);
        a2.leftMargin = (int) (8 * d);
        askRow.addView(sendBtn, a1);
        askRow.addView(photoBtn, a2);
        LinearLayout.LayoutParams arp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arp.topMargin = (int) (10 * d);
        body.addView(askRow, arp);

        // игры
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

        // скины
        TextView skins = text("Скины:", 14, 0xFF2A1E14, true);
        skins.setPadding(0, (int) (14 * d), 0, (int) (6 * d));
        body.addView(skins);
        HorizontalScrollView ss = new HorizontalScrollView(c);
        ss.setHorizontalScrollBarEnabled(false);
        LinearLayout skinRow = new LinearLayout(c);
        String cur = svc.getSharedPreferences("meowl", Context.MODE_PRIVATE).getString("skin", "pixel");
        for (int i = 0; i < Skin.IDS.length; i++) {
            final String id = Skin.IDS[i];
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding((int) (6 * d), (int) (6 * d), (int) (6 * d), (int) (6 * d));
            cell.setBackground(round(id.equals(cur) ? 0xFFFFE1B8 : 0xFFF3E2C7, 14,
                    id.equals(cur) ? 0xFFD9673F : 0));
            ImageView iv = new ImageView(c);
            iv.setImageResource(Skin.thumbRes(id));
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            cell.addView(iv, new LinearLayout.LayoutParams((int) (64 * d), (int) (72 * d)));
            TextView nm = text(Skin.NAMES[i], 11, 0xFF2A1E14, false);
            nm.setGravity(Gravity.CENTER);
            cell.addView(nm);
            cell.setOnClickListener(v -> {
                hide();
                svc.setSkin(id);
            });
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.rightMargin = (int) (6 * d);
            skinRow.addView(cell, sp);
        }
        ss.addView(skinRow);
        body.addView(ss);

        TextView tip = text("Нажми на " + svc.getName() + " — ударишь. Потяни и отпусти — улетит. "
                + "Долгое нажатие на ответ — скопировать.", 12, 0xFF9A8470, false);
        tip.setPadding(0, (int) (10 * d), 0, 0);
        body.addView(tip);

        int sw = svc.getResources().getDisplayMetrics().widthPixels;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                (int) Math.min(sw - 24 * d, 460 * d),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_DIM_BEHIND
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = (int) (50 * d);
        lp.dimAmount = 0.35f;
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN;
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        root = card;
        refreshChat();
        try {
            wm.addView(card, lp);
            card.requestFocus();
        } catch (Exception e) {
            root = null;
        }
    }

    public void hide() {
        if (root == null) return;
        hideKeyboard();
        try { wm.removeView(root); } catch (Exception ignored) { }
        root = null;
        input = null;
        stats = null;
        chatBox = null;
        scroll = null;
        title = null;
        sendBtn = null;
    }

    public void refreshStats() {
        if (stats == null) return;
        stats.setText("🐟 Сытость " + Math.round(svc.hunger) + "%   😊 Настроение "
                + Math.round(svc.mood) + "%   👊 Ударов: " + svc.hits);
    }

    /** Перерисовать сообщения чата. */
    public void refreshChat() {
        if (chatBox == null) return;
        chatBox.removeAllViews();
        if (svc.chat.isEmpty() && !svc.busy) {
            String hello = svc.hasKey()
                    ? "Привет! Я " + svc.getName() + ". Напиши вопрос или сфоткай задание — отвечу прямо тут 🦉"
                    : "Чтобы я отвечала прямо тут, вставь API-ключ Claude в приложении Assistant Meowl "
                      + "(раздел «Ответы прямо в " + svc.getName() + "»).";
            chatBox.addView(bubble(hello, false, true));
        }
        for (String[] m : svc.chat) {
            chatBox.addView(bubble(m[1], "user".equals(m[0]), "sys".equals(m[0])));
        }
        if (svc.busy) chatBox.addView(bubble(svc.getName() + " думает… 🤔", false, true));
        if (sendBtn != null) sendBtn.setAlpha(svc.busy ? 0.5f : 1f);
        if (scroll != null && !svc.chat.isEmpty()) {
            scroll.post(() -> {
                if (scroll != null && chatBox != null) {
                    View last = chatBox.getChildAt(chatBox.getChildCount() - 1);
                    if (last != null) scroll.smoothScrollTo(0, Math.max(0, last.getTop()));
                }
            });
        }
    }

    private View bubble(String txt, boolean mine, boolean sys) {
        TextView t = text(txt, 15, sys ? 0xFF7A6250 : 0xFF2A1E14, false);
        t.setBackground(round(mine ? 0xFFFFD9B0 : (sys ? 0xFFF7EBDA : 0xFFFFFFFF), 14,
                mine || sys ? 0 : 0xFFE2CDB0));
        t.setPadding((int) (12 * d), (int) (9 * d), (int) (12 * d), (int) (9 * d));
        t.setLineSpacing(2 * d, 1f);
        t.setOnLongClickListener(v -> {
            try {
                ClipboardManager cm = (ClipboardManager) svc.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Meowl", txt));
                Toast.makeText(svc, "Скопировано", Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) { }
            return true;
        });
        LinearLayout wrap = new LinearLayout(svc);
        wrap.setGravity(mine ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (mine) p.leftMargin = (int) (40 * d); else p.rightMargin = (int) (20 * d);
        wrap.addView(t, p);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.topMargin = (int) (6 * d);
        wrap.setLayoutParams(wp);
        return wrap;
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

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) svc.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && input != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
            if (input != null) input.clearFocus();
        } catch (Exception ignored) { }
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

    private TextView button(String s, int bg, int fg, View.OnClickListener l) {
        TextView b = text(s, 16, fg, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(bg, 16, 0));
        b.setOnClickListener(l);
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

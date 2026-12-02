package com.elipsi.meowl;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class MainActivity extends Activity {

    private boolean wantStart = false;
    private TextView status, sizeLabel, title;
    private SharedPreferences prefs;
    private CatView preview;
    private float d;
    private final Runnable anim = new Runnable() {
        @Override public void run() {
            if (preview != null) preview.demoStep(0.033f);
            if (preview != null) preview.postDelayed(this, 33);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("meowl", MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFFFFF3E3);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = (int) (24 * d);
        root.setPadding(pad, (int) (40 * d), pad, pad);
        scroll.addView(root);

        preview = new CatView(this, prefs.getString("skin", "pixel"));
        float ph = 170 * d;
        float pw = ph * 1.15f * CatView.W_PAD;
        root.addView(preview, new LinearLayout.LayoutParams((int) pw, (int) (ph * CatView.H_PAD)));

        title = new TextView(this);
        title.setText(prefs.getString("name", "Meowl"));
        title.setTextSize(30);
        title.setTextColor(0xFF2A1E14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView info = new TextView(this);
        info.setText("Бегает и летает поверх всех приложений и главного экрана. "
                + "Зажми — вылезет меню: спроси что угодно по ДЗ (ответ появится прямо там), меняй скины и играй.");
        info.setTextSize(15);
        info.setTextColor(0xFF7A6250);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, (int) (8 * d), 0, (int) (18 * d));
        root.addView(info);

        root.addView(button("Выпустить на экран", 0xFFD9673F, Color.WHITE, v -> start()));
        root.addView(button("Убрать с экрана", 0xFFF3E2C7, 0xFF2A1E14, v -> {
            stopService(new Intent(this, CatService.class));
            status.postDelayed(this::refresh, 200);
        }));

        status = new TextView(this);
        status.setTextSize(14);
        status.setTextColor(0xFF7A6250);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, (int) (12 * d), 0, (int) (18 * d));
        root.addView(status);

        // размер
        sizeLabel = new TextView(this);
        sizeLabel.setTextSize(15);
        sizeLabel.setTextColor(0xFF2A1E14);
        sizeLabel.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(sizeLabel, fullWidth());
        SeekBar size = new SeekBar(this);
        size.setMax(160);
        int cur = prefs.getInt("size", 130);
        size.setProgress(cur - 80);
        setSizeLabel(cur);
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) { setSizeLabel(p + 80); }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) {
                prefs.edit().putInt("size", s.getProgress() + 80).apply();
                reloadService();
            }
        });
        root.addView(size, fullWidth());

        CheckBox talk = new CheckBox(this);
        talk.setText("Иногда говорит фразы сама");
        talk.setTextSize(15);
        talk.setTextColor(0xFF2A1E14);
        talk.setChecked(prefs.getBoolean("talk", true));
        talk.setOnCheckedChangeListener((v, on) -> {
            prefs.edit().putBoolean("talk", on).apply();
            reloadService();
        });
        root.addView(talk, fullWidth());

        // ---- имя ----
        root.addView(header("Имя"), fullWidth());
        EditText nameEdit = new EditText(this);
        nameEdit.setText(prefs.getString("name", "Meowl"));
        nameEdit.setSingleLine(true);
        nameEdit.setTextSize(17);
        nameEdit.setTextColor(0xFF2A1E14);
        nameEdit.setHint("Meowl");
        nameEdit.setBackground(field());
        nameEdit.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));
        nameEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                String n = e.toString().trim();
                prefs.edit().putString("name", n.isEmpty() ? "Meowl" : n).apply();
                title.setText(n.isEmpty() ? "Meowl" : n);
                nameDirty = true;
            }
        });
        root.addView(nameEdit, fullWidth());

        // ---- скины ----
        root.addView(header("Скин"), fullWidth());
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        skinRow = new LinearLayout(this);
        for (int i = 0; i < Skin.IDS.length; i++) {
            final String id = Skin.IDS[i];
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding((int) (8 * d), (int) (8 * d), (int) (8 * d), (int) (8 * d));
            cell.setTag(id);
            ImageView iv = new ImageView(this);
            iv.setImageResource(Skin.thumbRes(id));
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            cell.addView(iv, new LinearLayout.LayoutParams((int) (74 * d), (int) (84 * d)));
            TextView nm = new TextView(this);
            nm.setText(Skin.NAMES[i]);
            nm.setTextSize(12);
            nm.setTextColor(0xFF2A1E14);
            nm.setGravity(Gravity.CENTER);
            cell.addView(nm);
            cell.setOnClickListener(v -> {
                prefs.edit().putString("skin", id).apply();
                preview.setSkin(id);
                markSkins();
                reloadService();
            });
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.rightMargin = (int) (8 * d);
            skinRow.addView(cell, sp);
        }
        hs.addView(skinRow);
        root.addView(hs, fullWidth());
        markSkins();

        // ---- нейросеть ----
        root.addView(header("Нейросеть"), fullWidth());
        TextView aiInfo = new TextView(this);
        aiInfo.setText("Выбери, кто будет отвечать на вопросы, и вставь его API-ключ. Ключ берут на сайте "
                + "нейросети (кнопка ниже). Ответы оплачиваются с баланса ключа, отдельно от подписок. "
                + "У Gemini есть бесплатный лимит. Фото задания понимают все, кроме DeepSeek.");
        aiInfo.setTextSize(14);
        aiInfo.setTextColor(0xFF7A6250);
        aiInfo.setPadding(0, 0, 0, (int) (8 * d));
        root.addView(aiInfo, fullWidth());

        RadioGroup provs = new RadioGroup(this);
        String curProv = prefs.getString("provider", "claude");
        for (Ai.Provider pv : Ai.PROVIDERS) {
            RadioButton rb = new RadioButton(this);
            rb.setText(pv.name);
            rb.setTextSize(16);
            rb.setTextColor(0xFF2A1E14);
            rb.setId(View.generateViewId());
            provs.addView(rb);
            if (pv.id.equals(curProv)) rb.setChecked(true);
            rb.setOnCheckedChangeListener((v, on) -> {
                if (on) {
                    prefs.edit().putString("provider", pv.id).apply();
                    showProvider();
                }
            });
        }
        root.addView(provs, fullWidth());

        CheckBox fast = new CheckBox(this);
        fast.setText("⚡ Быстрые ответы (без долгих размышлений). Выключи для сложных задач.");
        fast.setTextSize(15);
        fast.setTextColor(0xFF2A1E14);
        fast.setChecked(prefs.getBoolean("fast", true));
        fast.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean("fast", on).apply());
        LinearLayout.LayoutParams fp = fullWidth();
        fp.topMargin = (int) (6 * d);
        root.addView(fast, fp);

        keyLabel = new TextView(this);
        keyLabel.setTextSize(14);
        keyLabel.setTextColor(0xFF2A1E14);
        keyLabel.setPadding(0, (int) (8 * d), 0, (int) (4 * d));
        root.addView(keyLabel, fullWidth());
        keyEdit = new EditText(this);
        keyEdit.setSingleLine(true);
        keyEdit.setTextSize(15);
        keyEdit.setTextColor(0xFF2A1E14);
        keyEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyEdit.setBackground(field());
        keyEdit.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));
        keyEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                if (loadingProvider) return;
                Ai.Provider pv = Ai.current(prefs);
                prefs.edit().putString("key_" + pv.id, e.toString().trim()).apply();
            }
        });
        root.addView(keyEdit, fullWidth());

        TextView modelLabel = new TextView(this);
        modelLabel.setText("Модель (можно не трогать):");
        modelLabel.setTextSize(14);
        modelLabel.setTextColor(0xFF2A1E14);
        modelLabel.setPadding(0, (int) (10 * d), 0, (int) (4 * d));
        root.addView(modelLabel, fullWidth());
        modelEdit = new EditText(this);
        modelEdit.setSingleLine(true);
        modelEdit.setTextSize(15);
        modelEdit.setTextColor(0xFF2A1E14);
        modelEdit.setBackground(field());
        modelEdit.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));
        modelEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                if (loadingProvider) return;
                Ai.Provider pv = Ai.current(prefs);
                prefs.edit().putString("model_" + pv.id, e.toString().trim()).apply();
            }
        });
        root.addView(modelEdit, fullWidth());

        keyBtn = button("Где взять ключ?", 0xFFF3E2C7, 0xFF2A1E14, v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Ai.current(prefs).keyUrl)));
            } catch (Exception ignored) { }
        });
        root.addView(keyBtn);
        showProvider();

        TextView how = new TextView(this);
        how.setText("Как играть:\n"
                + "👆 Нажми — ударишь. Много ударов подряд — закружится голова, а если долго бить — обидится и убежит.\n"
                + "✋ Потяни и брось — полетит и отскочит от краёв экрана.\n"
                + "🫳 Зажми — меню: вопрос по ДЗ, фото задания, скины, покормить, погладить, танец, полёт, сон.\n"
                + "🐟 Не забывай кормить — проголодается и будет просить.\n"
                + "😴 Если долго не трогать — уснёт. Нажми, чтобы разбудить.\n\n"
                + "Ответы приходят прямо в меню. Долгое нажатие на ответ — скопировать. 🧹 — начать новый чат.");
        how.setTextSize(14);
        how.setTextColor(0xFF5A4A3C);
        how.setLineSpacing(4 * d, 1f);
        how.setPadding((int) (16 * d), (int) (14 * d), (int) (16 * d), (int) (14 * d));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFF8E8D0);
        g.setCornerRadius(18 * d);
        how.setBackground(g);
        LinearLayout.LayoutParams hp = fullWidth();
        hp.topMargin = (int) (16 * d);
        root.addView(how, hp);

        setContentView(scroll);
    }

    private boolean nameDirty = false;
    private boolean loadingProvider = false;
    private TextView keyLabel;
    private EditText keyEdit, modelEdit;
    private Button keyBtn;

    private void showProvider() {
        Ai.Provider pv = Ai.current(prefs);
        loadingProvider = true;
        keyLabel.setText("API-ключ " + pv.name + ":");
        keyEdit.setText(Ai.key(prefs, pv));
        keyEdit.setHint(pv.keyHint);
        String m = prefs.getString("model_" + pv.id, "");
        if (m.isEmpty() && pv.id.equals("claude")) m = prefs.getString("model", "");
        modelEdit.setText(m);
        modelEdit.setHint(pv.model);
        keyBtn.setText("Где взять ключ " + pv.name + "?");
        loadingProvider = false;
    }
    private LinearLayout skinRow;

    private TextView header(String t) {
        TextView h = new TextView(this);
        h.setText(t);
        h.setTextSize(17);
        h.setTextColor(0xFF2A1E14);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setPadding(0, (int) (20 * d), 0, (int) (8 * d));
        return h;
    }

    private GradientDrawable field() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFFFFFFF);
        g.setCornerRadius(14 * d);
        g.setStroke((int) (2 * d), 0xFFE2CDB0);
        return g;
    }

    private void markSkins() {
        String cur = prefs.getString("skin", "pixel");
        for (int i = 0; i < skinRow.getChildCount(); i++) {
            View v = skinRow.getChildAt(i);
            GradientDrawable g = new GradientDrawable();
            boolean on = cur.equals(v.getTag());
            g.setColor(on ? 0xFFFFE1B8 : 0xFFF8E8D0);
            g.setCornerRadius(16 * d);
            if (on) g.setStroke((int) (3 * d), 0xFFD9673F);
            v.setBackground(g);
        }
    }

    private void setSizeLabel(int dp) {
        sizeLabel.setText("Размер Meowl: " + dp);
    }

    private LinearLayout.LayoutParams fullWidth() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private void reloadService() {
        if (CatService.running) {
            startService(new Intent(this, CatService.class).setAction(CatService.ACTION_RELOAD));
        }
    }

    private Button button(String text, int bg, int fg, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(17);
        btn.setTextColor(fg);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(18 * d);
        btn.setBackground(g);
        btn.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (56 * d));
        p.topMargin = (int) (10 * d);
        btn.setLayoutParams(p);
        return btn;
    }

    private void start() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        }
        if (!Settings.canDrawOverlays(this)) {
            wantStart = true;
            status.setText("Разреши «Поверх других приложений» для Assistant Meowl и вернись назад.");
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        startForegroundService(new Intent(this, CatService.class));
        status.postDelayed(this::refresh, 300);
        moveTaskToBack(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        preview.removeCallbacks(anim);
        preview.post(anim);
        if (wantStart && Settings.canDrawOverlays(this)) {
            wantStart = false;
            start();
            return;
        }
        refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (nameDirty) { nameDirty = false; reloadService(); }
        preview.removeCallbacks(anim);
    }

    private void refresh() {
        if (status == null) return;
        status.setText(CatService.running ? "Meowl сейчас на экране 🦉" : "Meowl пока не на экране");
    }
}

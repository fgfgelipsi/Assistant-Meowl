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
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class MainActivity extends Activity {

    private boolean wantStart = false;
    private TextView status, sizeLabel;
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

        preview = new CatView(this);
        float ph = 170 * d;
        float pw = ph * CatView.SPRITE_W / CatView.SPRITE_H * CatView.W_PAD;
        root.addView(preview, new LinearLayout.LayoutParams((int) pw, (int) (ph * CatView.H_PAD)));

        TextView title = new TextView(this);
        title.setText("Assistant Meowl");
        title.setTextSize(30);
        title.setTextColor(0xFF2A1E14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView info = new TextView(this);
        info.setText("Meowl бегает и летает поверх всех приложений и главного экрана. "
                + "Зажми её — вылезет меню, где можно спросить что угодно по ДЗ (ответит Claude) и поиграть.");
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

        TextView how = new TextView(this);
        how.setText("Как играть:\n"
                + "👆 Нажми — ударишь. Много ударов подряд — закружится голова, а если долго бить — обидится и убежит.\n"
                + "✋ Потяни и брось — полетит и отскочит от краёв экрана.\n"
                + "🫳 Зажми — меню: вопрос по ДЗ, покормить, погладить, танец, полёт, сон.\n"
                + "🐟 Не забывай кормить — проголодается и будет просить.\n"
                + "😴 Если долго не трогать — уснёт. Нажми, чтобы разбудить.\n\n"
                + "Вопрос откроется в Claude (приложение или сайт claude.ai) — отвечает через твой аккаунт. "
                + "Текст вопроса ещё и копируется, чтобы его можно было вставить.");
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
        preview.removeCallbacks(anim);
    }

    private void refresh() {
        if (status == null) return;
        status.setText(CatService.running ? "Meowl сейчас на экране 🦉" : "Meowl пока не на экране");
    }
}

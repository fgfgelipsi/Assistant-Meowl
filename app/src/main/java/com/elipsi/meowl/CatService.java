package com.elipsi.meowl;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CatService extends Service {

    public static final String ACTION_STOP = "com.elipsi.meowl.STOP";
    public static final String ACTION_RELOAD = "com.elipsi.meowl.RELOAD";
    public static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final String CHANNEL = "meowl";

    public static boolean running = false;
    public static CatService instance;

    // режимы
    static final int IDLE = 0, WALK = 1, FLY = 2, DRAG = 3, THROWN = 4, HIT = 5, DIZZY = 6,
            SLEEP = 7, DANCE = 8, EAT = 9, PET = 10, HAPPY = 11, RUNAWAY = 12, THINK = 13;

    private static final String[] HIT_PHRASES = {"Ай!", "Мяу!", "Ух!", "За что?!", "Ой-ой!", "Ху-ху!",
            "Больно же!", "Эй!", "Ну всё…", "Мрр-р-р 😾", "Перья летят!"};
    private static final String[] IDLE_PHRASES = {"Ху-ху! 🦉", "Мяу!", "Есть ДЗ? Зажми меня 📚",
            "Я {n}, а ты кто?", "Скучно… кинь меня!", "Мур-мур", "Ночью я не сплю 🦉",
            "Зажми меня — спросишь что угодно", "Хочу полетать!"};

    private WindowManager wm;
    private CatView cat;
    private FxView fx;
    private CatPanel panel;
    private WindowManager.LayoutParams lp, fxLp;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private SharedPreferences prefs;
    private Vibrator vib;

    private float d;
    private int sw, sh;
    private float catH, catW;
    private int vw, vh;

    // положение лапок на экране + высота полёта
    private float x, y, lift, liftTarget;
    private float tx, ty, speed, vx, vy, maxSpeed;
    private int bounces;
    private int mode = IDLE;
    private float modeT, modeDur = 2f;
    private float time, last;
    private long lastMs;
    private float blinkT = 3f, blinkDur = 0f;
    private float angryT = 0f, squashT = 0f, fxTimer = 0f, talkT = 25f, saveT = 10f, screenT = 0f;
    private float lastInteract = 0f, walkPhase = 0f;
    private boolean fxWasActive = false;

    // статы
    public float hunger = 80f, mood = 80f;
    public int hits = 0;
    private int combo = 0, rage = 0;
    private float lastHitAt = -10f, rageStart = -100f;
    private boolean talk = true;
    private String name = "Meowl";
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    // касания
    private float downX, downY, grabDX, grabDY;
    private boolean dragging = false, longFired = false;
    private VelocityTracker vt;
    private final Runnable longPress = () -> {
        if (dragging) return;
        longFired = true;
        vibrate(35);
        if (mode == SLEEP) say("А? Я тут!", 1.2f);
        setMode(HAPPY, 0.8f);
        panel.show();
    };

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (intent != null && ACTION_RELOAD.equals(intent.getAction()) && cat != null) {
            name = prefs.getString("name", "Meowl");
            String sk = prefs.getString("skin", "pixel");
            if (!sk.equals(cat.skin.id)) cat.setSkin(sk);
            applySize();
            startAsForeground();
        }
        return START_STICKY;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("meowl", MODE_PRIVATE);
        name = prefs.getString("name", "Meowl");
        startAsForeground();
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return; }
        running = true;
        instance = this;

        loadStats();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        d = getResources().getDisplayMetrics().density;
        readScreen();

        // слой эффектов: на весь экран, пропускает касания насквозь
        fx = new FxView(this);
        fxLp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        fxLp.gravity = Gravity.TOP | Gravity.LEFT;
        fxLp.alpha = 0.8f; // иначе Android 12+ не пропустит касания сквозь слой
        if (Build.VERSION.SDK_INT >= 28) {
            fxLp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        try { wm.addView(fx, fxLp); } catch (Exception ignored) { }

        // сама Meowl
        cat = new CatView(this, prefs.getString("skin", "pixel"));
        lp = new WindowManager.LayoutParams(10, 10,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        computeSize();
        x = sw / 2f;
        y = sh * 0.6f;
        placeWindow();
        cat.setOnTouchListener((v, e) -> onTouch(e));
        wm.addView(cat, lp);

        panel = new CatPanel(this, wm);

        lastMs = SystemClock.uptimeMillis();
        setMode(HAPPY, 1.2f);
        say(hunger < 30 ? "Я проголодалась… 🐟" : "Привет! Я {n} 🦉", 2.5f);
        h.post(tick);
    }

    // ---------------- размеры ----------------

    private void computeSize() {
        int sizeDp = prefs.getInt("size", 130);
        talk = prefs.getBoolean("talk", true);
        catH = sizeDp * d * cat.skin.heightScale;
        catW = catH * cat.aspect();
        vw = (int) (catW * CatView.W_PAD);
        vh = (int) (catH * CatView.H_PAD);
        lp.width = vw;
        lp.height = vh;
    }

    private void applySize() {
        computeSize();
        clampPos();
        placeWindow();
        try { wm.updateViewLayout(cat, lp); } catch (Exception ignored) { }
    }

    private void readScreen() {
        if (Build.VERSION.SDK_INT >= 30) {
            Rect b = wm.getCurrentWindowMetrics().getBounds();
            sw = b.width();
            sh = b.height();
        } else {
            DisplayMetrics dm = new DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(dm);
            sw = dm.widthPixels;
            sh = dm.heightPixels;
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        readScreen();
    }

    private float minX() { return catW * 0.55f; }
    private float maxX() { return sw - catW * 0.55f; }
    private float minY() { return catH + 36 * d; }
    private float maxY() { return sh - 20 * d; }

    private void clampPos() {
        x = Math.max(minX(), Math.min(x, maxX()));
        y = Math.max(minY(), Math.min(y, maxY()));
    }

    private void placeWindow() {
        lp.x = (int) (x - vw / 2f);
        lp.y = (int) (y - vh - lift);
    }

    // ---------------- касания ----------------

    private boolean onTouch(MotionEvent e) {
        if (vt == null) vt = VelocityTracker.obtain();
        MotionEvent raw = MotionEvent.obtain(e);
        raw.setLocation(e.getRawX(), e.getRawY());
        float slop = 10 * d;

        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                vt.clear();
                vt.addMovement(raw);
                downX = e.getRawX();
                downY = e.getRawY();
                grabDX = x - downX;
                grabDY = (y - lift) - downY;
                dragging = false;
                longFired = false;
                lastInteract = time;
                h.postDelayed(longPress, 450);
                break;
            case MotionEvent.ACTION_MOVE:
                vt.addMovement(raw);
                if (longFired) break;
                if (!dragging && Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > slop) {
                    dragging = true;
                    h.removeCallbacks(longPress);
                    lift = 0;
                    setMode(DRAG, 999);
                    if (rnd.nextFloat() < 0.4f) say(rnd.nextBoolean() ? "Куда ты меня тащишь?!" : "Уиии!", 1.2f);
                }
                if (dragging) {
                    x = e.getRawX() + grabDX;
                    y = e.getRawY() + grabDY;
                }
                break;
            case MotionEvent.ACTION_UP:
                vt.addMovement(raw);
                h.removeCallbacks(longPress);
                lastInteract = time;
                if (longFired) break;
                if (dragging) {
                    dragging = false;
                    vt.computeCurrentVelocity(1000);
                    vx = vt.getXVelocity();
                    vy = vt.getYVelocity();
                    float sp = (float) Math.hypot(vx, vy);
                    if (sp > 450 * d) {
                        maxSpeed = sp;
                        bounces = 0;
                        setMode(THROWN, 999);
                        say(rnd.nextBoolean() ? "Аааа! 😱" : "Я лечууу!", 1.2f);
                    } else {
                        setMode(IDLE, 2f);
                        squashT = 0.25f;
                    }
                } else {
                    if (mode == SLEEP) wake();
                    else hit();
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                h.removeCallbacks(longPress);
                if (dragging) { dragging = false; setMode(IDLE, 2f); }
                break;
        }
        raw.recycle();
        return true;
    }

    private void hit() {
        hits++;
        mood = Math.max(0f, mood - 4f);
        if (time - lastHitAt > 1.3f) combo = 0;
        combo++;
        lastHitAt = time;
        if (time - rageStart > 20f) { rage = 0; rageStart = time; }
        rage++;
        vibrate(25);
        squashT = 0.3f;

        float bx = x, by = y - lift - catH * 0.5f;
        for (int i = 0; i < 4; i++) {
            fx.feather(bx + rand(-catW * 0.3f, catW * 0.3f), by + rand(-catH * 0.2f, catH * 0.1f),
                    rand(-160, 160) * d, rand(-220, -60) * d);
        }
        fx.emoji("💥", x + rand(-catW * 0.3f, catW * 0.3f), y - lift - catH * 0.7f, 0, -30 * d, 0, 0.45f, 26);

        if (rage >= 14) {
            rage = 0;
            combo = 0;
            angryT = 12f;
            say("Всё! Я обиделась! 😾", 2.2f);
            runAway();
            return;
        }
        if (combo >= 6) {
            combo = 0;
            setMode(DIZZY, 3.2f);
            say("Ой… звёздочки… 💫", 2f);
            return;
        }
        setMode(HIT, 0.45f);
        if (rnd.nextFloat() < 0.6f) say(pick(HIT_PHRASES), 1.0f);
    }

    private void wake() {
        say(rnd.nextBoolean() ? "А? Что? Я не сплю!" : "Мрр… ты меня разбудил", 1.6f);
        setMode(IDLE, 1.5f);
        squashT = 0.2f;
    }

    private void runAway() {
        tx = x < sw / 2f ? maxX() : minX();
        ty = rand(minY(), maxY());
        speed = catH * 3.2f;
        setMode(RUNAWAY, 999);
    }

    // ---------------- действия из меню ----------------

    // ---------------- вопросы к Claude прямо в Meowl ----------------

    /** То, что видно в чате: {"user"|"bot"|"sys", текст}. */
    public final ArrayList<String[]> chat = new ArrayList<>();
    /** То, что уходит в API (с картинками). */
    private final ArrayList<JSONObject> apiMsgs = new ArrayList<>();
    public boolean busy = false;

    public boolean hasKey() {
        return prefs != null && !prefs.getString("apiKey", "").trim().isEmpty();
    }

    public void clearChat() {
        chat.clear();
        apiMsgs.clear();
        panel.refreshChat();
    }

    /** Открыть выбор фото задания. */
    public void pickPhoto(String q) {
        try {
            Intent i = new Intent(this, PickActivity.class);
            i.putExtra("q", q == null ? "" : q);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Не получилось открыть галерею", Toast.LENGTH_LONG).show();
        }
    }

    public void askAi(String q, String imageB64) {
        q = q == null ? "" : q.trim();
        if (busy || (q.isEmpty() && imageB64 == null)) return;
        String key = prefs.getString("apiKey", "").trim();
        if (key.isEmpty()) {
            chat.add(new String[]{"sys", "Чтобы я отвечала прямо тут, открой приложение Assistant Meowl и вставь "
                    + "API-ключ Claude в разделе «Ответы прямо в " + name + "»."});
            panel.show();
            panel.refreshChat();
            return;
        }
        String shown = imageB64 != null ? "📷 " + (q.isEmpty() ? "Фото задания" : q) : q;
        chat.add(new String[]{"user", shown});
        JSONObject userMsg = new JSONObject();
        try {
            JSONArray content = new JSONArray();
            if (imageB64 != null) {
                JSONObject src = new JSONObject();
                src.put("type", "base64");
                src.put("media_type", "image/jpeg");
                src.put("data", imageB64);
                JSONObject img = new JSONObject();
                img.put("type", "image");
                img.put("source", src);
                content.put(img);
            }
            JSONObject txt = new JSONObject();
            txt.put("type", "text");
            txt.put("text", q.isEmpty() ? "Помоги с этим заданием. Реши и объясни по шагам." : q);
            content.put(txt);
            userMsg.put("role", "user");
            userMsg.put("content", content);
        } catch (Exception ignored) { }
        apiMsgs.add(userMsg);
        while (apiMsgs.size() > 12) { apiMsgs.remove(0); apiMsgs.remove(0); }

        busy = true;
        lastInteract = time;
        setMode(THINK, 999);
        say("Хм, дай подумать… 🤔", 2f);
        panel.refreshChat();

        final String model = prefs.getString("model", "claude-opus-5-5");
        final JSONObject body = new JSONObject();
        try {
            body.put("model", model);
            body.put("max_tokens", 1500);
            body.put("system", "Тебя зовут " + name + ". Ты милый помощник-котосова (кот и сова), который живёт "
                    + "на экране телефона и помогает с учёбой и любыми вопросами. Отвечай на языке вопроса, "
                    + "понятно, дружелюбно и по делу. Задачи решай по шагам и объясняй так, чтобы понял школьник. "
                    + "Пиши обычным текстом без Markdown: без звёздочек, решёток и таблиц. Формулы пиши просто, "
                    + "например x^2 + 3x = 10. Не пиши слишком длинно.");
            JSONArray msgs = new JSONArray();
            for (JSONObject m : apiMsgs) msgs.put(m);
            body.put("messages", msgs);
        } catch (Exception ignored) { }

        io.execute(() -> {
            String answer;
            boolean ok;
            try {
                answer = callApi(key, body);
                ok = true;
            } catch (Exception e) {
                answer = e.getMessage() == null ? "Не получилось получить ответ" : e.getMessage();
                ok = false;
            }
            final String fa = answer;
            final boolean fok = ok;
            h.post(() -> onAnswer(fa, fok));
        });
    }

    private void onAnswer(String answer, boolean ok) {
        busy = false;
        if (ok) {
            try {
                JSONObject m = new JSONObject();
                m.put("role", "assistant");
                m.put("content", answer);
                apiMsgs.add(m);
            } catch (Exception ignored) { }
            chat.add(new String[]{"bot", answer});
            setMode(HAPPY, 1.2f);
            say("Готово! 🦉", 1.5f);
        } else {
            if (!apiMsgs.isEmpty()) apiMsgs.remove(apiMsgs.size() - 1);
            chat.add(new String[]{"sys", "⚠️ " + answer});
            setMode(IDLE, 2f);
            say("Ой, не вышло 😿", 1.5f);
        }
        panel.show();
        panel.refreshChat();
    }

    private String callApi(String key, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(API_URL).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(20000);
            c.setReadTimeout(180000);
            c.setDoOutput(true);
            c.setRequestProperty("content-type", "application/json");
            c.setRequestProperty("x-api-key", key);
            c.setRequestProperty("anthropic-version", "2023-06-01");
            byte[] out = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = c.getOutputStream()) { os.write(out); }
            int code = c.getResponseCode();
            InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String resp = readAll(is);
            if (code >= 400) {
                String msg = "";
                try { msg = new JSONObject(resp).getJSONObject("error").optString("message", ""); } catch (Exception ignored) { }
                throw new Exception(friendlyError(code, msg));
            }
            JSONArray content = new JSONObject(resp).getJSONArray("content");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < content.length(); i++) {
                JSONObject b = content.getJSONObject(i);
                if ("text".equals(b.optString("type"))) sb.append(b.optString("text"));
            }
            return clean(sb.toString());
        } catch (java.net.UnknownHostException e) {
            throw new Exception("Нет интернета");
        } catch (java.net.SocketTimeoutException e) {
            throw new Exception("Claude слишком долго думал, попробуй ещё раз");
        } finally {
            c.disconnect();
        }
    }

    private static String friendlyError(int code, String msg) {
        String m = msg == null ? "" : msg.toLowerCase();
        if (code == 401) return "Неправильный API-ключ. Проверь его в приложении.";
        if (m.contains("credit") || m.contains("balance") || code == 402)
            return "На API-ключе закончились деньги. Пополни баланс в консоли Anthropic.";
        if (code == 429) return "Слишком много вопросов подряд, подожди минутку.";
        if (code == 529 || code >= 500) return "Claude сейчас перегружен, попробуй ещё раз.";
        if (code == 404 || m.contains("model")) return "Эта модель недоступна для ключа. Выбери другую в приложении. (" + msg + ")";
        return "Ошибка " + code + (msg.isEmpty() ? "" : ": " + msg);
    }

    private static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        return bo.toString("UTF-8");
    }

    private static String clean(String t) {
        t = t.replace("**", "").replace("__", "").replace("`", "");
        t = t.replaceAll("(?m)^#{1,6}\\s*", "");
        return t.trim();
    }

    public void setSkin(String id) {
        prefs.edit().putString("skin", id).apply();
        cat.setSkin(id);
        applySize();
        setMode(HAPPY, 1f);
        say("Новый образ! ✨", 1.5f);
    }

    public String getName() { return name; }

    public void doAction(String a) {
        lastInteract = time;
        switch (a) {
            case "feed":
                setMode(EAT, 3f);
                hunger = Math.min(100f, hunger + 35f);
                mood = Math.min(100f, mood + 8f);
                float hy = y - lift - catH * 0.75f;
                fx.emoji("🐟", x + catW * 1.4f, hy, -catW * 1.4f / 0.6f, 0, 0, 0.6f, 30);
                h.postDelayed(() -> say(hunger >= 99f ? "Я наелась! Мур 😋" : "Ням-ням! 😋", 1.6f), 600);
                break;
            case "pet":
                setMode(PET, 2.6f);
                mood = Math.min(100f, mood + 12f);
                angryT = 0f;
                say(rnd.nextBoolean() ? "Мурррр… 💕" : "Ещё! Ещё!", 1.8f);
                break;
            case "dance":
                setMode(DANCE, 5f);
                mood = Math.min(100f, mood + 5f);
                say("Танцуем! 🎶", 1.4f);
                break;
            case "fly":
                newTarget();
                speed = catH * 2f;
                setMode(FLY, 999);
                say("Полетели! 🪽", 1.4f);
                break;
            case "sleep":
                setMode(SLEEP, 100000f);
                say("Спокойной ночи… 💤", 1.8f);
                break;
            case "stop":
                stopSelf();
                break;
        }
        panel.refreshStats();
    }

    // ---------------- поведение ----------------

    private void setMode(int m, float dur) {
        mode = m;
        modeT = 0f;
        modeDur = dur;
        fxTimer = 0f;
    }

    private void newTarget() {
        tx = rand(minX(), maxX());
        ty = rand(minY(), maxY());
    }

    private void pickNext() {
        float r = rnd.nextFloat();
        if (time - lastInteract > 180f && r < 0.35f) {
            setMode(SLEEP, rand(90, 200));
            say("Пойду посплю… 💤", 2f);
            return;
        }
        if (r < 0.55f) {
            newTarget();
            speed = catH * rand(0.7f, 1.1f);
            setMode(WALK, 999);
        } else if (r < 0.72f) {
            newTarget();
            speed = catH * rand(1.6f, 2.2f);
            setMode(FLY, 999);
        } else if (r < 0.80f && mood > 55f) {
            setMode(DANCE, rand(3, 5));
        } else {
            setMode(IDLE, rand(2, 5));
        }
    }

    /** Двигаемся к цели, true = пришли. */
    private boolean moveToTarget(float dt) {
        float dx = tx - x, dy = ty - y;
        float dist = (float) Math.hypot(dx, dy);
        if (dist < 3f) return true;
        float s = Math.min(1f, speed * dt / dist);
        x += dx * s;
        y += dy * s;
        return false;
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.uptimeMillis();
            float dt = Math.min(0.05f, (now - lastMs) / 1000f);
            lastMs = now;
            step(dt);
            h.postDelayed(this, 16);
        }
    };

    private void step(float dt) {
        time += dt;
        modeT += dt;
        fxTimer += dt;

        screenT -= dt;
        if (screenT <= 0) { screenT = 1f; readScreen(); }

        // статы
        hunger = Math.max(0f, hunger - dt * 100f / (6f * 3600f));
        if (mood > 60f) mood -= dt * 0.01f; else mood += dt * 0.01f;
        if (angryT > 0) angryT -= dt;
        if (squashT > 0) squashT -= dt;
        saveT -= dt;
        if (saveT <= 0) { saveT = 10f; saveStats(); }

        // болтовня
        talkT -= dt;
        if (talkT <= 0) {
            talkT = rand(30, 70);
            if (talk && mode != SLEEP && mode != DRAG && mode != THROWN && !panel.isShown()) {
                if (hunger < 30f) say("Хочу кушать… 🐟 Зажми меня!", 2.5f);
                else if (mood < 30f) say("Мне грустно… погладь меня 🥺", 2.5f);
                else say(pick(IDLE_PHRASES), 2.2f);
            }
        }

        // моргание
        blinkT -= dt;
        if (blinkT <= 0) { blinkDur = 0.13f; blinkT = rand(2.5f, 5.5f); }
        if (blinkDur > 0) blinkDur -= dt;

        // сброс анимации
        float flap = (float) Math.sin(time * 1.6f) * 3f;
        float bodyTilt = 0f, headTilt = 0f, liftL = 0f, liftR = 0f;
        float breathe = (float) Math.sin(time * 2.2f) * 0.015f;
        int face = blinkDur > 0 ? CatView.FACE_BLINK : CatView.FACE_NORMAL;
        if (angryT > 0) face = CatView.FACE_ANGRY;
        liftTarget = 0f;
        boolean orbit = false;

        switch (mode) {
            case IDLE:
                headTilt = (float) Math.sin(time * 0.7f) * 6f;
                if (modeT > modeDur) pickNext();
                break;

            case WALK:
            case RUNAWAY: {
                float fast = mode == RUNAWAY ? 1.8f : 1f;
                walkPhase += dt * 13f * fast;
                float sn = (float) Math.sin(walkPhase);
                liftL = Math.max(0f, sn) * 16f;
                liftR = Math.max(0f, -sn) * 16f;
                bodyTilt = sn * 5f;
                headTilt = -sn * 3f;
                flap = Math.abs(sn) * (mode == RUNAWAY ? 22f : 6f);
                if (moveToTarget(dt)) {
                    setMode(IDLE, mode == RUNAWAY ? 4f : rand(1, 4));
                    if (rnd.nextFloat() < 0.25f) setMode(HAPPY, 0.9f);
                }
                if (mode == RUNAWAY) face = CatView.FACE_ANGRY;
                break;
            }

            case FLY: {
                boolean arrived = moveToTarget(dt);
                flap = 10f + 30f * (0.5f + 0.5f * (float) Math.sin(time * 22f));
                bodyTilt = Math.max(-10f, Math.min(10f, (tx - x) * 0.05f));
                if (!arrived) {
                    liftTarget = catH * 0.45f + (float) Math.sin(time * 3f) * catH * 0.05f;
                } else if (lift < 2f) {
                    setMode(IDLE, rand(1, 3));
                    squashT = 0.25f;
                }
                if (blinkDur <= 0 && angryT <= 0) face = CatView.FACE_HAPPY;
                break;
            }

            case DRAG:
                flap = 15f + 25f * (0.5f + 0.5f * (float) Math.sin(time * 26f));
                headTilt = (float) Math.sin(time * 9f) * 6f;
                liftL = 6f + (float) Math.sin(time * 12f) * 5f;
                liftR = 6f - (float) Math.sin(time * 12f) * 5f;
                if (angryT <= 0) face = CatView.FACE_BLINK;
                break;

            case THROWN: {
                x += vx * dt;
                y += vy * dt;
                float f = (float) Math.exp(-1.6 * dt);
                vx *= f;
                vy *= f;
                if (x < minX()) { x = minX(); vx = Math.abs(vx) * 0.7f; bonk(); }
                if (x > maxX()) { x = maxX(); vx = -Math.abs(vx) * 0.7f; bonk(); }
                if (y < minY()) { y = minY(); vy = Math.abs(vy) * 0.7f; bonk(); }
                if (y > maxY()) { y = maxY(); vy = -Math.abs(vy) * 0.7f; bonk(); }
                float sp = (float) Math.hypot(vx, vy);
                flap = 10f + 30f * (0.5f + 0.5f * (float) Math.sin(time * 28f));
                bodyTilt = Math.max(-25f, Math.min(25f, vx / (40f * d)));
                face = sp > 900 * d ? CatView.FACE_DIZZY : CatView.FACE_BLINK;
                if (sp < 70 * d) {
                    squashT = 0.3f;
                    if (maxSpeed > 2200 * d || bounces >= 2) {
                        setMode(DIZZY, 2.8f);
                        say("Голова кружится… 💫", 1.8f);
                    } else {
                        setMode(IDLE, 2f);
                        say("Фух! Приземлилась", 1.4f);
                    }
                }
                break;
            }

            case HIT: {
                float k = Math.max(0f, 1f - modeT / modeDur);
                headTilt = (float) Math.sin(modeT * 60f) * 10f * k;
                flap = 25f * k;
                face = angryT > 0 ? CatView.FACE_ANGRY : CatView.FACE_BLINK;
                if (modeT > modeDur) setMode(IDLE, rand(1, 2.5f));
                break;
            }

            case DIZZY:
                headTilt = (float) Math.sin(time * 6f) * 12f;
                bodyTilt = (float) Math.sin(time * 3f) * 7f;
                flap = 4f;
                face = CatView.FACE_DIZZY;
                orbit = true;
                if (modeT > modeDur) setMode(IDLE, 2f);
                break;

            case SLEEP:
                breathe = (float) Math.sin(time * 1.2f) * 0.03f;
                headTilt = 12f;
                flap = 0f;
                face = CatView.FACE_SLEEP;
                if (fxTimer > 1.3f) {
                    fxTimer = 0f;
                    fx.emoji("💤", x + catW * 0.45f, y - catH * 0.95f, 12 * d, -28 * d, 0, 2.2f, 20);
                }
                if (modeT > modeDur) wake();
                break;

            case DANCE: {
                float b = time * 7f;
                bodyTilt = (float) Math.sin(b) * 14f;
                headTilt = (float) Math.sin(b + 1f) * 8f;
                flap = 20f * (0.5f + 0.5f * (float) Math.sin(b * 2f));
                liftL = Math.max(0f, (float) Math.sin(b)) * 14f;
                liftR = Math.max(0f, -(float) Math.sin(b)) * 14f;
                liftTarget = Math.abs((float) Math.sin(b)) * catH * 0.06f;
                face = CatView.FACE_HAPPY;
                if (fxTimer > 0.4f) {
                    fxTimer = 0f;
                    fx.emoji(rnd.nextBoolean() ? "🎵" : "🎶", x + rand(-catW * 0.7f, catW * 0.7f),
                            y - lift - catH * rand(0.6f, 1f), rand(-20, 20) * d, -45 * d, 0, 1.4f, 22);
                }
                if (modeT > modeDur) setMode(IDLE, 2f);
                break;
            }

            case EAT:
                headTilt = modeT > 0.6f ? (float) Math.sin(time * 16f) * 5f : 0f;
                face = modeT > 0.6f ? CatView.FACE_HAPPY : CatView.FACE_NORMAL;
                flap = 8f;
                if (modeT > 0.6f) hearts(0.45f);
                if (modeT > modeDur) setMode(IDLE, 2f);
                break;

            case PET:
                headTilt = 14f + (float) Math.sin(time * 3f) * 4f;
                flap = 12f + (float) Math.sin(time * 4f) * 5f;
                face = CatView.FACE_HAPPY;
                hearts(0.3f);
                if (modeT > modeDur) setMode(IDLE, 2f);
                break;

            case THINK:
                headTilt = 10f + (float) Math.sin(time * 2f) * 6f;
                flap = 4f + (float) Math.sin(time * 3f) * 3f;
                if (fxTimer > 0.9f) {
                    fxTimer = 0f;
                    fx.emoji(rnd.nextBoolean() ? "💭" : "❓", x + catW * 0.4f, y - lift - catH * 0.95f,
                            10 * d, -35 * d, 0, 1.4f, 20);
                }
                if (!busy) setMode(IDLE, 2f);
                break;

            case HAPPY:
                flap = 15f + 25f * (0.5f + 0.5f * (float) Math.sin(time * 20f));
                liftTarget = Math.abs((float) Math.sin(modeT * 9f)) * catH * 0.1f;
                if (angryT <= 0) face = CatView.FACE_HAPPY;
                if (modeT > modeDur) setMode(IDLE, rand(1, 3));
                break;
        }

        // подъём (полёт / прыжки)
        if (mode == DRAG || mode == THROWN) {
            lift = 0f;
        } else if (mode == HAPPY || mode == DANCE) {
            lift = liftTarget;
        } else {
            lift += (liftTarget - lift) * Math.min(1f, dt * 3f);
            if (lift < 0.5f && liftTarget == 0f) lift = 0f;
        }

        if (mode != DRAG) clampPos();

        // сплющивание после удара/приземления
        float sx = 1f, sy = 1f;
        if (squashT > 0) {
            float k = squashT / 0.3f;
            sx = 1f + 0.15f * k;
            sy = 1f - 0.18f * k;
        }

        cat.face = face;
        cat.flap = flap;
        cat.bodyTilt = bodyTilt;
        cat.headTilt = headTilt;
        cat.breathe = breathe;
        cat.liftL = liftL;
        cat.liftR = liftR;
        cat.squashX = sx;
        cat.squashY = sy;

        placeWindow();
        try { wm.updateViewLayout(cat, lp); } catch (Exception ignored) { }
        cat.invalidate();

        // эффекты
        fx.ax = x;
        fx.ay = y - lift - catH * 1.0f;
        fx.hx = x;
        fx.hy = y - lift - catH * 0.9f;
        fx.orbitR = catW * 0.55f;
        fx.orbit = orbit;
        fx.shadowX = x;
        fx.shadowY = y - 2 * d;
        fx.shadowW = catW * 0.8f;
        fx.shadowA = Math.min(1f, lift / (catH * 0.3f)) * 0.3f;
        fx.step(dt);
        boolean act = fx.active();
        if (act || fxWasActive) fx.invalidate();
        fxWasActive = act;
    }

    private void hearts(float every) {
        if (fxTimer > every) {
            fxTimer = 0f;
            fx.emoji("💖", x + rand(-catW * 0.5f, catW * 0.5f), y - lift - catH * rand(0.7f, 1f),
                    rand(-15, 15) * d, -50 * d, 0, 1.2f, 20);
        }
    }

    private void bonk() {
        bounces++;
        squashT = 0.3f;
        vibrate(15);
        fx.emoji("💥", x, y - catH * 0.5f, 0, 0, 0, 0.35f, 30);
        if (bounces == 1 && rnd.nextFloat() < 0.5f) say("Бум!", 0.9f);
    }

    // ---------------- разное ----------------

    private void say(String s, float sec) {
        if (fx != null) fx.say(s.replace("{n}", name), sec);
    }

    private float rand(float a, float b) { return a + rnd.nextFloat() * (b - a); }

    private String pick(String[] arr) { return arr[rnd.nextInt(arr.length)]; }

    private void vibrate(int ms) {
        try {
            if (vib != null && vib.hasVibrator()) {
                vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Exception ignored) { }
    }

    private void loadStats() {
        hunger = prefs.getFloat("hunger", 80f);
        mood = prefs.getFloat("mood", 80f);
        hits = prefs.getInt("hits", 0);
        long lastSave = prefs.getLong("saved", 0L);
        if (lastSave > 0) {
            float hours = (System.currentTimeMillis() - lastSave) / 3600000f;
            hunger = Math.max(0f, hunger - hours * 100f / 6f);
        }
    }

    private void saveStats() {
        if (prefs == null) return;
        prefs.edit()
                .putFloat("hunger", hunger)
                .putFloat("mood", mood)
                .putInt("hits", hits)
                .putLong("saved", System.currentTimeMillis())
                .apply();
    }

    private void startAsForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Assistant Meowl",
                NotificationManager.IMPORTANCE_LOW));

        Intent stop = new Intent(this, CatService.class).setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 2, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(name + " гуляет по экрану")
                .setContentText("Зажми её — откроется меню. Нажми — ударишь 😼")
                .setContentIntent(openPi)
                .addAction(new Notification.Action.Builder(null, "Убрать", stopPi).build())
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        instance = null;
        io.shutdownNow();
        saveStats();
        h.removeCallbacksAndMessages(null);
        if (panel != null) panel.hide();
        if (wm != null) {
            if (cat != null) try { wm.removeView(cat); } catch (Exception ignored) { }
            if (fx != null) try { wm.removeView(fx); } catch (Exception ignored) { }
        }
        if (vt != null) { vt.recycle(); vt = null; }
        super.onDestroy();
    }
}

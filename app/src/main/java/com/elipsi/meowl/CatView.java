package com.elipsi.meowl;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Рисует Meowl из кусочков (голова, тело, крылья, лапки) и анимирует их. */
public class CatView extends View {

    public static final int FACE_NORMAL = 0, FACE_BLINK = 1, FACE_HAPPY = 2,
            FACE_SLEEP = 3, FACE_DIZZY = 4, FACE_ANGRY = 5;

    /** Окно чуть больше самого Meowl, чтобы крыльям было куда махать. */
    public static final float W_PAD = 1.8f;   // ширина окна / ширина Meowl
    public static final float H_PAD = 1.1f;   // высота окна / высота Meowl

    public Skin skin;

    // параметры анимации (их выставляет сервис)
    public int face = FACE_NORMAL;
    public float flap = 0f;        // угол крыльев, градусы (+ наружу)
    public float bodyTilt = 0f;    // наклон всего тела, градусы
    public float headTilt = 0f;    // наклон головы, градусы
    public float breathe = 0f;     // дыхание, доля
    public float liftL = 0f, liftR = 0f; // подъём лапок, px пиксельного спрайта
    public float squashX = 1f, squashY = 1f;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint lidPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    // для превью в главном окне
    private float demoT = 0f, demoBlink = 2f;

    public CatView(Context c, String skinId) {
        super(c);
        skin = Skin.get(c.getResources(), skinId);
        linePaint.setColor(0xFF281A12);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setSkin(String id) {
        skin = Skin.get(getResources(), id);
        invalidate();
    }

    /** Ширина Meowl относительно высоты. */
    public float aspect() { return skin.w / skin.h; }

    @Override
    protected void onDraw(Canvas c) {
        Skin s = skin;
        float catH = getHeight() / H_PAD;
        float sc = catH / s.h;

        c.save();
        c.translate(getWidth() / 2f, getHeight() - 2f);
        float waddle = s.pixel ? 0f : (liftL - liftR) * 0.3f;
        c.rotate(bodyTilt + waddle);
        c.scale(sc * squashX, sc * squashY);
        c.translate(-s.w / 2f, -s.h);

        if (s.pixel) {
            c.drawBitmap(s.footL, 0, 402 - liftL, paint);
            c.drawBitmap(s.footR, 134, 402 - liftR, paint);
            c.scale(1f, 1f + breathe, s.w / 2f, 402);
        } else {
            c.scale(1f, 1f + breathe, s.w / 2f, s.h);
        }

        float f = flap * s.flapScale;
        if (s.pixel) {
            drawWings(c, s, f, 180);
            c.drawBitmap(s.body, 0, 180, paint);
        } else {
            c.drawBitmap(s.body, 0, 0, paint);
            drawWings(c, s, f, 0);
        }

        c.save();
        c.rotate(headTilt, s.neckX, s.neckY);
        if (s.pixel) {
            int i = Math.max(0, Math.min(s.heads.length - 1, face));
            c.drawBitmap(s.heads[i], 0, 0, paint);
        } else {
            c.drawBitmap(s.head, 0, 0, paint);
            drawFace(c, s);
        }
        c.restore();

        c.restore();
    }

    private void drawWings(Canvas c, Skin s, float f, float top) {
        if (!s.wings || s.wingL == null) return;
        c.save();
        c.rotate(f, s.wlx, s.wly);
        c.drawBitmap(s.wingL, 0, top, paint);
        c.restore();
        c.save();
        c.rotate(-f, s.wrx, s.wry);
        c.drawBitmap(s.wingR, 0, top, paint);
        c.restore();
    }

    /** Для фото-скинов: рисуем веки, брови и т.д. поверх настоящих глаз. */
    private void drawFace(Canvas c, Skin s) {
        if (face == FACE_NORMAL || s.eyes == null) return;
        lidPaint.setColor(s.lid);
        for (int i = 0; i < 2; i++) {
            float cx = s.eyes[i * 4], cy = s.eyes[i * 4 + 1], rx = s.eyes[i * 4 + 2], ry = s.eyes[i * 4 + 3];
            linePaint.setStrokeWidth(Math.max(3f, rx * 0.2f));
            if (face == FACE_ANGRY) {
                linePaint.setStrokeWidth(Math.max(4f, rx * 0.3f));
                float dir = i == 0 ? 1f : -1f;
                c.drawLine(cx - dir * rx * 1.1f, cy - ry * 1.55f, cx + dir * rx * 0.9f, cy - ry * 1.0f, linePaint);
                continue;
            }
            c.drawOval(cx - rx * 1.15f, cy - ry * 1.15f, cx + rx * 1.15f, cy + ry * 1.15f, lidPaint);
            path.reset();
            switch (face) {
                case FACE_BLINK:
                    c.drawLine(cx - rx * 0.95f, cy, cx + rx * 0.95f, cy, linePaint);
                    break;
                case FACE_HAPPY:
                    path.moveTo(cx - rx * 0.9f, cy + ry * 0.3f);
                    path.quadTo(cx, cy - ry * 0.8f, cx + rx * 0.9f, cy + ry * 0.3f);
                    c.drawPath(path, linePaint);
                    break;
                case FACE_SLEEP:
                    path.moveTo(cx - rx * 0.9f, cy - ry * 0.15f);
                    path.quadTo(cx, cy + ry * 0.7f, cx + rx * 0.9f, cy - ry * 0.15f);
                    c.drawPath(path, linePaint);
                    break;
                case FACE_DIZZY:
                    c.drawLine(cx - rx * 0.7f, cy - ry * 0.7f, cx + rx * 0.7f, cy + ry * 0.7f, linePaint);
                    c.drawLine(cx - rx * 0.7f, cy + ry * 0.7f, cx + rx * 0.7f, cy - ry * 0.7f, linePaint);
                    break;
            }
        }
    }

    /** Простая анимация для превью: дышит, моргает, иногда машет крыльями. */
    public void demoStep(float dt) {
        demoT += dt;
        breathe = (float) Math.sin(demoT * 2.2f) * 0.015f;
        headTilt = (float) Math.sin(demoT * 0.8f) * 5f;
        float cycle = demoT % 7f;
        if (cycle < 1.6f) {
            face = FACE_HAPPY;
            flap = 12f + 22f * (0.5f + 0.5f * (float) Math.sin(demoT * 18f));
        } else {
            flap = (float) Math.sin(demoT * 1.6f) * 3f;
            demoBlink -= dt;
            if (demoBlink < 0f) {
                face = FACE_BLINK;
                if (demoBlink < -0.13f) demoBlink = 2.5f + (float) Math.random() * 3f;
            } else {
                face = FACE_NORMAL;
            }
        }
        invalidate();
    }
}

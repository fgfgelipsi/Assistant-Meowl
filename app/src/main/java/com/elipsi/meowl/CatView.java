package com.elipsi.meowl;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Рисует Meowl из кусочков (голова, тело, крылья, лапки) и анимирует их. */
public class CatView extends View {

    public static final int FACE_NORMAL = 0, FACE_BLINK = 1, FACE_HAPPY = 2,
            FACE_SLEEP = 3, FACE_DIZZY = 4, FACE_ANGRY = 5;

    /** Окно чуть больше самой Meowl, чтобы крыльям было куда махать. */
    public static final float W_PAD = 1.8f;   // ширина окна / ширина Meowl
    public static final float H_PAD = 1.1f;   // высота окна / высота Meowl
    public static final float SPRITE_W = 268f, SPRITE_H = 508f;

    private static Bitmap[] heads;
    private static Bitmap torso, wingL, wingR, footL, footR;

    // параметры анимации (их выставляет сервис)
    public int face = FACE_NORMAL;
    public float flap = 0f;        // угол крыльев, градусы (+ наружу)
    public float bodyTilt = 0f;    // наклон всего тела, градусы
    public float headTilt = 0f;    // наклон головы, градусы
    public float breathe = 0f;     // дыхание, доля
    public float liftL = 0f, liftR = 0f; // подъём лапок, px спрайта
    public float squashX = 1f, squashY = 1f;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);

    // для превью в главном окне
    private float demoT = 0f, demoBlink = 2f;

    public CatView(Context c) {
        super(c);
        load(c.getResources());
    }

    private static synchronized void load(Resources r) {
        if (torso != null) return;
        heads = new Bitmap[]{
                BitmapFactory.decodeResource(r, R.drawable.cat_head),
                BitmapFactory.decodeResource(r, R.drawable.cat_head_blink),
                BitmapFactory.decodeResource(r, R.drawable.cat_head_happy),
                BitmapFactory.decodeResource(r, R.drawable.cat_head_sleep),
                BitmapFactory.decodeResource(r, R.drawable.cat_head_dizzy),
                BitmapFactory.decodeResource(r, R.drawable.cat_head_angry)
        };
        torso = BitmapFactory.decodeResource(r, R.drawable.cat_torso);
        wingL = BitmapFactory.decodeResource(r, R.drawable.cat_wing_l);
        wingR = BitmapFactory.decodeResource(r, R.drawable.cat_wing_r);
        footL = BitmapFactory.decodeResource(r, R.drawable.cat_foot_l);
        footR = BitmapFactory.decodeResource(r, R.drawable.cat_foot_r);
    }

    @Override
    protected void onDraw(Canvas c) {
        float catH = getHeight() / H_PAD;
        float s = catH / SPRITE_H;

        c.save();
        c.translate(getWidth() / 2f, getHeight() - 2f);
        c.rotate(bodyTilt);
        c.scale(s * squashX, s * squashY);
        c.translate(-SPRITE_W / 2f, -SPRITE_H);

        // лапки
        c.drawBitmap(footL, 0, 402 - liftL, paint);
        c.drawBitmap(footR, 134, 402 - liftR, paint);

        // дыхание: тянем тело вверх от лапок
        c.scale(1f, 1f + breathe, 134, 402);

        // крылья
        c.save();
        c.rotate(flap, 80, 196);
        c.drawBitmap(wingL, 0, 180, paint);
        c.restore();
        c.save();
        c.rotate(-flap, 188, 196);
        c.drawBitmap(wingR, 0, 180, paint);
        c.restore();

        // тело
        c.drawBitmap(torso, 0, 180, paint);

        // голова
        c.save();
        c.rotate(headTilt, 134, 178);
        int f = Math.max(0, Math.min(heads.length - 1, face));
        c.drawBitmap(heads[f], 0, 0, paint);
        c.restore();

        c.restore();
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

package com.elipsi.meowl;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/** Скин Meowl: картинки частей тела + где у него шея, крылья и глаза. */
public class Skin {

    public static final String[] IDS = {"pixel", "xmas", "angel", "demon", "alien"};
    public static final String[] NAMES = {"Обычный", "Новогодний", "Ангел", "Демон", "Инопланетянин"};

    public final String id;
    public final boolean pixel;
    public float w, h;            // размер спрайта
    public float neckX, neckY;    // точка, вокруг которой крутится голова
    public float wlx, wly, wrx, wry; // точки крепления крыльев
    public float[] eyes;          // cx, cy, rx, ry для левого и правого глаза (фото-скины)
    public float heightScale = 1f;
    public float flapScale = 1f;
    public int lid;               // цвет век
    public boolean wings;

    public Bitmap[] heads;        // пиксельный: 6 лиц
    public Bitmap head, body, wingL, wingR, footL, footR;

    private static Skin cached;

    public static int indexOf(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return 0;
    }

    public static int thumbRes(String id) {
        switch (id) {
            case "xmas": return R.drawable.skin_xmas_thumb;
            case "angel": return R.drawable.skin_angel_thumb;
            case "demon": return R.drawable.skin_demon_thumb;
            case "alien": return R.drawable.skin_alien_thumb;
            default: return R.drawable.skin_pixel_thumb;
        }
    }

    public static synchronized Skin get(Resources r, String id) {
        if (cached != null && cached.id.equals(id)) return cached;
        Skin s;
        try {
            s = new Skin(r, id);
        } catch (Throwable t) {
            s = new Skin(r, "pixel");
        }
        cached = s;
        return s;
    }

    // w, h, neckY, wlx, wly, wrx, wry, eyeL(cx,cy,rx,ry), eyeR(cx,cy,rx,ry)
    private static float[] meta(String id) {
        switch (id) {
            case "xmas": return new float[]{282f, 560f, 189.5f, 22.9f, 242.1f, 202.0f, 245.9f, 66.7f, 117.0f, 21.0f, 21.0f, 148.7f, 117.0f, 21.0f, 21.0f};
            case "angel": return new float[]{395f, 560f, 212.8f, 115.9f, 159.6f, 279.6f, 159.6f, 161.5f, 134.9f, 22.0f, 20.9f, 233.6f, 134.9f, 22.0f, 20.9f};
            case "demon": return new float[]{400f, 560f, 188.9f, 108.6f, 188.9f, 293.1f, 188.9f, 165.4f, 132.1f, 17.6f, 17.6f, 235.9f, 132.1f, 17.6f, 17.6f};
            case "alien": return new float[]{265f, 560f, 208.4f, 36.9f, 232.5f, 230.5f, 232.5f, 94.2f, 138.3f, 22.0f, 20.8f, 172.4f, 138.3f, 22.0f, 20.8f};
        }
        return null;
    }

    private static int lidColor(String id) {
        switch (id) {
            case "xmas": return 0xFFE6D8E8;
            case "angel": return 0xFFFAEEE0;
            case "demon": return 0xFF20090B;
            case "alien": return 0xFF63EB2A;
        }
        return 0xFFA8782C;
    }

    private Skin(Resources r, String id) {
        float[] m = meta(id);
        this.pixel = m == null;
        this.id = pixel ? "pixel" : id;
        if (pixel) {
            w = 268f; h = 508f;
            neckX = 134f; neckY = 178f;
            wlx = 80f; wly = 196f; wrx = 188f; wry = 196f;
            wings = true;
            heads = new Bitmap[]{
                    BitmapFactory.decodeResource(r, R.drawable.cat_head),
                    BitmapFactory.decodeResource(r, R.drawable.cat_head_blink),
                    BitmapFactory.decodeResource(r, R.drawable.cat_head_happy),
                    BitmapFactory.decodeResource(r, R.drawable.cat_head_sleep),
                    BitmapFactory.decodeResource(r, R.drawable.cat_head_dizzy),
                    BitmapFactory.decodeResource(r, R.drawable.cat_head_angry)
            };
            body = BitmapFactory.decodeResource(r, R.drawable.cat_torso);
            wingL = BitmapFactory.decodeResource(r, R.drawable.cat_wing_l);
            wingR = BitmapFactory.decodeResource(r, R.drawable.cat_wing_r);
            footL = BitmapFactory.decodeResource(r, R.drawable.cat_foot_l);
            footR = BitmapFactory.decodeResource(r, R.drawable.cat_foot_r);
            return;
        }
        w = m[0]; h = m[1];
        neckX = w / 2f; neckY = m[2];
        wlx = m[3]; wly = m[4]; wrx = m[5]; wry = m[6];
        eyes = new float[]{m[7], m[8], m[9], m[10], m[11], m[12], m[13], m[14]};
        wings = true;
        flapScale = 0.6f;
        lid = lidColor(id);
        switch (id) {
            case "xmas":
                head = BitmapFactory.decodeResource(r, R.drawable.skin_xmas_head);
                body = BitmapFactory.decodeResource(r, R.drawable.skin_xmas_body);
                wingL = BitmapFactory.decodeResource(r, R.drawable.skin_xmas_wingl);
                wingR = BitmapFactory.decodeResource(r, R.drawable.skin_xmas_wingr);
                break;
            case "angel":
                head = BitmapFactory.decodeResource(r, R.drawable.skin_angel_head);
                body = BitmapFactory.decodeResource(r, R.drawable.skin_angel_body);
                wingL = BitmapFactory.decodeResource(r, R.drawable.skin_angel_wingl);
                wingR = BitmapFactory.decodeResource(r, R.drawable.skin_angel_wingr);
                break;
            case "demon":
                head = BitmapFactory.decodeResource(r, R.drawable.skin_demon_head);
                body = BitmapFactory.decodeResource(r, R.drawable.skin_demon_body);
                wingL = BitmapFactory.decodeResource(r, R.drawable.skin_demon_wingl);
                wingR = BitmapFactory.decodeResource(r, R.drawable.skin_demon_wingr);
                break;
            default: // alien
                head = BitmapFactory.decodeResource(r, R.drawable.skin_alien_head);
                body = BitmapFactory.decodeResource(r, R.drawable.skin_alien_body);
                wingL = BitmapFactory.decodeResource(r, R.drawable.skin_alien_wingl);
                wingR = BitmapFactory.decodeResource(r, R.drawable.skin_alien_wingr);
                break;
        }
    }
}

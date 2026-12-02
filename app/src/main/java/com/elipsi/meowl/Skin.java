package com.elipsi.meowl;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/** Скин Meowl: картинки частей тела + где у него шея, крылья и глаза. */
public class Skin {

    public static final String[] IDS = {"pixel", "photo", "xmas", "alien", "fat"};
    public static final String[] NAMES = {"Пиксельный", "Настоящий", "Новогодний", "Инопланетный", "Пухляш"};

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
            case "photo": return R.drawable.skin_photo_thumb;
            case "xmas": return R.drawable.skin_xmas_thumb;
            case "alien": return R.drawable.skin_alien_thumb;
            case "fat": return R.drawable.skin_fat_thumb;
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

    // w, h, neckY, wlx, wly, wrx, wry, eyeL(cx,cy,rx,ry), eyeR(cx,cy,rx,ry), heightScale, hasWings
    private static float[] meta(String id) {
        switch (id) {
            case "photo": return new float[]{292f, 560f, 172.8f, 20.8f, 212.7f, 229.1f, 181.6f, 72.7f, 94.8f, 19.1f, 19.1f, 170.1f, 98.4f, 20.8f, 19.9f, 1.0f, 1f};
            case "xmas": return new float[]{324f, 560f, 222.5f, 25.1f, 267.1f, 257.3f, 254.9f, 81.7f, 141.6f, 19.4f, 19.4f, 183.7f, 144.0f, 21.8f, 20.2f, 1.0f, 1f};
            case "alien": return new float[]{323f, 560f, 217.0f, 22.6f, 245.3f, 270.3f, 228.8f, 83.5f, 134.9f, 24.1f, 17.5f, 195.8f, 137.8f, 29.3f, 17.9f, 1.0f, 1f};
            case "fat": return new float[]{609f, 560f, 252.7f, 0f, 0f, 0f, 0f, 191.7f, 127.4f, 48.2f, 48.2f, 364.1f, 153.1f, 58.9f, 56.7f, 0.62f, 0f};
        }
        return null;
    }

    private static int lidColor(String id) {
        switch (id) {
            case "photo": return 0xFFBAAE87;
            case "xmas": return 0xFFD3C3A7;
            case "alien": return 0xFFC9DD86;
            case "fat": return 0xFF4A3A2A;
        }
        return 0xFFA8782C;
    }

    private Skin(Resources r, String id) {
        this.id = id;
        this.pixel = !"photo".equals(id) && !"xmas".equals(id) && !"alien".equals(id) && !"fat".equals(id);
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
        float[] m = meta(id);
        w = m[0]; h = m[1];
        neckX = w / 2f; neckY = m[2];
        wlx = m[3]; wly = m[4]; wrx = m[5]; wry = m[6];
        eyes = new float[]{m[7], m[8], m[9], m[10], m[11], m[12], m[13], m[14]};
        heightScale = m[15];
        wings = m[16] > 0.5f;
        flapScale = 0.6f;
        lid = lidColor(id);
        switch (id) {
            case "photo":
                head = BitmapFactory.decodeResource(r, R.drawable.skin_photo_head);
                body = BitmapFactory.decodeResource(r, R.drawable.skin_photo_body);
                wingL = BitmapFactory.decodeResource(r, R.drawable.skin_photo_wingl);
                wingR = BitmapFactory.decodeResource(r, R.drawable.skin_photo_wingr);
                break;
            case "xmas":
                head = BitmapFactory.decodeResource(r, R.drawable.skin_xmas_head);
                body = BitmapFactory.decodeResource(r, R.drawable.skin_xmas_body);
                wingL = BitmapFactory.decodeResource(r, R.drawable.skin_xmas_wingl);
                wingR = BitmapFactory.decodeResource(r, R.drawable.skin_xmas_wingr);
                break;
            case "alien":
                head = BitmapFactory.decodeResource(r, R.drawable.skin_alien_head);
                body = BitmapFactory.decodeResource(r, R.drawable.skin_alien_body);
                wingL = BitmapFactory.decodeResource(r, R.drawable.skin_alien_wingl);
                wingR = BitmapFactory.decodeResource(r, R.drawable.skin_alien_wingr);
                break;
            default: // fat
                head = BitmapFactory.decodeResource(r, R.drawable.skin_fat_head);
                body = BitmapFactory.decodeResource(r, R.drawable.skin_fat_body);
                break;
        }
    }
}

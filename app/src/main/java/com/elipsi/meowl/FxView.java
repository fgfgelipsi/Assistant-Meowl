package com.elipsi.meowl;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;

import java.util.ArrayList;

/** Прозрачный слой на весь экран: облачка с текстом, звёздочки, сердечки, перья, тень. */
public class FxView extends View {

    static class P {
        String txt;          // эмодзи; null = пёрышко
        float x, y, vx, vy, g, life, max, rot, vr, size;
    }

    private final ArrayList<P> ps = new ArrayList<>();
    private final float d;

    // облачко
    private String bubble;
    private float bubbleT;
    private StaticLayout bubbleLayout;
    public float ax, ay;          // куда указывает хвостик облачка (над головой)
    // звёздочки вокруг головы
    public boolean orbit;
    public float hx, hy, orbitR, time;
    // тень
    public float shadowX, shadowY, shadowW, shadowA;

    private final TextPaint bubbleText = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emoji = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint feather = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] loc = new int[2];
    private final RectF r = new RectF();
    private final Path tail = new Path();

    public FxView(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
        bubbleText.setColor(0xFF2A1E14);
        bubbleText.setTextSize(15 * getResources().getDisplayMetrics().scaledDensity);
        bubbleText.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        emoji.setTextAlign(Paint.Align.CENTER);
        fill.setColor(Color.WHITE);
        stroke.setColor(0xFF2A1E14);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.5f * d);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        feather.setColor(0xFFA8782C);
        shadow.setColor(Color.BLACK);
    }

    public void setTheme(Theme t) {
        fill.setColor(t.speechBg);
        stroke.setColor(t.speechBorder);
        bubbleText.setColor(t.speechText);
        if (bubble != null) say(bubble, bubbleT);
    }

    public void say(String text, float seconds) {
        bubble = text;
        bubbleT = seconds;
        int maxW = (int) (210 * d);
        int w = (int) Math.min(maxW, bubbleText.measureText(text) + 2);
        bubbleLayout = StaticLayout.Builder.obtain(text, 0, text.length(), bubbleText, Math.max(1, w))
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build();
    }

    public void emoji(String e, float x, float y, float vx, float vy, float g, float life, float sizeDp) {
        P p = new P();
        p.txt = e; p.x = x; p.y = y; p.vx = vx; p.vy = vy; p.g = g;
        p.life = life; p.max = life; p.size = sizeDp * d;
        p.rot = 0; p.vr = 0;
        ps.add(p);
    }

    public void feather(float x, float y, float vx, float vy) {
        P p = new P();
        p.txt = null; p.x = x; p.y = y; p.vx = vx; p.vy = vy; p.g = 260 * d;
        p.life = 1.3f; p.max = 1.3f; p.size = (6 + (float) Math.random() * 4) * d;
        p.rot = (float) (Math.random() * 360); p.vr = (float) (Math.random() * 600 - 300);
        ps.add(p);
    }

    public boolean active() {
        return !ps.isEmpty() || bubbleT > 0 || orbit || shadowA > 0.01f;
    }

    public void clearAll() {
        ps.clear();
        bubbleT = 0;
        orbit = false;
        shadowA = 0;
    }

    public void step(float dt) {
        time += dt;
        if (bubbleT > 0) bubbleT -= dt;
        for (int i = ps.size() - 1; i >= 0; i--) {
            P p = ps.get(i);
            p.life -= dt;
            if (p.life <= 0) { ps.remove(i); continue; }
            p.vy += p.g * dt;
            if (p.txt == null) { p.vx *= (float) Math.exp(-2.5 * dt); if (p.vy > 60 * d) p.vy = 60 * d; }
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.rot += p.vr * dt;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        getLocationOnScreen(loc);
        c.save();
        c.translate(-loc[0], -loc[1]);

        if (shadowA > 0.01f) {
            shadow.setAlpha((int) (255 * Math.min(1f, shadowA)));
            r.set(shadowX - shadowW / 2, shadowY - shadowW * 0.12f, shadowX + shadowW / 2, shadowY + shadowW * 0.12f);
            c.drawOval(r, shadow);
        }

        for (P p : ps) {
            float a = Math.min(1f, p.life / (p.max * 0.35f));
            if (p.txt == null) {
                feather.setAlpha((int) (255 * a));
                c.save();
                c.rotate(p.rot, p.x, p.y);
                r.set(p.x - p.size, p.y - p.size * 0.35f, p.x + p.size, p.y + p.size * 0.35f);
                c.drawOval(r, feather);
                c.restore();
            } else {
                emoji.setAlpha((int) (255 * a));
                emoji.setTextSize(p.size);
                c.drawText(p.txt, p.x, p.y, emoji);
            }
        }

        if (orbit) {
            emoji.setAlpha(255);
            emoji.setTextSize(18 * d);
            for (int i = 0; i < 3; i++) {
                double ang = time * 4.0 + i * Math.PI * 2 / 3;
                float sx = hx + (float) Math.cos(ang) * orbitR;
                float sy = hy + (float) Math.sin(ang) * orbitR * 0.35f;
                c.drawText("⭐", sx, sy, emoji);
            }
        }

        if (bubbleT > 0 && bubbleLayout != null) drawBubble(c);
        c.restore();
    }

    private void drawBubble(Canvas c) {
        float pad = 10 * d;
        float w = bubbleLayout.getWidth() + pad * 2;
        float h = bubbleLayout.getHeight() + pad * 1.6f;
        float left = ax - w / 2;
        float screenW = getWidth() + loc[0];
        left = Math.max(8 * d, Math.min(left, screenW - w - 8 * d));
        float bottom = ay - 10 * d;
        float top = bottom - h;
        if (top < 30 * d) { top = 30 * d; bottom = top + h; }
        float alpha = Math.min(1f, bubbleT / 0.25f);
        fill.setAlpha((int) (255 * alpha));
        stroke.setAlpha((int) (255 * alpha));
        bubbleText.setAlpha((int) (255 * alpha));

        r.set(left, top, left + w, bottom);
        float tx = Math.max(left + 14 * d, Math.min(ax, left + w - 14 * d));
        tail.reset();
        tail.moveTo(tx - 7 * d, bottom - 1);
        tail.lineTo(tx, bottom + 9 * d);
        tail.lineTo(tx + 7 * d, bottom - 1);
        tail.close();

        c.drawRoundRect(r, 14 * d, 14 * d, fill);
        c.drawRoundRect(r, 14 * d, 14 * d, stroke);
        c.drawPath(tail, fill);
        c.drawLine(tx - 7 * d, bottom, tx, bottom + 9 * d, stroke);
        c.drawLine(tx, bottom + 9 * d, tx + 7 * d, bottom, stroke);

        c.save();
        c.translate(left + pad, top + pad * 0.8f);
        bubbleLayout.draw(c);
        c.restore();
    }
}

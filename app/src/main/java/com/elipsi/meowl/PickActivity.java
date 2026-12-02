package com.elipsi.meowl;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** Невидимое окошко: открывает галерею, берёт фото задания и отдаёт его Meowl. */
public class PickActivity extends Activity {

    private static final int REQ = 5;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) return;
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(i, "Фото задания"), REQ);
        } catch (Exception e) {
            Toast.makeText(this, "Не нашла галерею", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ && res == RESULT_OK && data != null && data.getData() != null) {
            String b64 = load(data.getData());
            CatService s = CatService.instance;
            if (b64 == null) {
                Toast.makeText(this, "Не получилось открыть фото", Toast.LENGTH_LONG).show();
            } else if (s != null) {
                String q = getIntent().getStringExtra("q");
                s.askAi(q == null ? "" : q, b64);
            }
        }
        finish();
    }

    /** Уменьшаем фото до ~1500px и кодируем в JPEG base64. */
    private String load(Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(is, null, o);
            }
            int max = Math.max(o.outWidth, o.outHeight);
            int sample = 1;
            while (max / (sample * 2) >= 1500) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            Bitmap bm;
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                bm = BitmapFactory.decodeStream(is, null, o2);
            }
            if (bm == null) return null;
            int m = Math.max(bm.getWidth(), bm.getHeight());
            if (m > 1500) {
                float k = 1500f / m;
                Bitmap sc = Bitmap.createScaledBitmap(bm, Math.round(bm.getWidth() * k),
                        Math.round(bm.getHeight() * k), true);
                if (sc != bm) bm.recycle();
                bm = sc;
            }
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            bm.compress(Bitmap.CompressFormat.JPEG, 85, bo);
            bm.recycle();
            return Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }
}

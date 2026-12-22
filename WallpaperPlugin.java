package com.wallora.app;

import android.app.WallpaperManager;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.webkit.URLUtil;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@CapacitorPlugin(name = "Wallpaper")
public class WallpaperPlugin extends Plugin {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private Bitmap fetchBitmap(String source) throws Exception {
        if (source == null || !URLUtil.isHttpsUrl(source)) throw new Exception("آدرس تصویر باید امن (HTTPS) باشد.");
        HttpURLConnection c = (HttpURLConnection) new URL(source).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(30000); c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "WALLORA Android");
        try {
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("دریافت تصویر ناموفق بود: " + code);
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream first = c.getInputStream();
            BitmapFactory.decodeStream(first, null, bounds);
            first.close(); c.disconnect();
            int sample = 1;
            while ((bounds.outWidth / sample) > 4096 || (bounds.outHeight / sample) > 4096) sample *= 2;
            HttpURLConnection d = (HttpURLConnection) new URL(source).openConnection();
            d.setConnectTimeout(20000); d.setReadTimeout(30000); d.setInstanceFollowRedirects(true);
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options(); opts.inSampleSize = sample;
                Bitmap bitmap = BitmapFactory.decodeStream(d.getInputStream(), null, opts);
                if (bitmap == null) throw new Exception("فایل تصویر معتبر نیست.");
                return bitmap;
            } finally { d.disconnect(); }
        } finally { if (c.getResponseCode() >= 0) c.disconnect(); }
    }

    @PluginMethod
    public void setWallpaper(PluginCall call) {
        String source = call.getString("url");
        String target = call.getString("target", "home");
        executor.execute(() -> {
            Bitmap bitmap = null;
            try {
                bitmap = fetchBitmap(source);
                WallpaperManager manager = WallpaperManager.getInstance(getContext());
                if ("home".equals(target)) manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM);
                else {
                    if (Build.VERSION.SDK_INT < 24) throw new Exception("تنظیم صفحه قفل به Android 7.0 یا بالاتر نیاز دارد.");
                    if ("lock".equals(target)) manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK);
                    else if ("both".equals(target)) manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
                    else throw new Exception("نوع مقصد نامعتبر است.");
                }
                JSObject result = new JSObject(); result.put("success", true); call.resolve(result);
            } catch (Exception e) { call.reject(e.getMessage(), e); }
            finally { if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle(); }
        });
    }

    @PluginMethod
    public void saveImage(PluginCall call) {
        String source = call.getString("url");
        executor.execute(() -> {
            Bitmap bitmap = null;
            try {
                bitmap = fetchBitmap(source);
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, "WALLORA-" + System.currentTimeMillis() + ".jpg");
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                if (Build.VERSION.SDK_INT >= 29) values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/WALLORA");
                Uri uri = getContext().getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null) throw new Exception("ساخت فایل در گالری ناموفق بود.");
                try (OutputStream out = getContext().getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new Exception("دسترسی به گالری ممکن نیست.");
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out);
                }
                JSObject result = new JSObject(); result.put("success", true); result.put("uri", uri.toString()); call.resolve(result);
            } catch (Exception e) { call.reject(e.getMessage(), e); }
            finally { if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle(); }
        });
    }
}

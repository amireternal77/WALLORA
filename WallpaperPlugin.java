package com.wallora.app;

import android.Manifest;
import android.app.WallpaperManager;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.PermissionCallback;
import com.getcapacitor.PermissionState;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@CapacitorPlugin(
    name = "Wallpaper",
    permissions = {
        @Permission(
            alias = "storage",
            strings = {
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            }
        )
    }
)
public class WallpaperPlugin extends Plugin {

    private final ExecutorService executor =
        Executors.newSingleThreadExecutor();

    private Bitmap fetchBitmap(String source) throws Exception {

        if (source == null || !source.startsWith("https://")) {
            throw new Exception("آدرس تصویر معتبر نیست.");
        }

        URL url = new URL(source);
        HttpURLConnection connection =
            (HttpURLConnection) url.openConnection();

        connection.setConnectTimeout(20000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "WALLORA Android");

        try {
            int response = connection.getResponseCode();

            if (response < 200 || response >= 300) {
                throw new Exception("دریافت تصویر ناموفق بود.");
            }

            BitmapFactory.Options bounds =
                new BitmapFactory.Options();

            bounds.inJustDecodeBounds = true;

            try (InputStream input = connection.getInputStream()) {
                BitmapFactory.decodeStream(input, null, bounds);
            }

            int sample = 1;

            while (
                bounds.outWidth / sample > 4096 ||
                bounds.outHeight / sample > 4096
            ) {
                sample *= 2;
            }

        } finally {
            connection.disconnect();
        }

        HttpURLConnection download =
            (HttpURLConnection) new URL(source).openConnection();

        download.setConnectTimeout(20000);
        download.setReadTimeout(30000);
        download.setInstanceFollowRedirects(true);
        download.setRequestProperty("User-Agent", "WALLORA Android");

        try {
            BitmapFactory.Options options =
                new BitmapFactory.Options();

            options.inSampleSize = 1;

            try (InputStream input = download.getInputStream()) {
                Bitmap bitmap =
                    BitmapFactory.decodeStream(input, null, options);

                if (bitmap == null) {
                    throw new Exception("فایل تصویر معتبر نیست.");
                }

                return bitmap;
            }

        } finally {
            download.disconnect();
        }
    }

    @PluginMethod
    public void setWallpaper(PluginCall call) {

        String source = call.getString("url");
        String target = call.getString("target", "home");

        executor.execute(() -> {

            Bitmap bitmap = null;

            try {
                bitmap = fetchBitmap(source);

                WallpaperManager manager =
                    WallpaperManager.getInstance(getContext());

                if ("home".equals(target)) {

                    manager.setBitmap(
                        bitmap,
                        null,
                        true,
                        WallpaperManager.FLAG_SYSTEM
                    );

                } else if ("lock".equals(target)) {

                    if (Build.VERSION.SDK_INT < 24) {
                        throw new Exception(
                            "صفحه قفل به Android 7 یا بالاتر نیاز دارد."
                        );
                    }

                    manager.setBitmap(
                        bitmap,
                        null,
                        true,
                        WallpaperManager.FLAG_LOCK
                    );

                } else if ("both".equals(target)) {

                    if (Build.VERSION.SDK_INT < 24) {
                        throw new Exception(
                            "این قابلیت به Android 7 یا بالاتر نیاز دارد."
                        );
                    }

                    manager.setBitmap(
                        bitmap,
                        null,
                        true,
                        WallpaperManager.FLAG_SYSTEM |
                        WallpaperManager.FLAG_LOCK
                    );

                } else {
                    throw new Exception("مقصد انتخاب‌شده معتبر نیست.");
                }

                JSObject result = new JSObject();
                result.put("success", true);

                call.resolve(result);

            } catch (Exception error) {

                call.reject(
                    error.getMessage() == null
                        ? "تنظیم والپیپر ناموفق بود."
                        : error.getMessage(),
                    error
                );

            } finally {

                if (bitmap != null && !bitmap.isRecycled()) {
                    bitmap.recycle();
                }
            }
        });
    }

    @PluginMethod
    public void saveImage(PluginCall call) {

        if (
            Build.VERSION.SDK_INT < 29 &&
            getPermissionState("storage") != PermissionState.GRANTED
        ) {
            requestPermissionForAlias(
                "storage",
                call,
                "storagePermissionCallback"
            );

            return;
        }

        saveImageInternal(call);
    }

    @PermissionCallback
    private void storagePermissionCallback(PluginCall call) {

        if (
            getPermissionState("storage") ==
            PermissionState.GRANTED
        ) {
            saveImageInternal(call);
        } else {
            call.reject("برای ذخیره تصویر، اجازه دسترسی لازم است.");
        }
    }

    private void saveImageInternal(PluginCall call) {

        String source = call.getString("url");

        executor.execute(() -> {

            Bitmap bitmap = null;
            Uri uri = null;

            try {
                bitmap = fetchBitmap(source);

                ContentValues values = new ContentValues();

                values.put(
                    MediaStore.Images.Media.DISPLAY_NAME,
                    "WALLORA-" + System.currentTimeMillis() + ".jpg"
                );

                values.put(
                    MediaStore.Images.Media.MIME_TYPE,
                    "image/jpeg"
                );

                if (Build.VERSION.SDK_INT >= 29) {
                    values.put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "Pictures/WALLORA"
                    );
                }

                uri = getContext().getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                );

                if (uri == null) {
                    throw new Exception("ساخت فایل در گالری ناموفق بود.");
                }

                try (
                    OutputStream output =
                        getContext().getContentResolver()
                            .openOutputStream(uri)
                ) {
                    if (output == null) {
                        throw new Exception("دسترسی به گالری ممکن نیست.");
                    }

                    boolean saved = bitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        95,
                        output
                    );

                    if (!saved) {
                        throw new Exception("ذخیره تصویر ناموفق بود.");
                    }
                }

                JSObject result = new JSObject();
                result.put("success", true);
                result.put("uri", uri.toString());

                call.resolve(result);

            } catch (Exception error) {

                if (uri != null) {
                    getContext().getContentResolver().delete(
                        uri,
                        null,
                        null
                    );
                }

                call.reject(
                    error.getMessage() == null
                        ? "ذخیره تصویر ناموفق بود."
                        : error.getMessage(),
                    error
                );

            } finally {

                if (bitmap != null && !bitmap.isRecycled()) {
                    bitmap.recycle();
                }
            }
        });
    }
}

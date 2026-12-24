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

    // دریافت تصویر با کنترل حجم و کیفیت
    private Bitmap fetchBitmap(String source) throws Exception {

        if (source == null || source.trim().isEmpty()) {
            throw new Exception("آدرس تصویر خالی است.");
        }

        URL imageUrl = new URL(source);

        if (!"https".equalsIgnoreCase(imageUrl.getProtocol())) {
            throw new Exception("فقط تصاویر دارای HTTPS مجاز هستند.");
        }

        int sample = 1;

        // مرحله اول: بررسی ابعاد تصویر
        HttpURLConnection firstConnection =
            (HttpURLConnection) imageUrl.openConnection();

        firstConnection.setConnectTimeout(20000);
        firstConnection.setReadTimeout(30000);
        firstConnection.setInstanceFollowRedirects(true);
        firstConnection.setRequestProperty(
            "User-Agent",
            "WALLORA Android"
        );

        try {
            int response = firstConnection.getResponseCode();

            if (response < 200 || response >= 300) {
                throw new Exception("دریافت تصویر ناموفق بود.");
            }

            if (!"https".equalsIgnoreCase(
                firstConnection.getURL().getProtocol()
            )) {
                throw new Exception("اتصال امن نیست.");
            }

            BitmapFactory.Options bounds =
                new BitmapFactory.Options();

            bounds.inJustDecodeBounds = true;

            try (InputStream input =
                     firstConnection.getInputStream()) {

                BitmapFactory.decodeStream(
                    input,
                    null,
                    bounds
                );
            }

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw new Exception("فایل تصویر معتبر نیست.");
            }

            while (
                bounds.outWidth / sample > 4096 ||
                bounds.outHeight / sample > 4096
            ) {
                sample *= 2;
            }

        } finally {
            firstConnection.disconnect();
        }

        // مرحله دوم: دانلود واقعی تصویر
        HttpURLConnection secondConnection =
            (HttpURLConnection) imageUrl.openConnection();

        secondConnection.setConnectTimeout(20000);
        secondConnection.setReadTimeout(30000);
        secondConnection.setInstanceFollowRedirects(true);
        secondConnection.setRequestProperty(
            "User-Agent",
            "WALLORA Android"
        );

        try {
            int response = secondConnection.getResponseCode();

            if (response < 200 || response >= 300) {
                throw new Exception("دانلود تصویر ناموفق بود.");
            }

            if (!"https".equalsIgnoreCase(
                secondConnection.getURL().getProtocol()
            )) {
                throw new Exception("اتصال امن نیست.");
            }

            BitmapFactory.Options options =
                new BitmapFactory.Options();

            options.inSampleSize = sample;

            try (InputStream input =
                     secondConnection.getInputStream()) {

                Bitmap bitmap = BitmapFactory.decodeStream(
                    input,
                    null,
                    options
                );

                if (bitmap == null) {
                    throw new Exception("پردازش تصویر ناموفق بود.");
                }

                return bitmap;
            }

        } finally {
            secondConnection.disconnect();
        }
    }

    // تنظیم والپیپر
    @PluginMethod
    public void setWallpaper(PluginCall call) {

        String source = call.getString("url");
        String target = call.getString("target", "home");

        if (
            target == null ||
            !target.equals("home") &&
            !target.equals("lock") &&
            !target.equals("both")
        ) {
            call.reject("مقصد انتخاب‌شده معتبر نیست.");
            return;
        }

        if (
            Build.VERSION.SDK_INT < 24 &&
            !target.equals("home")
        ) {
            call.reject(
                "تنظیم صفحه قفل به Android 7.0 یا بالاتر نیاز دارد."
            );
            return;
        }

        executor.execute(() -> {

            Bitmap bitmap = null;

            try {
                bitmap = fetchBitmap(source);

                WallpaperManager manager =
                    WallpaperManager.getInstance(getContext());

                int flags;

                if (target.equals("home")) {
                    flags = WallpaperManager.FLAG_SYSTEM;
                } else if (target.equals("lock")) {
                    flags = WallpaperManager.FLAG_LOCK;
                } else {
                    flags =
                        WallpaperManager.FLAG_SYSTEM |
                        WallpaperManager.FLAG_LOCK;
                }

                manager.setBitmap(
                    bitmap,
                    null,
                    true,
                    flags
                );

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

    // بررسی مجوز ذخیره تصویر
    @PluginMethod
    public void saveImage(PluginCall call) {

        if (Build.VERSION.SDK_INT < 29) {

            if (
                getPermissionState("storage") !=
                PermissionState.GRANTED
            ) {
                requestPermissionForAlias(
                    "storage",
                    call,
                    "storagePermissionCallback"
                );

                return;
            }
        }

        saveImageInternal(call);
    }

    // نتیجه درخواست مجوز
    @PermissionCallback
    private void storagePermissionCallback(PluginCall call) {

        if (
            getPermissionState("storage") ==
            PermissionState.GRANTED
        ) {
            saveImageInternal(call);
        } else {
            call.reject(
                "برای ذخیره تصویر باید مجوز دسترسی را تأیید کنید."
            );
        }
    }

    // ذخیره تصویر در گالری
    private void saveImageInternal(PluginCall call) {

        String source = call.getString("url");

        executor.execute(() -> {

            Bitmap bitmap = null;
            Uri imageUri = null;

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

                imageUri = getContext()
                    .getContentResolver()
                    .insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values
                    );

                if (imageUri == null) {
                    throw new Exception(
                        "ساخت فایل در گالری ناموفق بود."
                    );
                }

                try (
                    OutputStream output =
                        getContext()
                            .getContentResolver()
                            .openOutputStream(imageUri)
                ) {

                    if (output == null) {
                        throw new Exception(
                            "دسترسی به گالری ممکن نیست."
                        );
                    }

                    boolean success = bitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        95,
                        output
                    );

                    if (!success) {
                        throw new Exception(
                            "ذخیره تصویر ناموفق بود."
                        );
                    }
                }

                JSObject result = new JSObject();

                result.put("success", true);
                result.put("uri", imageUri.toString());

                call.resolve(result);

            } catch (Exception error) {

                if (imageUri != null) {
                    getContext()
                        .getContentResolver()
                        .delete(imageUri, null, null);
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

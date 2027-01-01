package com.ricecall.app.net;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImageLoader {
    private final LruCache<String, Bitmap> cache;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public ImageLoader() {
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024);
        int cacheSize = Math.max(2048, maxKb / 10);
        cache = new LruCache<String, Bitmap>(cacheSize) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
    }

    public void load(ImageView view, String url, int fallbackResId) {
        if (view == null) return;
        view.setTag(url);
        if (url == null || url.isEmpty() || !url.startsWith("http")) {
            if (fallbackResId != 0) view.setImageResource(fallbackResId);
            return;
        }
        Bitmap cached = cache.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        if (fallbackResId != 0) view.setImageResource(fallbackResId);
        executor.execute(() -> {
            Bitmap bmp = download(url);
            if (bmp != null) {
                cache.put(url, bmp);
                mainHandler.post(() -> {
                    if (url.equals(view.getTag())) {
                        view.setImageBitmap(bmp);
                    }
                });
            }
        });
    }

    private Bitmap download(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setInstanceFollowRedirects(true);
            try (InputStream is = conn.getInputStream()) {
                return BitmapFactory.decodeStream(is);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}

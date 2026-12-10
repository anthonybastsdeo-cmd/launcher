package com.aurora.launcher;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.net.Uri;
import android.util.LruCache;
import android.widget.ImageView;
import android.widget.Toast;

import java.io.IOException;
import java.util.concurrent.Executor;

final class Backdrop {
    private static final String HOME = "backdrop.home";
    private static final String LOCK = "backdrop.lock";
    private final Activity host;
    private final ImageView view;
    private final SharedPreferences prefs;
    private final Executor worker;
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(20 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap bitmap) { return bitmap.getByteCount(); }
    };
    private String displayed;
    private int change;
    private boolean locked;
    private Runnable changed=()->{};

    Backdrop(Activity host, ImageView view, SharedPreferences prefs, Executor worker) {
        this.host = host;
        this.view = view;
        this.prefs = prefs;
        this.worker = worker;
        view.setImageResource(R.drawable.dawn);
    }

    void onChanged(Runnable changed){this.changed=changed;}

    private String source(boolean lock) {
        String custom = prefs.getString(lock ? LOCK : HOME, null);
        if (custom != null) return custom.startsWith("asset:")
                ? "asset:" + WallpaperGallery.canonicalFile(custom.substring(6)) : custom;
        if(!prefs.contains("theme"))return "asset:aurora-boreal.webp";
        int theme = prefs.getInt("theme", 0);
        if (theme == 3) {
            String uri = prefs.getString("photo", "");
            if (!uri.isEmpty()) return "photo:" + uri;
        }
        return "theme:" + theme;
    }

    int themeIndex(boolean lock) {
        String choice = source(lock);
        if (choice.startsWith("photo:")) return 3;
        if (choice.startsWith("asset:")) return 4;
        return prefs.getInt("theme", 0);
    }

    String selectedAsset(boolean lock) {
        String choice = source(lock);
        return choice.startsWith("asset:") ? choice.substring(6) : "";
    }

    void show(boolean lock) {
        locked = lock;
        String choice = source(lock);
        if (choice.equals(displayed)) return;
        displayed = choice;
        if (choice.startsWith("theme:")) {
            view.setColorFilter(null);
            view.setImageResource(R.drawable.dawn);
            int index = prefs.getInt("theme", 0);
            if (index == 1 || index == 2) {
                ColorMatrix tint = new ColorMatrix();
                tint.setSaturation(index == 1 ? .78f : .25f);
                ColorMatrix balance = new ColorMatrix();
                if (index == 1) balance.setScale(.80f, .84f, 1.24f, 1f);
                else balance.setScale(1.02f, 1.06f, 1.15f, 1f);
                tint.postConcat(balance);
                view.setColorFilter(new ColorMatrixColorFilter(tint));
            }
            changed.run();
            invalidateLayers(host.getWindow().getDecorView());
            return;
        }
        Bitmap cached = cache.get(choice);
        if (cached != null) {
            display(cached);
            return;
        }
        fetch(choice, bitmap -> {
            if (!choice.equals(displayed)) return;
            if (bitmap == null) {
                view.clearColorFilter();
                view.setImageResource(R.drawable.dawn);
                changed.run();
                Toast.makeText(host, "Papel de parede indisponível. Escolha outra imagem.", Toast.LENGTH_SHORT).show();
            } else display(bitmap);
        });
    }

    private void display(Bitmap bitmap) {
        view.clearColorFilter();
        view.setImageBitmap(bitmap);
        changed.run();
        invalidateLayers(host.getWindow().getDecorView());
    }

    private void invalidateLayers(android.view.View node) {
        node.invalidate();
        if(node instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)node;
            for(int i=0;i<group.getChildCount();i++)invalidateLayers(group.getChildAt(i));
        }
    }

    void applyTheme(int index) {
        change++;
        prefs.edit().putInt("theme", index).remove(LOCK).remove(HOME).apply();
        displayed = null;
        show(locked);
    }

    void apply(String choice, int scope, Runnable finished) {
        int ticket = ++change;
        fetch(choice, bitmap -> {
            if (ticket != change) return;
            if (bitmap == null) {
                Toast.makeText(host, "Não foi possível abrir a imagem.", Toast.LENGTH_SHORT).show();
                return;
            }
            SharedPreferences.Editor edit = prefs.edit();
            if (scope != 1) edit.putString(HOME, choice);
            if (scope != 0) edit.putString(LOCK, choice);
            edit.apply();
            displayed = null;
            show(locked);
            finished.run();
        });
    }

    private void fetch(String source, java.util.function.Consumer<Bitmap> result) {
        Bitmap hit = cache.get(source);
        if (hit != null) { result.accept(hit); return; }
        int width = Math.max(360, host.getResources().getDisplayMetrics().widthPixels);
        int height = Math.max(640, host.getResources().getDisplayMetrics().heightPixels);
        worker.execute(() -> {
            Bitmap image = null;
            try {
                image = source.startsWith("asset:")
                        ? WallpaperGallery.decode(host, source.substring(6), Math.min(1440, width), Math.min(2400, height))
                        : PhotoWallpaper.load(host.getContentResolver(), Uri.parse(source.substring("photo:".length())));
            } catch (IOException | RuntimeException ignored) { }
            Bitmap loaded = image;
            host.runOnUiThread(() -> {
                if (host.isDestroyed() || host.isFinishing()) return;
                if (loaded != null) cache.put(source, loaded);
                result.accept(loaded);
            });
        });
    }
}

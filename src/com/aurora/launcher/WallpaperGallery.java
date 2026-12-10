package com.aurora.launcher;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

final class WallpaperGallery {
    private static final int DARK = AuraPalette.PANEL;
    private static final int INK = AuraPalette.INK;
    private static final int MUTED = AuraPalette.MUTED;
    private static final int ACCENT = AuraPalette.ACCENT;
    private static final int TINT = 0xff344657;
    private static final String DIRECTORY = "wallpapers/";
    private static final long MAX_PIXELS = 6_000_000L;

    private final Activity activity;
    private final String selected;
    private final Runnable pickPhoto;
    private final Consumer<String> apply;
    private final Dialog dialog;
    private final FrameLayout root;
    private final ExecutorService thumbnails = Executors.newFixedThreadPool(2);
    private final ExecutorService preview = Executors.newSingleThreadExecutor();
    private View collection;

    static void show(Activity activity, String selected, Runnable pickPhoto, Consumer<String> apply) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        new WallpaperGallery(activity, selected, pickPhoto, apply).open();
    }

    static Bitmap decode(Context context, String file, int width, int height) throws IOException {
        if (!imageFile(file)) throw new IOException("Nome de papel de parede inválido");
        return decodeAsset(context.getAssets(), DIRECTORY + canonicalFile(file), width, height);
    }

    // Preferences and backups from 1.27 still refer to the original PNGs.
    static String canonicalFile(String file) {
        return file.endsWith(".png") ? file.substring(0, file.length() - 4) + ".webp" : file;
    }

    private WallpaperGallery(Activity activity, String selected, Runnable pickPhoto,
                             Consumer<String> apply) {
        this.activity = activity;
        this.selected = selected;
        this.pickPhoto = pickPhoto;
        this.apply = apply;
        dialog = new Dialog(activity, android.R.style.Theme_Material_NoActionBar);
        root = new FrameLayout(activity);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xff292027, DARK, DARK}));
    }

    private void open() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setTitle("Papéis de parede");
        dialog.setContentView(root);
        dialog.setOnDismissListener(ignored -> {
            thumbnails.shutdownNow();
            preview.shutdownNow();
        });
        dialog.setOnKeyListener((ignored, code, event) -> {
            if (code != KeyEvent.KEYCODE_BACK || root.getChildAt(0) == collection) return false;
            if (event.getAction() == KeyEvent.ACTION_UP) replaceScreen(collection);
            return true;
        });
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(DARK));
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false);
        }
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets safe = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                root.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            } else {
                root.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        collection = createCollection(loadCatalog(activity.getAssets()));
        replaceScreen(collection);
        dialog.show();
        if (window != null) window.setLayout(-1, -1);
    }

    private View createCollection(List<Wallpaper> wallpapers) {
        LinearLayout panel = panel();
        panel.addView(heading("Papéis de parede", "Coleção disponível offline", "×", "Fechar", dialog::dismiss));
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = column();
        body.setPadding(0, dp(11), 0, dp(8));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView photo = action("Escolher foto da galeria", ACCENT);
        photo.setBackground(Glass.button(activity, 16, TINT, 42));
        photo.setOnClickListener(view -> {
            dialog.dismiss();
            pickPhoto.run();
        });
        add(body, photo, 0);
        if (wallpapers.isEmpty()) {
            add(body, text("A coleção de papéis de parede está indisponível.", 15, MUTED, false), 20);
        }
        int height = Math.max(134, Math.min(226, activity.getResources().getConfiguration().screenWidthDp / 2));
        for (int index = 0; index < wallpapers.size(); index += 2) {
            LinearLayout row = new LinearLayout(activity);
            row.setBaselineAligned(false);
            for (int column = 0; column < 2; column++) {
                int item = index + column;
                View card = item < wallpapers.size() ? card(wallpapers.get(item)) : new View(activity);
                LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, dp(height), 1);
                if (column == 1) cell.leftMargin = dp(10);
                row.addView(card, cell);
            }
            add(body, row, 12);
        }
        return panel;
    }

    private View card(Wallpaper wallpaper) {
        FrameLayout card = new FrameLayout(activity);
        card.setBackground(rounded(0xff262d37, 20));
        card.setClipToOutline(true);
        card.setFocusable(true);
        boolean current = wallpaper.file.equals(selected);
        card.setSelected(current);
        card.setContentDescription(wallpaper.name);
        card.setOnClickListener(view -> showPreview(wallpaper));
        ImageView image = image();
        card.addView(image, new FrameLayout.LayoutParams(-1, -1));
        View fade = new View(activity);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0x000f0a0e, 0xe9161015}));
        card.addView(fade, new FrameLayout.LayoutParams(-1, dp(58), Gravity.BOTTOM));

        TextView label = text(wallpaper.name, 15, INK, true);
        label.setPadding(dp(11), dp(6), dp(11), dp(10));
        label.setMaxLines(2);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(label, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        if (current) {
            TextView check = text("✓", 14, DARK, true);
            check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            check.setGravity(Gravity.CENTER);
            check.setBackground(rounded(ACCENT, 12));
            FrameLayout.LayoutParams size = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.TOP | Gravity.END);
            size.setMargins(dp(7), dp(7), dp(7), 0);
            card.addView(check, size);
        }
        GradientDrawable rim = rounded(0x00000000, 20);
        rim.setStroke(dp(current ? 2 : 1), current ? ACCENT : 0x668e757b);
        card.setForeground(rim);
        thumbnails.execute(() -> loadThumbnail(wallpaper.file, image));
        return card;
    }

    private void loadThumbnail(String file, ImageView view) {
        try {
            Bitmap bitmap;
            try {
                String thumb = file.substring(0, file.lastIndexOf('.')) + ".jpg";
                bitmap = decodeAsset(activity.getAssets(), DIRECTORY + "thumbs/" + thumb, dp(230), dp(270));
            } catch (IOException missing) {
                bitmap = decode(activity, file, dp(230), dp(270));
            }
            Bitmap thumbnail = bitmap;
            activity.runOnUiThread(() -> {
                if (dialog.isShowing()) view.setImageBitmap(thumbnail);
            });
        } catch (IOException unavailable) {
            // The wallpaper name remains visible.
        }
    }

    private void showPreview(Wallpaper wallpaper) {
        LinearLayout panel = panel();
        panel.addView(heading(wallpaper.name, "Prévia do papel de parede", "‹", "Voltar",
                () -> replaceScreen(collection)));
        ImageView photo = image();
        photo.setBackground(rounded(0xff262d37, 24));
        photo.setClipToOutline(true);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, 0, 1);
        size.topMargin = dp(15);
        panel.addView(photo, size);
        TextView confirm = action("Aplicar papel de parede", DARK);
        confirm.setBackground(rounded(ACCENT, 16));
        confirm.setEnabled(false);
        confirm.setAlpha(.55f);
        confirm.setOnClickListener(view -> {
            dialog.dismiss();
            apply.accept(wallpaper.file);
        });
        add(panel, confirm, 12);
        replaceScreen(panel);

        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int height = activity.getResources().getDisplayMetrics().heightPixels;
        preview.execute(() -> {
            try {
                Bitmap bitmap = decode(activity, wallpaper.file, width, height);
                activity.runOnUiThread(() -> {
                    if (!dialog.isShowing() || panel.getParent() != root) return;
                    photo.setImageBitmap(bitmap);
                    confirm.setEnabled(true);
                    confirm.setAlpha(1f);
                });
            } catch (IOException unavailable) {
                activity.runOnUiThread(() -> {
                    if (dialog.isShowing() && panel.getParent() == root) confirm.setText("Prévia indisponível");
                });
            }
        });
    }

    private void replaceScreen(View screen) {
        root.removeAllViews();
        root.addView(screen, new FrameLayout.LayoutParams(-1, -1));
    }

    private View heading(String title, String summary, String glyph, String label, Runnable onBack) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = action(glyph, INK);
        back.setTextSize(28);
        back.setIncludeFontPadding(false);
        back.setPadding(0, 0, 0, dp(3));
        back.setBackground(Glass.button(activity, 16, TINT, 48));
        back.setContentDescription(label);
        back.setOnClickListener(view -> onBack.run());
        row.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout copy = column();
        copy.addView(text(title, 25, INK, true));
        copy.addView(text(summary, 14, MUTED, false));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, -2, 1);
        size.leftMargin = dp(12);
        row.addView(copy, size);
        return row;
    }

    private static List<Wallpaper> loadCatalog(AssetManager assets) {
        try (InputStream stream = assets.open(DIRECTORY + "catalog.json")) {
            ByteArrayOutputStream contents = new ByteArrayOutputStream();
            byte[] chunk = new byte[2048];
            int count;
            while ((count = stream.read(chunk)) != -1) contents.write(chunk, 0, count);
            JSONArray items = new JSONArray(new String(contents.toByteArray(), StandardCharsets.UTF_8));
            List<Wallpaper> wallpapers = new ArrayList<>(items.length());
            for (int index = 0; index < items.length(); index++) {
                JSONObject item = items.optJSONObject(index);
                if (item == null) continue;
                String file = item.optString("file");
                String name = item.optString("name").trim();
                if (imageFile(file) && !name.isEmpty()) wallpapers.add(new Wallpaper(file, name));
            }
            return wallpapers;
        } catch (IOException | JSONException unavailable) {
            return Collections.emptyList();
        }
    }

    private static boolean imageFile(String file) {
        return file != null && file.matches("(?i)[a-z0-9][a-z0-9._-]*\\.(jpg|jpeg|png|webp)");
    }

    private static Bitmap decodeAsset(AssetManager assets, String path, int width, int height)
            throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = assets.open(path)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        int originalWidth = options.outWidth;
        int originalHeight = options.outHeight;
        if (originalWidth < 1 || originalHeight < 1) throw new IOException("Imagem inválida");
        double scale = Math.min(1.0, Math.min(Math.max(1, width) / (double) originalWidth,
                Math.max(1, height) / (double) originalHeight));
        scale = Math.min(scale, Math.sqrt(MAX_PIXELS / ((double) originalWidth * originalHeight)));
        int targetWidth = Math.max(1, (int) (originalWidth * scale));
        int targetHeight = Math.max(1, (int) (originalHeight * scale));
        int sample = 1;
        while (originalWidth / sample / 2 >= targetWidth && originalHeight / sample / 2 >= targetHeight) {
            sample *= 2;
        }
        while ((long) (originalWidth / sample) * (originalHeight / sample) > MAX_PIXELS) sample *= 2;
        options.inJustDecodeBounds = false;
        options.inSampleSize = sample;
        Bitmap decoded;
        try (InputStream stream = assets.open(path)) {
            decoded = BitmapFactory.decodeStream(stream, null, options);
        }
        if (decoded == null) throw new IOException("Imagem inválida");
        if (decoded.getWidth() <= targetWidth && decoded.getHeight() <= targetHeight) return decoded;
        Bitmap scaled = Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true);
        if (scaled != decoded) decoded.recycle();
        return scaled;
    }

    private LinearLayout panel() {
        LinearLayout panel = column();
        panel.setPadding(dp(18), dp(14), dp(18), dp(12));
        return panel;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private ImageView image() {
        ImageView image = new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    private TextView action(String value, int color) {
        TextView action = text(value, 16, color, true);
        action.setGravity(Gravity.CENTER);
        action.setMinHeight(dp(48));
        action.setFocusable(true);
        return action;
    }

    private TextView text(String value, float size, int color, boolean medium) {
        TextView text = new TextView(activity);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return text;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private void add(LinearLayout parent, View child, int gap) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(gap);
        parent.addView(child, size);
    }

    private int dp(float value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private static final class Wallpaper {
        final String file;
        final String name;

        Wallpaper(String file, String name) {
            this.file = file;
            this.name = name;
        }
    }
}

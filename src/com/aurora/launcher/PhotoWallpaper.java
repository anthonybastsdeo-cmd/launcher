package com.aurora.launcher;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.util.Size;

import java.io.IOException;
import java.io.InputStream;

final class PhotoWallpaper {
    private static final int MAX_EDGE = 2400;

    private PhotoWallpaper() {}

    static Bitmap load(ContentResolver resolver, Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri),
                    (decoder, header, source) -> {
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        Size size = header.getSize();
                        int longer = Math.max(size.getWidth(), size.getHeight());
                        if (longer > MAX_EDGE) {
                            float scale = (float) MAX_EDGE / longer;
                            decoder.setTargetSize(Math.max(1, Math.round(size.getWidth() * scale)),
                                    Math.max(1, Math.round(size.getHeight() * scale)));
                        }
                    });
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null;
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > MAX_EDGE) {
            options.inSampleSize *= 2;
        }
        Bitmap bitmap;
        try (InputStream stream = resolver.openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(stream, null, options);
        }
        return bitmap == null ? null : applyOrientation(resolver, uri, bitmap);
    }

    private static Bitmap applyOrientation(ContentResolver resolver, Uri uri, Bitmap bitmap) {
        int orientation;
        try (InputStream stream = resolver.openInputStream(uri)) {
            if (stream == null) return bitmap;
            orientation = new ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException noMetadata) {
            return bitmap;
        }
        Matrix transform = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                transform.setScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                transform.setRotate(180f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                transform.setScale(1f, -1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                transform.setRotate(90f);
                transform.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                transform.setRotate(90f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                transform.setRotate(-90f);
                transform.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                transform.setRotate(-90f);
                break;
            default:
                return bitmap;
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), transform, true);
    }
}

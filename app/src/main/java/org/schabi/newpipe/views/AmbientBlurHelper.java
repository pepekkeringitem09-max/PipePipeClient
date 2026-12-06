package org.schabi.newpipe.views;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.widget.ImageView;

import androidx.annotation.NonNull;

/**
 * Produces a silky-smooth ambient light glow bitmap from a source thumbnail or banner
 * without blocky pixelation across all Android versions.
 */
public final class AmbientBlurHelper {

    private AmbientBlurHelper() {
    }

    public static void applyAmbientGlow(@NonNull final ImageView target,
                                        @NonNull final Bitmap source) {
        if (source.isRecycled() || source.getWidth() <= 0 || source.getHeight() <= 0) {
            return;
        }
        // Downscale moderately (not too tiny) so colors stay smooth without visible pixel blocks
        final int w = 180;
        final int h = Math.max(48, Math.round(180f * source.getHeight() / source.getWidth()));
        final Bitmap scaled = Bitmap.createScaledBitmap(source, w, h, true);
        final Bitmap blurred = fastBoxBlur(scaled, 20);
        if (scaled != blurred && !scaled.isRecycled()) {
            scaled.recycle();
        }
        target.setImageBitmap(blurred);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            target.setRenderEffect(
                    RenderEffect.createBlurEffect(95f, 95f, Shader.TileMode.CLAMP));
        }
    }

    private static Bitmap fastBoxBlur(@NonNull final Bitmap src, final int radius) {
        // Two-pass separable box blur for smooth gradient-like glow on all API levels
        final Bitmap working = src.copy(Bitmap.Config.ARGB_8888, true);
        final int w = working.getWidth();
        final int h = working.getHeight();
        final int[] pixels = new int[w * h];
        final int[] temp = new int[w * h];
        working.getPixels(pixels, 0, w, 0, 0, w, h);

        for (int pass = 0; pass < 3; pass++) {
            blurHorizontal(pixels, temp, w, h, radius);
            blurVertical(temp, pixels, w, h, radius);
        }

        final Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pixels, 0, w, 0, 0, w, h);
        working.recycle();

        // Draw softly onto a slightly larger canvas with bilinear filter for extra smoothness
        final Bitmap smooth = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(smooth);
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(out, 0, 0, paint);
        out.recycle();
        return smooth;
    }

    private static void blurHorizontal(final int[] src, final int[] dst,
                                       final int w, final int h, final int r) {
        final int div = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            final int rowOffset = y * w;
            int rSum = 0;
            int gSum = 0;
            int bSum = 0;
            for (int i = -r; i <= r; i++) {
                final int c = src[rowOffset + clamp(i, 0, w - 1)];
                rSum += (c >> 16) & 0xFF;
                gSum += (c >> 8) & 0xFF;
                bSum += c & 0xFF;
            }
            for (int x = 0; x < w; x++) {
                dst[rowOffset + x] = (0xFF << 24)
                        | ((rSum / div) << 16)
                        | ((gSum / div) << 8)
                        | (bSum / div);
                final int outIdx = rowOffset + clamp(x - r, 0, w - 1);
                final int inIdx = rowOffset + clamp(x + r + 1, 0, w - 1);
                final int cOut = src[outIdx];
                final int cIn = src[inIdx];
                rSum += ((cIn >> 16) & 0xFF) - ((cOut >> 16) & 0xFF);
                gSum += ((cIn >> 8) & 0xFF) - ((cOut >> 8) & 0xFF);
                bSum += (cIn & 0xFF) - (cOut & 0xFF);
            }
        }
    }

    private static void blurVertical(final int[] src, final int[] dst,
                                     final int w, final int h, final int r) {
        final int div = r * 2 + 1;
        for (int x = 0; x < w; x++) {
            int rSum = 0;
            int gSum = 0;
            int bSum = 0;
            for (int i = -r; i <= r; i++) {
                final int c = src[clamp(i, 0, h - 1) * w + x];
                rSum += (c >> 16) & 0xFF;
                gSum += (c >> 8) & 0xFF;
                bSum += c & 0xFF;
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = (0xFF << 24)
                        | ((rSum / div) << 16)
                        | ((gSum / div) << 8)
                        | (bSum / div);
                final int outIdx = clamp(y - r, 0, h - 1) * w + x;
                final int inIdx = clamp(y + r + 1, 0, h - 1) * w + x;
                final int cOut = src[outIdx];
                final int cIn = src[inIdx];
                rSum += ((cIn >> 16) & 0xFF) - ((cOut >> 16) & 0xFF);
                gSum += ((cIn >> 8) & 0xFF) - ((cOut >> 8) & 0xFF);
                bSum += (cIn & 0xFF) - (cOut & 0xFF);
            }
        }
    }

    private static int clamp(final int v, final int min, final int max) {
        return Math.max(min, Math.min(max, v));
    }
}

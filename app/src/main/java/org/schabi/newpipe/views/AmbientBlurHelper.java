package org.schabi.newpipe.views;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Gives an {@link ImageView} a smooth ambient light glow derived from a thumbnail or banner.
 *
 * <p>Only a small grid of average colours is taken from the source and drawn as gradients by
 * {@link AmbientGlowDrawable}. No blurred bitmap is stretched any more, so there are no visible
 * pixels or banding on any Android version (including Android 11, which has no RenderEffect).
 */
public final class AmbientBlurHelper {

    /** Width the source is reduced to before averaging; plenty for a handful of colours. */
    private static final int SAMPLE_WIDTH = 48;

    private AmbientBlurHelper() {
    }

    public static void applyAmbientGlow(@NonNull final ImageView target,
                                        @NonNull final Bitmap source) {
        final int[] colors = sampleColors(source);
        if (colors == null) {
            return;
        }
        final Drawable current = target.getDrawable();
        if (current instanceof AmbientGlowDrawable) {
            ((AmbientGlowDrawable) current).transitionTo(colors);
        } else {
            final AmbientGlowDrawable glow = new AmbientGlowDrawable();
            glow.transitionTo(colors);
            target.setImageDrawable(glow);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // A leftover blur from the previous implementation would smear the gradients
            target.setRenderEffect(null);
        }
    }

    /**
     * One colour per glow cell, row by row. The first row is taken from the bottom of the source,
     * because it is the row that touches the video or banner the glow comes out of.
     */
    @Nullable
    private static int[] sampleColors(@NonNull final Bitmap source) {
        if (source.isRecycled() || source.getWidth() <= 0 || source.getHeight() <= 0) {
            return null;
        }
        Bitmap software = source;
        boolean ownsSoftware = false;
        Bitmap small = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && source.getConfig() == Bitmap.Config.HARDWARE) {
                // Hardware bitmaps cannot be read pixel by pixel
                software = source.copy(Bitmap.Config.ARGB_8888, false);
                ownsSoftware = true;
                if (software == null) {
                    return null;
                }
            }
            final int cols = AmbientGlowDrawable.COLUMNS;
            final int rows = AmbientGlowDrawable.ROWS;
            final int w = SAMPLE_WIDTH;
            final int h = Math.max(rows * 2,
                    Math.round(w * (float) software.getHeight() / software.getWidth()));
            small = Bitmap.createScaledBitmap(software, w, h, true);
            final int[] pixels = new int[w * h];
            small.getPixels(pixels, 0, w, 0, 0, w, h);

            final int[] colors = new int[AmbientGlowDrawable.CELLS];
            for (int row = 0; row < rows; row++) {
                final int sourceRow = rows - 1 - row;
                final int y0 = sourceRow * h / rows;
                final int y1 = Math.max(y0 + 1, (sourceRow + 1) * h / rows);
                for (int col = 0; col < cols; col++) {
                    final int x0 = col * w / cols;
                    final int x1 = Math.max(x0 + 1, (col + 1) * w / cols);
                    colors[row * cols + col] = boost(average(pixels, w, x0, x1, y0, y1));
                }
            }
            return colors;
        } catch (final RuntimeException | OutOfMemoryError e) {
            // The glow is decoration: never let it take the page down
            return null;
        } finally {
            if (small != null && small != software && small != source && !small.isRecycled()) {
                small.recycle();
            }
            if (ownsSoftware && software != null && !software.isRecycled()) {
                software.recycle();
            }
        }
    }

    private static int average(@NonNull final int[] pixels, final int width, final int x0,
                               final int x1, final int y0, final int y1) {
        long r = 0;
        long g = 0;
        long b = 0;
        int count = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                final int c = pixels[y * width + x];
                r += Color.red(c);
                g += Color.green(c);
                b += Color.blue(c);
                count++;
            }
        }
        if (count == 0) {
            return Color.BLACK;
        }
        return Color.rgb((int) (r / count), (int) (g / count), (int) (b / count));
    }

    /** Makes the glow livelier than the plain average, without turning dark videos neon. */
    private static int boost(final int color) {
        final float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[1] = Math.min(1f, hsv[1] * 1.35f);
        hsv[2] = Math.max(0.2f, Math.min(1f, hsv[2] * 1.15f));
        return Color.HSVToColor(hsv);
    }
}

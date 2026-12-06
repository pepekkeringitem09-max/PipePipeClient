package org.schabi.newpipe.views;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Arrays;

/**
 * Soft "ambient light" made of a small grid of coloured radial gradients.
 *
 * <p>The old glow was a tiny blurred bitmap stretched to the screen size, which shows blocks and
 * banding on devices without {@code RenderEffect} (everything below Android 12). Gradients are
 * rendered by the GPU at the real resolution, so the glow is smooth on every Android version, uses
 * no bitmap memory and can cross-fade when the colours change.
 */
public final class AmbientGlowDrawable extends Drawable {

    public static final int COLUMNS = 4;
    public static final int ROWS = 2;
    public static final int CELLS = COLUMNS * ROWS;

    private static final long FADE_MS = 400L;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);

    @Nullable private int[] currentColors;
    @Nullable private int[] previousColors;
    @Nullable private RadialGradient[] currentShaders;
    @Nullable private RadialGradient[] previousShaders;
    private float progress = 1f;
    private int alpha = 255;

    public AmbientGlowDrawable() {
        animator.setDuration(FADE_MS);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            if (progress >= 1f) {
                previousColors = null;
                previousShaders = null;
            }
            invalidateSelf();
        });
    }

    /**
     * Shows {@code colors} (one opaque colour per cell, row by row). Cross-fades from what is
     * shown now, or fades in when nothing was shown yet. Does nothing if nothing changed.
     */
    public void transitionTo(@NonNull final int[] colors) {
        if (colors.length != CELLS || Arrays.equals(colors, currentColors)) {
            return;
        }
        animator.cancel();
        previousColors = currentColors;
        previousShaders = currentShaders;
        currentColors = Arrays.copyOf(colors, colors.length);
        currentShaders = buildShaders(currentColors, getBounds());
        progress = 0f;
        animator.start();
    }

    @Nullable
    private static RadialGradient[] buildShaders(@Nullable final int[] colors,
                                                 @NonNull final Rect bounds) {
        if (colors == null || bounds.width() <= 0 || bounds.height() <= 0) {
            return null;
        }
        final float w = bounds.width();
        final float h = bounds.height();
        final float radius = Math.max(w / (COLUMNS - 1), h / ROWS) * 1.1f;
        final RadialGradient[] shaders = new RadialGradient[CELLS];
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                // Centres on the left and right edge too, so the sides are not darker
                final float cx = bounds.left + w * col / (COLUMNS - 1);
                final float cy = bounds.top + h * (0.25f + 0.5f * row);
                final int c = colors[row * COLUMNS + col];
                shaders[row * COLUMNS + col] = new RadialGradient(cx, cy, radius,
                        new int[]{withAlpha(c, 0.95f), withAlpha(c, 0.42f), withAlpha(c, 0f)},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            }
        }
        return shaders;
    }

    private static int withAlpha(final int color, final float a) {
        return Color.argb(Math.round(255 * a), Color.red(color), Color.green(color),
                Color.blue(color));
    }

    @Override
    protected void onBoundsChange(@NonNull final Rect bounds) {
        super.onBoundsChange(bounds);
        currentShaders = buildShaders(currentColors, bounds);
        previousShaders = buildShaders(previousColors, bounds);
    }

    @Override
    public void draw(@NonNull final Canvas canvas) {
        final Rect bounds = getBounds();
        if (previousShaders != null) {
            drawSet(canvas, bounds, previousShaders, 1f);
        }
        if (currentShaders != null) {
            drawSet(canvas, bounds, currentShaders, progress);
        }
    }

    private void drawSet(@NonNull final Canvas canvas, @NonNull final Rect bounds,
                         @NonNull final RadialGradient[] shaders, final float factor) {
        paint.setAlpha(Math.round(alpha * factor));
        for (final RadialGradient shader : shaders) {
            paint.setShader(shader);
            canvas.drawRect(bounds, paint);
        }
        paint.setShader(null);
    }

    @Override
    public void setAlpha(final int newAlpha) {
        if (alpha != newAlpha) {
            alpha = newAlpha;
            invalidateSelf();
        }
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public void setColorFilter(@Nullable final ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

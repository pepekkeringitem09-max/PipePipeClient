package org.schabi.newpipe.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * A "liquid glass" capsule drawn entirely with gradients, so it looks the same from Android 5 up
 * (a real backdrop blur needs {@code RenderEffect}, which only exists from Android 12).
 *
 * <p>Layers, bottom to top: translucent tinted body, soft specular sheen on the upper half,
 * a vertical rim light (bright on the top and bottom edge like a lens) and a hairline outer edge.
 *
 * <p>{@link Style#CONTAINER} is the glass bar that holds the items, {@link Style#INDICATOR} is the
 * smaller glossy pill that marks the selected item. The drawable ignores tinting on purpose:
 * {@code TabLayout} tints its indicator with the accent colour, which would flatten the glass.
 */
public final class LiquidGlassDrawable extends Drawable {

    public enum Style {
        CONTAINER,
        INDICATOR
    }

    private final float density;
    private final boolean light;
    private final Style style;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint hairPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF bodyRect = new RectF();
    private final RectF sheenRect = new RectF();
    private final RectF rimRect = new RectF();
    private float bodyRadius;
    private float sheenRadius;
    private float rimRadius;
    private int alpha = 255;

    public LiquidGlassDrawable(@NonNull final Context context, final boolean light,
                               @NonNull final Style style) {
        this.density = context.getResources().getDisplayMetrics().density;
        this.light = light;
        this.style = style;

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(dp(1f));
        hairPaint.setStyle(Paint.Style.STROKE);
        hairPaint.setStrokeWidth(dp(0.75f));
    }

    private float dp(final float value) {
        return value * density;
    }

    @Override
    protected void onBoundsChange(@NonNull final Rect bounds) {
        super.onBoundsChange(bounds);
        rebuild(bounds);
    }

    private void rebuild(@NonNull final Rect bounds) {
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        // The indicator floats inside the container, so it keeps a small gap to it
        final float inset = style == Style.INDICATOR ? dp(3f) : dp(0.5f);
        bodyRect.set(bounds.left + inset, bounds.top + inset,
                bounds.right - inset, bounds.bottom - inset);
        if (bodyRect.width() <= 0 || bodyRect.height() <= 0) {
            return;
        }
        final float h = bodyRect.height();
        bodyRadius = h / 2f;

        // Body: a translucent tint, a bit denser at the bottom for depth
        fillPaint.setShader(new LinearGradient(0f, bodyRect.top, 0f, bodyRect.bottom,
                bodyColors(), null, Shader.TileMode.CLAMP));

        // Sheen: the same capsule, bright at the top and gone by the middle
        final float sheenInset = dp(1.5f);
        sheenRect.set(bodyRect.left + sheenInset, bodyRect.top + sheenInset,
                bodyRect.right - sheenInset, bodyRect.bottom - sheenInset);
        sheenRadius = Math.max(0f, bodyRadius - sheenInset);
        sheenPaint.setShader(new LinearGradient(0f, sheenRect.top, 0f, sheenRect.bottom,
                sheenColors(), new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));

        // Rim light: bright on the top edge, faint in the middle, medium on the bottom edge
        final float rimInset = dp(0.75f);
        rimRect.set(bodyRect.left + rimInset, bodyRect.top + rimInset,
                bodyRect.right - rimInset, bodyRect.bottom - rimInset);
        rimRadius = Math.max(0f, bodyRadius - rimInset);
        rimPaint.setShader(new LinearGradient(0f, rimRect.top, 0f, rimRect.bottom,
                rimColors(), new float[]{0f, 0.45f, 0.62f, 1f}, Shader.TileMode.CLAMP));

        hairPaint.setColor(hairColor());
    }

    @NonNull
    private int[] bodyColors() {
        if (style == Style.INDICATOR) {
            return light
                    // dark glossy pill on a light bar
                    ? new int[]{0xF22A2A2E, 0xF0141416}
                    // lighter glass pill on a dark bar
                    : new int[]{0x66FFFFFF, 0x3DFFFFFF};
        }
        return light
                ? new int[]{0xB8F6F6F9, 0xA6ECECF1, 0xBDF4F4F8}
                : new int[]{0x7A2C2C31, 0x6E1E1E22, 0x80292A2F};
    }

    @NonNull
    private int[] sheenColors() {
        if (style == Style.INDICATOR) {
            return light
                    ? new int[]{0x38FFFFFF, 0x0DFFFFFF, 0x00FFFFFF}
                    : new int[]{0x66FFFFFF, 0x14FFFFFF, 0x00FFFFFF};
        }
        return light
                ? new int[]{0xB3FFFFFF, 0x33FFFFFF, 0x00FFFFFF}
                : new int[]{0x38FFFFFF, 0x0DFFFFFF, 0x00FFFFFF};
    }

    @NonNull
    private int[] rimColors() {
        if (style == Style.INDICATOR) {
            return light
                    ? new int[]{0x66FFFFFF, 0x14FFFFFF, 0x14FFFFFF, 0x40FFFFFF}
                    : new int[]{0xCCFFFFFF, 0x29FFFFFF, 0x29FFFFFF, 0x99FFFFFF};
        }
        return light
                ? new int[]{0xF2FFFFFF, 0x66FFFFFF, 0x66FFFFFF, 0xCCFFFFFF}
                : new int[]{0x99FFFFFF, 0x1FFFFFFF, 0x1FFFFFFF, 0x66FFFFFF};
    }

    private int hairColor() {
        if (style == Style.INDICATOR) {
            return light ? 0x33000000 : 0x1F000000;
        }
        return light ? 0x1F000000 : 0x40000000;
    }

    @Override
    public void draw(@NonNull final Canvas canvas) {
        if (bodyRect.isEmpty()) {
            return;
        }
        fillPaint.setAlpha(alpha);
        sheenPaint.setAlpha(alpha);
        rimPaint.setAlpha(alpha);
        hairPaint.setAlpha(alpha);

        canvas.drawRoundRect(bodyRect, bodyRadius, bodyRadius, fillPaint);
        canvas.drawRoundRect(sheenRect, sheenRadius, sheenRadius, sheenPaint);
        canvas.drawRoundRect(rimRect, rimRadius, rimRadius, rimPaint);
        canvas.drawRoundRect(bodyRect, bodyRadius, bodyRadius, hairPaint);
    }

    /** Lets {@code clipToOutline} cut the content of the view to the capsule. */
    @Override
    public void getOutline(@NonNull final Outline outline) {
        final Rect b = getBounds();
        if (b.isEmpty()) {
            outline.setEmpty();
            return;
        }
        outline.setRoundRect(b, b.height() / 2f);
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

    /** Ignored: the glass has its own colours, see the class comment. */
    @Override
    public void setColorFilter(@Nullable final ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

package org.schabi.newpipe.views;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import org.schabi.newpipe.util.ThemeHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Modern floating pill-shaped bottom navigation bar with a smooth sliding indicator.
 */
public class FloatingBottomNavView extends FrameLayout {

    public static final class TabItem {
        @DrawableRes
        public final int iconRes;
        @NonNull
        public final String title;

        public TabItem(@DrawableRes final int iconRes, @NonNull final String title) {
            this.iconRes = iconRes;
            this.title = title;
        }
    }

    public interface OnTabSelectedListener {
        void onTabSelected(int position);

        void onTabReselected(int position);
    }

    private final LinearLayout itemsContainer;
    private final Paint indicatorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF indicatorRect = new RectF();

    private final List<TabItem> tabItems = new ArrayList<>();
    private final List<ImageView> iconViews = new ArrayList<>();
    private final List<TextView> labelViews = new ArrayList<>();

    private OnTabSelectedListener listener;
    private ValueAnimator indicatorAnimator;

    private int selectedIndex = 0;
    private float indicatorPosition = 0f;

    private int activeColor;
    private int inactiveColor;
    private int indicatorColor;

    private final int containerPaddingPx;
    private final int iconSizePx;

    public FloatingBottomNavView(@NonNull final Context context) {
        this(context, null);
    }

    public FloatingBottomNavView(@NonNull final Context context,
                                 @Nullable final AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public FloatingBottomNavView(@NonNull final Context context,
                                 @Nullable final AttributeSet attrs,
                                 final int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        containerPaddingPx = dpToPx(5);
        iconSizePx = dpToPx(22);

        setWillNotDraw(false);
        setClipToPadding(false);
        setPadding(containerPaddingPx, containerPaddingPx, containerPaddingPx, containerPaddingPx);

        itemsContainer = new LinearLayout(context);
        itemsContainer.setOrientation(LinearLayout.HORIZONTAL);
        itemsContainer.setGravity(Gravity.CENTER_VERTICAL);
        itemsContainer.setLayoutParams(new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        addView(itemsContainer);

        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(final View view, final Outline outline) {
                final float radius = view.getHeight() / 2f;
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        setClipToOutline(true);
        setElevation(dpToPx(10));

        applyTheme();
    }

    public void applyTheme() {
        final Context context = getContext();
        final boolean isLight = ThemeHelper.isLightThemeSelected(context);
        final int accent = ThemeHelper.resolveColorFromAttr(context, android.R.attr.colorAccent);

        activeColor = accent;
        inactiveColor = isLight ? Color.parseColor("#991C1C1E") : Color.parseColor("#A6FFFFFF");
        indicatorColor = isLight
                ? ColorUtils.setAlphaComponent(accent, 28)
                : Color.parseColor("#24FFFFFF");

        indicatorPaint.setColor(indicatorColor);

        final GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setCornerRadius(dpToPx(32));
        if (isLight) {
            pillBg.setColor(Color.parseColor("#ECF7F7FA"));
            pillBg.setStroke(dpToPx(1), Color.parseColor("#1F000000"));
        } else {
            pillBg.setColor(Color.parseColor("#E61C1C20"));
            pillBg.setStroke(dpToPx(1), Color.parseColor("#26FFFFFF"));
        }
        setBackground(pillBg);
        updateTabStates(false);
        invalidate();
    }

    public void setOnTabSelectedListener(@Nullable final OnTabSelectedListener listener) {
        this.listener = listener;
    }

    public void setTabs(@NonNull final List<TabItem> items) {
        tabItems.clear();
        tabItems.addAll(items);
        itemsContainer.removeAllViews();
        iconViews.clear();
        labelViews.clear();

        if (tabItems.size() <= 1) {
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);

        for (int i = 0; i < tabItems.size(); i++) {
            final int position = i;
            final TabItem item = tabItems.get(i);
            final View tabView = createTabItemView(item, position);
            itemsContainer.addView(tabView);
        }

        if (selectedIndex >= tabItems.size()) {
            selectedIndex = 0;
            indicatorPosition = 0f;
        }
        updateTabStates(false);
        invalidate();
    }

    @SuppressLint("ClickableViewAccessibility")
    private View createTabItemView(@NonNull final TabItem item, final int position) {
        final Context context = getContext();

        final LinearLayout tabLayout = new LinearLayout(context);
        tabLayout.setOrientation(LinearLayout.VERTICAL);
        tabLayout.setGravity(Gravity.CENTER);
        tabLayout.setClickable(true);
        tabLayout.setFocusable(true);
        tabLayout.setContentDescription(item.title);
        tabLayout.setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4));

        final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        tabLayout.setLayoutParams(params);

        final ImageView iconView = new ImageView(context);
        iconView.setImageResource(item.iconRes);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        final LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                iconSizePx, iconSizePx);
        iconView.setLayoutParams(iconParams);

        final TextView labelView = new TextView(context);
        labelView.setText(item.title);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        labelView.setMaxLines(1);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        labelView.setGravity(Gravity.CENTER);
        final LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dpToPx(2);
        labelView.setLayoutParams(labelParams);

        tabLayout.addView(iconView);
        tabLayout.addView(labelView);

        iconViews.add(iconView);
        labelViews.add(labelView);

        tabLayout.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                            .setInterpolator(new OvershootInterpolator(1.2f)).start();
                    break;
            }
            return false;
        });

        tabLayout.setOnClickListener(v -> {
            if (position == selectedIndex) {
                if (listener != null) {
                    listener.onTabReselected(position);
                }
            } else {
                setSelectedIndex(position, true);
                if (listener != null) {
                    listener.onTabSelected(position);
                }
            }
        });

        return tabLayout;
    }

    public void setSelectedIndex(final int index, final boolean animate) {
        if (index < 0 || index >= tabItems.size()) {
            return;
        }
        selectedIndex = index;
        updateTabStates(animate);
        animateIndicatorTo(index, animate);
    }

    public void onPageScrolled(final int position, final float positionOffset) {
        if (tabItems.isEmpty()) {
            return;
        }
        if (indicatorAnimator != null && indicatorAnimator.isRunning()) {
            indicatorAnimator.cancel();
        }
        indicatorPosition = Math.max(0f,
                Math.min(tabItems.size() - 1, position + positionOffset));
        invalidate();
    }

    private void animateIndicatorTo(final int targetIndex, final boolean animate) {
        if (indicatorAnimator != null) {
            indicatorAnimator.cancel();
        }
        if (!animate) {
            indicatorPosition = targetIndex;
            invalidate();
            return;
        }
        indicatorAnimator = ValueAnimator.ofFloat(indicatorPosition, targetIndex);
        indicatorAnimator.setDuration(260);
        indicatorAnimator.setInterpolator(new FastOutSlowInInterpolator());
        indicatorAnimator.addUpdateListener(animation -> {
            indicatorPosition = (float) animation.getAnimatedValue();
            invalidate();
        });
        indicatorAnimator.start();
    }

    private void updateTabStates(final boolean animate) {
        for (int i = 0; i < iconViews.size(); i++) {
            final boolean isSelected = i == selectedIndex;
            final ImageView icon = iconViews.get(i);
            final TextView label = labelViews.get(i);

            final int color = isSelected ? activeColor : inactiveColor;
            icon.setImageTintList(ColorStateList.valueOf(color));
            label.setTextColor(color);
            label.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);

            final float targetScale = isSelected ? 1.10f : 1.0f;
            if (animate) {
                icon.animate()
                        .scaleX(targetScale)
                        .scaleY(targetScale)
                        .setDuration(220)
                        .setInterpolator(new OvershootInterpolator(1.5f))
                        .start();
            } else {
                icon.setScaleX(targetScale);
                icon.setScaleY(targetScale);
            }
        }
    }

    @Override
    protected void dispatchDraw(@NonNull final Canvas canvas) {
        final int count = tabItems.size();
        if (count > 1 && getWidth() > 0 && getHeight() > 0) {
            final float availableWidth = getWidth() - (containerPaddingPx * 2f);
            final float tabWidth = availableWidth / count;
            final float left = containerPaddingPx + (indicatorPosition * tabWidth);
            final float top = containerPaddingPx;
            final float right = left + tabWidth;
            final float bottom = getHeight() - containerPaddingPx;
            final float radius = (bottom - top) / 2f;

            indicatorRect.set(left, top, right, bottom);
            canvas.drawRoundRect(indicatorRect, radius, radius, indicatorPaint);
        }
        super.dispatchDraw(canvas);
    }

    private int dpToPx(final int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics()));
    }
}

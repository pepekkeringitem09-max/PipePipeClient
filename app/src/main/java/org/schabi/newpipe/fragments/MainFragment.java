package org.schabi.newpipe.fragments;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentStatePagerAdapterMenuWorkaround;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import org.schabi.newpipe.BaseFragment;
import org.schabi.newpipe.R;
import org.schabi.newpipe.databinding.FragmentMainBinding;
import org.schabi.newpipe.error.ErrorUtil;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.fragments.list.search.SearchFragment;
import org.schabi.newpipe.settings.tabs.Tab;
import org.schabi.newpipe.settings.tabs.TabsManager;
import org.schabi.newpipe.util.NavigationHelper;
import org.schabi.newpipe.util.ServiceHelper;
import org.schabi.newpipe.util.ThemeHelper;
import org.schabi.newpipe.views.FloatingBottomNavView;

import java.util.ArrayList;
import java.util.List;

public class MainFragment extends BaseFragment
        implements FloatingBottomNavView.OnTabSelectedListener, BackPressable {
    private FragmentMainBinding binding;
    private SelectedTabsPagerAdapter pagerAdapter;
    private boolean closeToolbarFilterOnIdle = false;

    private final List<Tab> tabsList = new ArrayList<>();
    private TabsManager tabsManager;

    private boolean hasTabsChanged = false;

    /*//////////////////////////////////////////////////////////////////////////
    // Fragment's LifeCycle
    //////////////////////////////////////////////////////////////////////////*/

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
        getChildFragmentManager().registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentViewCreated(@NonNull final FragmentManager fm,
                                                      @NonNull final Fragment f,
                                                      @NonNull final View v,
                                                      @Nullable final Bundle savedInstanceState) {
                        applyScrollPaddingToRecyclerViews(v);
                    }
                }, true);
        tabsManager = TabsManager.getManager(activity);
        tabsManager.setSavedTabsListener(() -> {
            if (DEBUG) {
                Log.d(TAG, "TabsManager.SavedTabsChangeListener: "
                        + "onTabsChanged called, isResumed = " + isResumed());
            }
            if (isResumed()) {
                setupTabs();
            } else {
                hasTabsChanged = true;
            }
        });
    }

    @Override
    public View onCreateView(@NonNull final LayoutInflater inflater,
                             @Nullable final ViewGroup container,
                             @Nullable final Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_main, container, false);
    }

    @Override
    protected void initViews(final View rootView, final Bundle savedInstanceState) {
        super.initViews(rootView, savedInstanceState);

        binding = FragmentMainBinding.bind(rootView);

        binding.floatingBottomNav.setOnTabSelectedListener(this);
        binding.pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override
            public void onPageScrolled(final int position, final float positionOffset,
                                       final int positionOffsetPixels) {
                if (binding != null) {
                    binding.floatingBottomNav.onPageScrolled(position, positionOffset);
                }
            }

            @Override
            public void onPageSelected(final int position) {
                if (binding != null) {
                    binding.floatingBottomNav.setSelectedIndex(position, true);
                    closeToolbarFilterOnIdle = true;
                    updateTitleForTab(position);
                }
            }

            @Override
            public void onPageScrollStateChanged(final int state) {
                if (state == ViewPager.SCROLL_STATE_IDLE && closeToolbarFilterOnIdle) {
                    closeToolbarFilterOnIdle = false;
                    closeToolbarFilterIfOpen();
                }
            }
        });

        setupFloatingSearchButton();
        applyBottomBarWindowInsets();
        setupTabs();
    }

    @Override
    public void onResume() {
        super.onResume();

        if (hasTabsChanged) {
            setupTabs();
        }

        if (binding != null) {
            binding.floatingBottomNav.applyTheme();
            styleFloatingSearchButton();
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        tabsManager.unsetSavedTabsListener();
        if (binding != null) {
            binding.pager.setAdapter(null);
            binding = null;
        }
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Floating Search & Insets
    //////////////////////////////////////////////////////////////////////////*/

    @SuppressLint("ClickableViewAccessibility")
    private void setupFloatingSearchButton() {
        binding.floatingSearchBtn.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(final View view, final Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        binding.floatingSearchBtn.setClipToOutline(true);

        styleFloatingSearchButton();

        binding.floatingSearchBtn.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.90f).scaleY(0.90f).setDuration(80).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(150)
                            .setInterpolator(new OvershootInterpolator(1.4f)).start();
                    break;
            }
            return false;
        });

        binding.floatingSearchBtn.setOnClickListener(v -> openSearch());
    }

    private void styleFloatingSearchButton() {
        final Context context = requireContext();
        final boolean isLight = ThemeHelper.isLightThemeSelected(context);
        final int strokePx = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 1, getResources().getDisplayMetrics()));

        final GradientDrawable circleBg = new GradientDrawable();
        circleBg.setShape(GradientDrawable.OVAL);
        if (isLight) {
            circleBg.setColor(Color.parseColor("#ECF7F7FA"));
            circleBg.setStroke(strokePx, Color.parseColor("#1F000000"));
            binding.floatingSearchIcon.setImageTintList(
                    ColorStateList.valueOf(Color.parseColor("#FF1C1C1E")));
        } else {
            circleBg.setColor(Color.parseColor("#E61C1C20"));
            circleBg.setStroke(strokePx, Color.parseColor("#26FFFFFF"));
            binding.floatingSearchIcon.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        }
        binding.floatingSearchBtn.setBackground(circleBg);
    }

    private void applyBottomBarWindowInsets() {
        final int baseHorizontalPx = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 14, getResources().getDisplayMetrics()));
        final int baseBottomPx = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 14, getResources().getDisplayMetrics()));

        ViewCompat.setOnApplyWindowInsetsListener(
                binding.floatingBottomBarContainer,
                (v, windowInsets) -> {
                    final Insets navInsets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.navigationBars());
                    v.setPadding(
                            baseHorizontalPx,
                            0,
                            baseHorizontalPx,
                            baseBottomPx + navInsets.bottom);
                    return windowInsets;
                });
        ViewCompat.requestApplyInsets(binding.floatingBottomBarContainer);
    }

    private void openSearch() {
        try {
            final int selectedServiceId = ServiceHelper.getSelectedServiceId(activity);
            NavigationHelper.openSearchFragment(getFM(),
                    SearchFragment.getPersistedSearchServiceId(activity, selectedServiceId),
                    "");
        } catch (final Exception e) {
            ErrorUtil.showUiErrorSnackbar(this, "Opening search fragment", e);
        }
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Menu
    //////////////////////////////////////////////////////////////////////////*/

    @Override
    public void onCreateOptionsMenu(@NonNull final Menu menu,
                                    @NonNull final MenuInflater inflater) {
        super.onCreateOptionsMenu(menu, inflater);
        if (DEBUG) {
            Log.d(TAG, "onCreateOptionsMenu() called with: "
                    + "menu = [" + menu + "], inflater = [" + inflater + "]");
        }
        inflater.inflate(R.menu.menu_main_fragment, menu);

        final ActionBar supportActionBar = activity.getSupportActionBar();
        if (supportActionBar != null) {
            supportActionBar.setDisplayHomeAsUpEnabled(false);
        }
    }

    @Override
    public boolean onOptionsItemSelected(final MenuItem item) {
        if (item.getItemId() == R.id.action_search) {
            openSearch();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Tabs
    //////////////////////////////////////////////////////////////////////////*/

    private void setupTabs() {
        tabsList.clear();
        tabsList.addAll(tabsManager.getTabs());

        if (pagerAdapter == null || !pagerAdapter.sameTabs(tabsList)) {
            pagerAdapter = new SelectedTabsPagerAdapter(requireContext(),
                    getChildFragmentManager(), tabsList);
        }

        binding.pager.setAdapter(null);
        binding.pager.setOffscreenPageLimit(tabsList.size());
        binding.pager.setAdapter(pagerAdapter);

        final List<FloatingBottomNavView.TabItem> navItems = new ArrayList<>();
        for (final Tab tab : tabsList) {
            navItems.add(new FloatingBottomNavView.TabItem(
                    tab.getTabIconRes(requireContext()),
                    tab.getTabName(requireContext())));
        }
        binding.floatingBottomNav.setTabs(navItems);

        final int currentItem = binding.pager.getCurrentItem();
        binding.floatingBottomNav.setSelectedIndex(currentItem, false);
        if (!tabsList.isEmpty()) {
            updateTitleForTab(currentItem);
        }

        hasTabsChanged = false;
    }

    private void updateTitleForTab(final int tabPosition) {
        if (tabPosition >= 0 && tabPosition < tabsList.size()) {
            setTitle(tabsList.get(tabPosition).getTabName(requireContext()));
        }
    }

    @Override
    public void onTabSelected(final int position) {
        if (binding != null && position >= 0 && position < tabsList.size()) {
            binding.pager.setCurrentItem(position, true);
        }
    }

    @Override
    public void onTabReselected(final int position) {
        updateTitleForTab(position);
    }

    private void closeToolbarFilterIfOpen() {
        if (activity == null || activity.getSupportActionBar() == null
                || activity.getSupportActionBar().getCustomView() == null) {
            return;
        }
        for (final Fragment child : getChildFragmentManager().getFragments()) {
            if (child instanceof BackPressable) {
                ((BackPressable) child).onBackPressed();
            }
        }
    }

    @Override
    public boolean onBackPressed() {
        // delegate to the currently shown tab
        for (final Fragment child : getChildFragmentManager().getFragments()) {
            if (child instanceof BackPressable && child.isResumed()
                    && ((BackPressable) child).onBackPressed()) {
                return true;
            }
        }
        return false;
    }

    private static final class SelectedTabsPagerAdapter
            extends FragmentStatePagerAdapterMenuWorkaround {
        private final Context context;
        private final List<Tab> internalTabsList;

        private SelectedTabsPagerAdapter(final Context context,
                                         final FragmentManager fragmentManager,
                                         final List<Tab> tabsList) {
            super(fragmentManager, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT);
            this.context = context;
            this.internalTabsList = new ArrayList<>(tabsList);
        }

        @NonNull
        @Override
        public Fragment getItem(final int position) {
            final Tab tab = internalTabsList.get(position);

            final Fragment fragment;
            try {
                fragment = tab.getFragment(context);
            } catch (final ExtractionException e) {
                ErrorUtil.showUiErrorSnackbar(context, "Getting fragment item", e);
                return new BlankFragment();
            }

            if (fragment instanceof BaseFragment) {
                ((BaseFragment) fragment).useAsFrontPage(true);
            }

            return fragment;
        }

        @Override
        public int getItemPosition(@NonNull final Object object) {
            // Causes adapter to reload all Fragments when
            // notifyDataSetChanged is called
            return POSITION_NONE;
        }

        @Override
        public int getCount() {
            return internalTabsList.size();
        }

        public boolean sameTabs(final List<Tab> tabsToCompare) {
            return internalTabsList.equals(tabsToCompare);
        }
    }

    private void applyScrollPaddingToRecyclerViews(@NonNull final View root) {
        if (root instanceof RecyclerView) {
            final RecyclerView rv = (RecyclerView) root;
            if (rv.getTag(R.id.floating_bottom_nav) == null) {
                rv.setTag(R.id.floating_bottom_nav, Boolean.TRUE);
                final TypedValue tv = new TypedValue();
                int topPad = Math.round(TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP, 56, getResources().getDisplayMetrics()));
                if (requireContext().getTheme().resolveAttribute(
                        android.R.attr.actionBarSize, tv, true)) {
                    topPad = TypedValue.complexToDimensionPixelSize(
                            tv.data, getResources().getDisplayMetrics());
                }
                final int bottomPad = Math.round(TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP, 88, getResources().getDisplayMetrics()));
                rv.setClipToPadding(false);
                rv.setPadding(
                        rv.getPaddingLeft(),
                        rv.getPaddingTop() + topPad,
                        rv.getPaddingRight(),
                        rv.getPaddingBottom() + bottomPad);
            }
        } else if (root instanceof ViewGroup) {
            final ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyScrollPaddingToRecyclerViews(group.getChildAt(i));
            }
        }
    }
}

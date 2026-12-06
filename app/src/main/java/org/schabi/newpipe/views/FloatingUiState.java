package org.schabi.newpipe.views;

import androidx.annotation.Nullable;

import java.lang.ref.WeakReference;

/**
 * Coordinates smooth position & collapse animations between MainFragment's floating bottom bar,
 * MainActivity's navigation stack, and MiniPlayerSheetController.
 */
public final class FloatingUiState {

    public interface Listener {
        void onFloatingUiStateChanged(boolean mainVisible, boolean bottomNavCollapsed);
    }

    private static boolean mainScreenVisible = true;
    private static boolean bottomNavCollapsed = false;
    private static WeakReference<Listener> listenerRef = new WeakReference<>(null);

    private FloatingUiState() {
    }

    /**
     * The listener is only weakly referenced (to never leak a fragment), so the caller MUST keep
     * its own strong reference to it for as long as it wants to be notified, and call
     * {@link #clearListener(Listener)} when done. An inline lambda would be garbage collected
     * and the notifications would silently stop.
     */
    public static void setListener(@Nullable final Listener listener) {
        listenerRef = new WeakReference<>(listener);
        if (listener != null) {
            listener.onFloatingUiStateChanged(mainScreenVisible, bottomNavCollapsed);
        }
    }

    /**
     * Unregisters {@code listener}, but only if it is still the registered one, so a stale owner
     * releasing late can never remove the listener of a newer owner.
     */
    public static void clearListener(@Nullable final Listener listener) {
        if (listener != null && listenerRef.get() == listener) {
            listenerRef = new WeakReference<>(null);
        }
    }

    public static void setMainScreenVisible(final boolean visible) {
        if (mainScreenVisible == visible) {
            return;
        }
        mainScreenVisible = visible;
        notifyListener();
    }

    public static void setBottomNavCollapsed(final boolean collapsed) {
        if (bottomNavCollapsed == collapsed) {
            return;
        }
        bottomNavCollapsed = collapsed;
        notifyListener();
    }

    public static boolean isMainScreenVisible() {
        return mainScreenVisible;
    }

    public static boolean isBottomNavCollapsed() {
        return bottomNavCollapsed;
    }

    private static void notifyListener() {
        final Listener l = listenerRef.get();
        if (l != null) {
            l.onFloatingUiStateChanged(mainScreenVisible, bottomNavCollapsed);
        }
    }
}

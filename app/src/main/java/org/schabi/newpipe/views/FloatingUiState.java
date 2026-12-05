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

    public static void setListener(@Nullable final Listener listener) {
        listenerRef = new WeakReference<>(listener);
        if (listener != null) {
            listener.onFloatingUiStateChanged(mainScreenVisible, bottomNavCollapsed);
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

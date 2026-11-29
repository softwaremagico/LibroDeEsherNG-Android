package com.softwaremagico.librodeesher.android;

import android.app.UiAutomation;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;

/** Opens and selects real overflow-menu items without waiting for Espresso's popup idle state. */
public final class UiMenus {
    private UiMenus() {
    }

    public static void click(int title) {
        final String text = label(title);
        final UiAutomation automation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        final AccessibilityNodeInfo root = automation.getRootInActiveWindow();
        if (root != null && selectVisible(root, text)) {
            return;
        }
        openOverflow();
        if (!selectVisible(text)) {
            throw new AssertionError("Menu item not visible: " + text);
        }
    }

    /** Opens the overflow menu, selects a submenu and then one of its items. */
    public static void clickNested(int parentTitle, int childTitle) {
        openOverflow();
        selectVisible(label(parentTitle));
        selectVisible(label(childTitle));
    }

    private static String label(int title) {
        return ApplicationProvider.getApplicationContext().getString(title);
    }

    private static void openOverflow() {
        final String overflowDescription = ApplicationProvider.getApplicationContext().getString(
                androidx.appcompat.R.string.abc_action_menu_overflow_description);
        final UiAutomation automation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        boolean opened = false;
        final long openDeadline = SystemClock.uptimeMillis() + 10_000;
        do {
            final AccessibilityNodeInfo initial = automation.getRootInActiveWindow();
            if (initial != null && clickOverflow(initial, overflowDescription)) {
                opened = true;
                break;
            }
            SystemClock.sleep(200);
        } while (SystemClock.uptimeMillis() < openDeadline);
        if (!opened) {
            throw new AssertionError("Overflow menu button not visible");
        }
    }

    private static boolean selectVisible(String text) {
        final UiAutomation automation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        final long deadline = SystemClock.uptimeMillis() + 10_000;
        do {
            final AccessibilityNodeInfo root = automation.getRootInActiveWindow();
            if (root != null && selectVisible(root, text)) {
                return true;
            }
            SystemClock.sleep(200);
        } while (SystemClock.uptimeMillis() < deadline);
        return false;
    }

    private static boolean selectVisible(AccessibilityNodeInfo root, String text) {
        for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText(text)) {
            if (matches(node, text) && node.isVisibleToUser()) {
                for (AccessibilityNodeInfo target = node; target != null; target = target.getParent()) {
                    if (target.isClickable() && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean matches(AccessibilityNodeInfo node, String text) {
        return text.contentEquals(node.getText())
                || text.contentEquals(node.getContentDescription() == null ? "" : node.getContentDescription());
    }

    private static boolean clickOverflow(AccessibilityNodeInfo node, String description) {
        final CharSequence className = node.getClassName();
        final CharSequence contentDescription = node.getContentDescription();
        if ((description.contentEquals(contentDescription == null ? "" : contentDescription)
                || (className != null && className.toString().endsWith("OverflowMenuButton")))
                && node.isVisibleToUser() && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            final AccessibilityNodeInfo child = node.getChild(i);
            if (child != null && clickOverflow(child, description)) {
                return true;
            }
        }
        return false;
    }
}

/* SPDX-License-Identifier: GPL-2.0-or-later */
package org.blender.blender;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import org.libsdl.app.SDLActivity;

/**
 * Phone interface drawn over Blender's viewport. Buttons either send real key presses, or drop a
 * command file that assets/touchui/bridge.py picks up inside Blender.
 */
final class TouchUi {
    private static final String LOG_TAG = "blender";
    private static final String PREFS = "touchui";
    private static final String FULL_RESOLUTION = "full_resolution";
    private static final int BUTTON = Color.argb(200, 40, 40, 44);
    private static final int ACTIVE = Color.argb(230, 71, 114, 179);

    private static final String[][] ADD = {
        {"Cube", "add_cube"}, {"Sphere", "add_sphere"}, {"Cylinder", "add_cylinder"},
        {"Plane", "add_plane"}, {"Cone", "add_cone"}, {"Torus", "add_torus"},
        {"Monkey", "add_monkey"}, {"Light", "add_light"}, {"Camera", "add_camera"},
        {"Empty", "add_empty"}, {"More...", "add_more"},
    };
    private static final String[][] MENU = {
        {"New", "file_new"}, {"Open...", "file_open"}, {"Save", "file_save"},
        {"Save as...", "file_save_as"}, {"Render image", "render"},
        {"Sculpt mode", "sculpt"}, {"Add keyframe", "keyframe"}, {"Preferences", "preferences"},
    };

    private final Activity activity;
    private final File queue;
    private long sequence = System.currentTimeMillis();

    private LinearLayout top, left, right, bottomRow;
    private View topBar, leftBar, rightBar, bottomBar;
    private Button restore;
    private Button selectedTool;
    private boolean modelKeys = false;

    private TouchUi(Activity activity, File home) {
        this.activity = activity;
        this.queue = new File(home, "queue");
    }

    /** Puts the Blender-side script in place. Returns null when that fails. */
    static File installBridge(Context context) {
        try {
            File home = new File(context.getFilesDir(), "touchui");
            File queue = new File(home, "queue");
            queue.mkdirs();
            /* Presses left over from a previous run must not be replayed. */
            File[] stale = queue.listFiles();
            if (stale != null) {
                for (File file : stale) {
                    file.delete();
                }
            }
            File script = new File(home, "bridge.py");
            try (InputStream in = context.getAssets().open("touchui/bridge.py")) {
                Files.copy(in, script.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return script;
        }
        catch (Exception e) {
            Log.w(LOG_TAG, "Touch UI unavailable", e);
            return null;
        }
    }

    static boolean fullResolution(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(FULL_RESOLUTION, true);
    }

    static void attach(Activity activity, ViewGroup parent, File script) {
        new TouchUi(activity, script.getParentFile()).build(parent);
    }

    private void send(String command) {
        try {
            File temporary = new File(queue, "next.tmp");
            Files.write(temporary.toPath(), command.getBytes(StandardCharsets.UTF_8));
            /* Renamed into place so Blender never reads a half written file. */
            temporary.renameTo(new File(queue, String.format("%020d.cmd", sequence++)));
        }
        catch (Exception e) {
            Log.w(LOG_TAG, "Failed to send " + command, e);
        }
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private static void paint(Button button, int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(16);
        button.setBackground(shape);
    }

    private Button button(LinearLayout into, String label, View.OnClickListener action) {
        Button button = new Button(activity);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setTextSize(13);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setPadding(dp(10), 0, dp(10), 0);
        /* Keyboard focus stays on Blender's surface. */
        button.setFocusable(false);
        paint(button, BUTTON);
        button.setOnClickListener(action);
        boolean column = into.getOrientation() == LinearLayout.VERTICAL;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            column ? dp(64) : ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        params.setMargins(dp(2), dp(2), dp(2), dp(2));
        into.addView(button, params);
        return button;
    }

    private Button command(LinearLayout into, String label, String command) {
        return button(into, label, v -> send(command));
    }

    private void tool(String label, String command) {
        button(left, label, v -> {
            if (selectedTool != null) {
                paint(selectedTool, BUTTON);
            }
            selectedTool = (Button) v;
            paint(selectedTool, ACTIVE);
            send(command);
        });
    }

    private void list(String title, String[][] entries, boolean sharpness) {
        String[] labels = new String[entries.length + (sharpness ? 1 : 0)];
        for (int i = 0; i < entries.length; i++) {
            labels[i] = entries[i][0];
        }
        if (sharpness) {
            labels[entries.length] = fullResolution(activity) ?
                "Screen: sharp (tap for low memory)" : "Screen: low memory (tap for sharp)";
        }
        new AlertDialog.Builder(activity).setTitle(title).setItems(labels, (dialog, which) -> {
            if (which < entries.length) {
                send(entries[which][1]);
                return;
            }
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(FULL_RESOLUTION, !fullResolution(activity)).apply();
            Toast.makeText(activity, "Close and reopen Blender to apply", Toast.LENGTH_LONG).show();
        }).show();
    }

    private static void key(int code) {
        SDLActivity.onNativeKeyDown(code);
        SDLActivity.onNativeKeyUp(code);
    }

    /* Shift, Ctrl and Alt stay held until tapped again, for use together with a finger. */
    private void holdKey(LinearLayout into, String label, int code) {
        button(into, label, v -> {
            boolean down = !v.isSelected();
            v.setSelected(down);
            paint((Button) v, down ? ACTIVE : BUTTON);
            if (down) {
                SDLActivity.onNativeKeyDown(code);
            }
            else {
                SDLActivity.onNativeKeyUp(code);
            }
        });
    }

    private void releaseKeys() {
        for (int i = 0; i < bottomRow.getChildCount(); i++) {
            View view = bottomRow.getChildAt(i);
            if (view.isSelected()) {
                view.performClick();
            }
        }
    }

    private void fillBottomRow() {
        releaseKeys();
        bottomRow.removeAllViews();
        button(bottomRow, modelKeys ? "Keys" : "Model", v -> {
            modelKeys = !modelKeys;
            fillBottomRow();
        });
        if (modelKeys) {
            command(bottomRow, "Vertex", "vert");
            command(bottomRow, "Edge", "edge");
            command(bottomRow, "Face", "face");
            command(bottomRow, "Extrude", "extrude");
            command(bottomRow, "Inset", "inset");
            command(bottomRow, "Bevel", "bevel");
            command(bottomRow, "Loop cut", "loop_cut");
            command(bottomRow, "Knife", "knife");
        }
        else {
            holdKey(bottomRow, "Shift", KeyEvent.KEYCODE_SHIFT_LEFT);
            holdKey(bottomRow, "Ctrl", KeyEvent.KEYCODE_CTRL_LEFT);
            holdKey(bottomRow, "Alt", KeyEvent.KEYCODE_ALT_LEFT);
            int[] codes = {KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_Y, KeyEvent.KEYCODE_Z,
                           KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_ESCAPE};
            String[] labels = {"X", "Y", "Z", "Tab", "Enter", "Esc"};
            for (int i = 0; i < codes.length; i++) {
                final int code = codes[i];
                button(bottomRow, labels[i], v -> key(code));
            }
        }
    }

    private void show(boolean visible) {
        int state = visible ? View.VISIBLE : View.GONE;
        topBar.setVisibility(state);
        leftBar.setVisibility(state);
        rightBar.setVisibility(state);
        bottomBar.setVisibility(state);
        restore.setVisibility(visible ? View.GONE : View.VISIBLE);
    }

    private LinearLayout row(int orientation) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(orientation);
        return layout;
    }

    private View place(FrameLayout root, LinearLayout content, int gravity, int marginY) {
        ViewGroup scroller = content.getOrientation() == LinearLayout.VERTICAL ?
            new ScrollView(activity) : new HorizontalScrollView(activity);
        scroller.addView(content);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, gravity);
        params.topMargin = marginY;
        params.bottomMargin = marginY;
        root.addView(scroller, params);
        return scroller;
    }

    private void build(ViewGroup parent) {
        /* Not clickable itself, so touches between the buttons reach Blender. */
        FrameLayout root = new FrameLayout(activity);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                         insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });

        top = row(LinearLayout.HORIZONTAL);
        button(top, "Menu", v -> list("Blender", MENU, true));
        command(top, "Undo", "undo");
        command(top, "Redo", "redo");
        command(top, "Edit/Object", "mode");
        button(top, "Add", v -> list("Add", ADD, false));
        command(top, "Copy", "duplicate");
        command(top, "Delete", "delete");
        command(top, "Search", "search");
        command(top, "A-", "size_down");
        command(top, "A+", "size_up");
        button(top, "Classic UI", v -> {
            releaseKeys();
            send("classic_layout");
            show(false);
        });
        button(top, "Hide", v -> {
            releaseKeys();
            show(false);
        });

        left = row(LinearLayout.VERTICAL);
        tool("Select", "tool_select");
        tool("Move", "tool_move");
        tool("Rotate", "tool_rotate");
        tool("Scale", "tool_scale");
        tool("Cursor", "tool_cursor");
        command(left, "All", "select_all");

        right = row(LinearLayout.VERTICAL);
        command(right, "Focus", "view_focus");
        command(right, "Front", "view_front");
        command(right, "Side", "view_right");
        command(right, "Top", "view_top");
        command(right, "Camera", "view_camera");
        command(right, "Persp", "view_persp");
        command(right, "Shading", "shading");
        command(right, "Play", "play");

        bottomRow = row(LinearLayout.HORIZONTAL);
        fillBottomRow();

        topBar = place(root, top, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0);
        leftBar = place(root, left, Gravity.START | Gravity.CENTER_VERTICAL, dp(52));
        rightBar = place(root, right, Gravity.END | Gravity.CENTER_VERTICAL, dp(52));
        bottomBar = place(root, bottomRow, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0);

        restore = new Button(activity);
        restore.setText("Touch UI");
        restore.setAllCaps(false);
        restore.setTextColor(Color.WHITE);
        restore.setFocusable(false);
        paint(restore, ACTIVE);
        restore.setVisibility(View.GONE);
        restore.setOnClickListener(v -> {
            send("touch_layout");
            show(true);
        });
        root.addView(restore, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(44), Gravity.BOTTOM | Gravity.END));

        parent.addView(root, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }
}

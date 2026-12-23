package com.silverwhale.motionshell;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;

final class ShellState {
    static volatile boolean activityVisible;

    private static final String PREFS = "shell_state";
    private static final String KEY_LOCK = "lock_enabled";
    private static final String KEY_FACE = "face_index";
    private static final String KEY_ALWAYS_ON = "always_on";
    private static final String KEY_STEP_GOAL = "step_goal";

    private ShellState() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isLockEnabled(Context context) {
        return prefs(context).getBoolean(KEY_LOCK, false);
    }

    static void setLockEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_LOCK, enabled).apply();
    }

    static int faceIndex(Context context) {
        return prefs(context).getInt(KEY_FACE, 0);
    }

    static void setFaceIndex(Context context, int value) {
        prefs(context).edit().putInt(KEY_FACE, value).apply();
    }

    static boolean alwaysOn(Context context) {
        return prefs(context).getBoolean(KEY_ALWAYS_ON, true);
    }

    static void setAlwaysOn(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ALWAYS_ON, value).apply();
    }

    static int stepGoal(Context context) {
        return prefs(context).getInt(KEY_STEP_GOAL, 8000);
    }

    static void setStepGoal(Context context, int value) {
        prefs(context).edit().putInt(KEY_STEP_GOAL, value).apply();
    }

    static boolean canOverlay(Context context) {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context);
    }

    static void startLockService(Context context) {
        Context app = context.getApplicationContext();
        if (!canOverlay(app)) return;
        setLockEnabled(app, true);
        Intent intent = new Intent(app, LockService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                app.startForegroundService(intent);
            } else {
                app.startService(intent);
            }
        } catch (RuntimeException ignored) {
            // The activity remains usable if the system temporarily refuses a background start.
        }
    }

    static void stopLockService(Context context) {
        Context app = context.getApplicationContext();
        setLockEnabled(app, false);
        try {
            app.stopService(new Intent(app, LockService.class));
        } catch (RuntimeException ignored) {
        }
    }
}

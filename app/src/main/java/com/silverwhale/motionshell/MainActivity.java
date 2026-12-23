package com.silverwhale.motionshell;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

public final class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ShellView shellView;
    private boolean exiting;

    private final Runnable returnToShell = new Runnable() {
        @Override public void run() {
            if (exiting || ShellState.activityVisible || !ShellState.isLockEnabled(MainActivity.this)) return;
            Intent intent = new Intent(MainActivity.this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            try {
                startActivity(intent);
            } catch (RuntimeException ignored) {
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        shellView = new ShellView(this);
        shellView.setPermissionRequestListener(new ShellView.PermissionRequestListener() {
            @Override public void onPermissionRequested() {
                openOverlayPermission();
            }
        });
        shellView.setExitListener(new ShellView.ExitListener() {
            @Override public void onExitRequested() {
                exitShell();
            }
        });
        setContentView(shellView);
        applyImmersiveMode();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ShellState.activityVisible = true;
        applyImmersiveMode();
        boolean overlayAllowed = ShellState.canOverlay(this);
        shellView.setSetupRequired(!overlayAllowed);
        if (overlayAllowed) {
            ShellState.startLockService(this);
        }
    }

    @Override
    protected void onPause() {
        ShellState.activityVisible = false;
        super.onPause();
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (!exiting && ShellState.isLockEnabled(this) && ShellState.canOverlay(this)) {
            handler.removeCallbacks(returnToShell);
            handler.postDelayed(returnToShell, 420);
            handler.postDelayed(returnToShell, 900);
            handler.postDelayed(returnToShell, 1600);
        }
    }

    @Override
    public void onBackPressed() {
        if (shellView != null) {
            shellView.handleBack();
        }
    }

    private void openOverlayPermission() {
        if (Build.VERSION.SDK_INT < 23) return;
        Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (RuntimeException ignored) {
            Intent fallback = new Intent(Settings.ACTION_SETTINGS);
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(fallback);
            } catch (RuntimeException ignoredToo) {
            }
        }
    }

    private void exitShell() {
        exiting = true;
        handler.removeCallbacks(returnToShell);
        ShellState.stopLockService(this);
        ShellState.activityVisible = true;
        finishAndRemoveTask();
    }

    private void applyImmersiveMode() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(returnToShell);
        super.onDestroy();
    }
}

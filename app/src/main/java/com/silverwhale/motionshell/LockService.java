package com.silverwhale.motionshell;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

public final class LockService extends Service {
    private static final int NOTIFICATION_ID = 4102;
    private static final String CHANNEL_ID = "motion_shell_guard";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager windowManager;
    private ShellView overlayView;
    private boolean overlayAdded;

    private final Runnable overlayWatchdog = new Runnable() {
        @Override public void run() {
            updateOverlay();
            handler.postDelayed(this, 320);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        startForegroundNotification();
        handler.post(overlayWatchdog);
    }

    private void startForegroundNotification() {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "运动系统守护",
                    NotificationManager.IMPORTANCE_MIN);
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
        }

        Intent launch = new Intent(this, MainActivity.class);
        PendingIntent contentIntent = PendingIntent.getActivity(
                this,
                0,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT | immutableFlag());

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        Notification notification = builder
                .setContentTitle("运动系统运行中")
                .setContentText("全天候表盘守护已开启")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .build();

        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (RuntimeException ignored) {
            stopSelf();
        }
    }

    private int immutableFlag() {
        return Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    private void updateOverlay() {
        boolean shouldShow = ShellState.isLockEnabled(this)
                && !ShellState.activityVisible
                && ShellState.canOverlay(this);
        if (shouldShow && !overlayAdded) {
            addOverlay();
        } else if (!shouldShow && overlayAdded) {
            removeOverlay();
        }
    }

    private void addOverlay() {
        if (overlayView == null) {
            overlayView = new ShellView(this);
            overlayView.setOverlayMode(true);
            overlayView.setExitListener(() -> {
                MainActivity.requestExitFromOverlay();
                ShellState.stopLockService(this);
                removeOverlay();
                stopSelf();
            });
        }
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                flags,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        try {
            windowManager.addView(overlayView, params);
            overlayView.setVisibility(View.VISIBLE);
            overlayAdded = true;
        } catch (RuntimeException ignored) {
            overlayAdded = false;
        }
    }

    private void removeOverlay() {
        if (overlayView == null) return;
        try {
            windowManager.removeView(overlayView);
        } catch (RuntimeException ignored) {
        }
        overlayAdded = false;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        updateOverlay();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(overlayWatchdog);
        removeOverlay();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

package com.silverwhale.motionshell;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Locale;

final class ShellView extends View {
    interface PermissionRequestListener {
        void onPermissionRequested();
    }

    interface ExitListener {
        void onExitRequested();
    }

    private static final int PAGE_WATCH = 0;
    private static final int PAGE_NOTIFICATIONS = 1;
    private static final int PAGE_CARDS = 2;
    private static final int PAGE_APPS = 3;
    private static final int PAGE_QUICK = 4;
    private static final int PAGE_SPORT = 5;
    private static final int PAGE_HEALTH = 6;
    private static final int PAGE_SETTINGS = 7;
    private static final int PAGE_ABOUT = 8;
    private static final int PAGE_TIMER = 9;
    private static final int PAGE_STOPWATCH = 10;
    private static final int PAGE_FLASHLIGHT = 11;
    private static final int PAGE_BREATHE = 12;

    private static final int TARGET_NONE = 0;
    private static final int KIND_APP = 1;
    private static final int KIND_SETTING = 2;
    private static final int KIND_CARD = 3;
    private static final int KIND_PRIMARY = 4;
    private static final int KIND_QUICK = 5;
    private static final int KIND_TIMER = 6;
    private static final int KIND_STOPWATCH = 7;

    private final UiKit ui = new UiKit();
    private final RectF setupButton = new RectF();
    private final RectF cardRect = new RectF();
    private final RectF sportButton = new RectF();
    private final RectF versionRow = new RectF();
    private final RectF[] appRects = new RectF[6];
    private final RectF[] settingRows = new RectF[5];
    private final RectF[] quickRects = new RectF[4];
    private final RectF[] timerRects = new RectF[3];
    private final RectF[] stopwatchRects = new RectF[2];

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            invalidate();
            handler.postDelayed(this, tickDelay());
        }
    };

    private PermissionRequestListener permissionRequestListener;
    private ExitListener exitListener;
    private boolean setupRequired;
    private boolean overlayMode;

    private int page = PAGE_WATCH;
    private int previousPage = -1;
    private float transitionProgress = 1f;
    private float transitionX;
    private float transitionY;
    private ValueAnimator transitionAnimator;

    private int faceIndex;
    private int stepGoal;
    private boolean alwaysOn;
    private int brightnessLevel = 2;
    private boolean vibrationOn = true;

    private int cardIndex;
    private int pressedTarget;
    private float downX;
    private float downY;
    private long downAt;

    private int versionTaps;
    private long lastVersionTapAt;

    private boolean workoutRunning;
    private long workoutStartedAt;
    private long workoutAccumulated;

    private int timerPresetIndex = 1;
    private boolean timerRunning;
    private long timerEndAt;
    private long timerPausedRemaining = 180_000L;

    private boolean stopwatchRunning;
    private long stopwatchStartedAt;
    private long stopwatchAccumulated;

    ShellView(Context context) {
        super(context);
        for (int i = 0; i < appRects.length; i++) appRects[i] = new RectF();
        for (int i = 0; i < settingRows.length; i++) settingRows[i] = new RectF();
        for (int i = 0; i < quickRects.length; i++) quickRects[i] = new RectF();
        for (int i = 0; i < timerRects.length; i++) timerRects[i] = new RectF();
        for (int i = 0; i < stopwatchRects.length; i++) stopwatchRects[i] = new RectF();
        setFocusable(true);
        setWillNotDraw(false);
        faceIndex = ShellState.faceIndex(context);
        stepGoal = ShellState.stepGoal(context);
        alwaysOn = ShellState.alwaysOn(context);
    }

    void setPermissionRequestListener(PermissionRequestListener listener) {
        permissionRequestListener = listener;
    }

    void setExitListener(ExitListener listener) {
        exitListener = listener;
    }

    void setOverlayMode(boolean overlay) {
        overlayMode = overlay;
    }

    void setSetupRequired(boolean required) {
        if (setupRequired != required) {
            setupRequired = required;
            invalidate();
        }
    }

    void handleBack() {
        if (setupRequired) return;
        if (page == PAGE_ABOUT) {
            changePage(PAGE_SETTINGS, 1f, 0f);
        } else if (page != PAGE_WATCH) {
            goHome();
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.post(ticker);
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacks(ticker);
        if (transitionAnimator != null) transitionAnimator.cancel();
        super.onDetachedFromWindow();
    }

    private int tickDelay() {
        if (page == PAGE_BREATHE || page == PAGE_FLASHLIGHT) return 180;
        if ((page == PAGE_TIMER && timerRunning)
                || (page == PAGE_STOPWATCH && stopwatchRunning)
                || (page == PAGE_SPORT && workoutRunning)) return 250;
        return 1000;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float unit = Math.min(w, h);
        boolean landscape = w > h * 1.08f;

        if (setupRequired) {
            ui.background(canvas, w, h);
            drawSetup(canvas, w, h, unit);
            return;
        }

        if (previousPage != -1 && transitionProgress < 1f) {
            drawScene(previousPage, canvas, w, h, unit, landscape);
            canvas.save();
            float inverse = 1f - transitionProgress;
            canvas.translate(transitionX * w * 0.42f * inverse, transitionY * h * 0.42f * inverse);
            drawScene(page, canvas, w, h, unit, landscape);
            canvas.restore();
        } else {
            drawScene(page, canvas, w, h, unit, landscape);
        }
    }

    private void drawScene(int scene, Canvas canvas, float w, float h, float unit, boolean landscape) {
        if (scene == PAGE_FLASHLIGHT) {
            drawFlashlight(canvas, w, h, unit);
            return;
        }
        ui.background(canvas, w, h);
        if (!overlayMode) ui.statusBar(canvas, w, h, unit, timeText(), batteryLevel());
        switch (scene) {
            case PAGE_NOTIFICATIONS:
                drawNotifications(canvas, w, h, unit);
                break;
            case PAGE_CARDS:
                drawCards(canvas, w, h, unit, landscape);
                break;
            case PAGE_APPS:
                drawApps(canvas, w, h, unit);
                break;
            case PAGE_QUICK:
                drawQuick(canvas, w, h, unit);
                break;
            case PAGE_SPORT:
                drawSport(canvas, w, h, unit, landscape);
                break;
            case PAGE_HEALTH:
                drawHealth(canvas, w, h, unit, landscape);
                break;
            case PAGE_SETTINGS:
                drawSettings(canvas, w, h, unit);
                break;
            case PAGE_ABOUT:
                drawAbout(canvas, w, h, unit);
                break;
            case PAGE_TIMER:
                drawTimer(canvas, w, h, unit);
                break;
            case PAGE_STOPWATCH:
                drawStopwatch(canvas, w, h, unit);
                break;
            case PAGE_BREATHE:
                drawBreathe(canvas, w, h, unit);
                break;
            case PAGE_WATCH:
            default:
                drawWatch(canvas, w, h, unit, landscape);
                break;
        }
    }

    private void changePage(int target, float enterX, float enterY) {
        if (target == page) return;
        if (transitionAnimator != null) transitionAnimator.cancel();
        previousPage = page;
        page = target;
        transitionX = enterX;
        transitionY = enterY;
        transitionProgress = 0f;
        transitionAnimator = ValueAnimator.ofFloat(0f, 1f);
        transitionAnimator.setDuration(330);
        transitionAnimator.setInterpolator(new OvershootInterpolator(0.62f));
        transitionAnimator.addUpdateListener(animation -> {
            transitionProgress = (Float) animation.getAnimatedValue();
            invalidate();
        });
        transitionAnimator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                previousPage = -1;
                transitionProgress = 1f;
                invalidate();
            }

            @Override public void onAnimationCancel(Animator animation) {
                previousPage = -1;
                transitionProgress = 1f;
            }
        });
        transitionAnimator.start();
    }

    private void goHome() {
        if (page == PAGE_NOTIFICATIONS || page == PAGE_CARDS || page == PAGE_SETTINGS || page == PAGE_ABOUT) {
            changePage(PAGE_WATCH, page == PAGE_NOTIFICATIONS ? 1f : -1f, 0f);
        } else if (page == PAGE_APPS) {
            changePage(PAGE_WATCH, 0f, -1f);
        } else if (page == PAGE_QUICK) {
            changePage(PAGE_WATCH, 0f, 1f);
        } else {
            changePage(PAGE_WATCH, -1f, 0f);
        }
    }

    private void drawWatch(Canvas canvas, float w, float h, float unit, boolean landscape) {
        if (faceIndex == 1) {
            drawAnalogFace(canvas, w, h, unit, landscape);
        } else if (faceIndex == 2) {
            drawTrainingFace(canvas, w, h, unit, landscape);
        } else {
            drawDigitalFace(canvas, w, h, unit, landscape);
        }
        drawWatchNavigationHints(canvas, w, h, unit);
    }

    private void drawDigitalFace(Canvas canvas, float w, float h, float unit, boolean landscape) {
        float timeY = landscape ? h * 0.47f : h * 0.34f;
        float timeX = landscape ? w * 0.09f : w * 0.5f;
        Paint.Align align = landscape ? Paint.Align.LEFT : Paint.Align.CENTER;
        ui.text(canvas, timeText(), timeX, timeY, unit * (landscape ? 0.225f : 0.215f), UiKit.TEXT, align, true);

        float measured = ui.paint.measureText(timeText());
        ui.text(canvas, secondsText(), landscape ? timeX + measured + unit * 0.025f : w * 0.68f,
                timeY, unit * 0.061f, UiKit.PRIMARY, Paint.Align.LEFT, true);
        ui.text(canvas, dateText(), landscape ? timeX : w / 2f, timeY + unit * 0.076f,
                unit * 0.042f, UiKit.MUTED, align, false);

        if (landscape) {
            float x = w * 0.68f;
            float width = w * 0.25f;
            float top = h * 0.22f;
            miniMetric(canvas, x, top, width, unit * 0.14f, UiKit.ICON_RUN, "步数", String.valueOf(fakeSteps()), UiKit.PRIMARY, 0);
            miniMetric(canvas, x, top + unit * 0.17f, width, unit * 0.14f, UiKit.ICON_HEART, "心率", heartRate() + " BPM", UiKit.CORAL, 1);
            miniMetric(canvas, x, top + unit * 0.34f, width, unit * 0.14f, UiKit.ICON_BOLT, "电量", batteryLevel() + "%", UiKit.PEACH, 2);
        } else {
            float y = h * 0.67f;
            miniMetric(canvas, w * 0.06f, y, w * 0.27f, unit * 0.13f, UiKit.ICON_RUN, "步数", String.valueOf(fakeSteps()), UiKit.PRIMARY, 0);
            miniMetric(canvas, w * 0.365f, y, w * 0.27f, unit * 0.13f, UiKit.ICON_HEART, "心率", String.valueOf(heartRate()), UiKit.CORAL, 1);
            miniMetric(canvas, w * 0.67f, y, w * 0.27f, unit * 0.13f, UiKit.ICON_BOLT, "电量", batteryLevel() + "%", UiKit.PEACH, 2);
        }
    }

    private void drawAnalogFace(Canvas canvas, float w, float h, float unit, boolean landscape) {
        float cx = landscape ? w * 0.34f : w * 0.5f;
        float cy = landscape ? h * 0.53f : h * 0.43f;
        float radius = unit * 0.285f;

        ui.paint.reset();
        ui.paint.setAntiAlias(true);
        ui.paint.setStyle(Paint.Style.STROKE);
        ui.paint.setStrokeWidth(unit * 0.012f);
        ui.paint.setColor(UiKit.SURFACE_HIGH);
        canvas.drawCircle(cx, cy, radius, ui.paint);
        ui.ring(canvas, cx, cy, radius * 1.05f, unit * 0.012f, stepProgress(), UiKit.SURFACE_HIGH, UiKit.PRIMARY, -90f);

        for (int i = 0; i < 60; i++) {
            double angle = Math.toRadians(i * 6 - 90);
            boolean major = i % 5 == 0;
            float inner = radius * (major ? 0.84f : 0.91f);
            float outer = radius * 0.97f;
            ui.paint.setStrokeWidth(major ? unit * 0.009f : unit * 0.0035f);
            ui.paint.setColor(major ? UiKit.PRIMARY : UiKit.DIM);
            canvas.drawLine(cx + (float) Math.cos(angle) * inner,
                    cy + (float) Math.sin(angle) * inner,
                    cx + (float) Math.cos(angle) * outer,
                    cy + (float) Math.sin(angle) * outer,
                    ui.paint);
        }

        Calendar cal = Calendar.getInstance();
        float minute = cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f;
        float hour = (cal.get(Calendar.HOUR) % 12) + minute / 60f;
        float second = cal.get(Calendar.SECOND);
        drawHand(canvas, cx, cy, hour * 30f - 90f, radius * 0.48f, unit * 0.018f, UiKit.TEXT);
        drawHand(canvas, cx, cy, minute * 6f - 90f, radius * 0.68f, unit * 0.011f, UiKit.PRIMARY);
        drawHand(canvas, cx, cy, second * 6f - 90f, radius * 0.78f, unit * 0.005f, UiKit.CORAL);
        ui.paint.setStyle(Paint.Style.FILL);
        ui.paint.setColor(UiKit.PRIMARY);
        canvas.drawCircle(cx, cy, unit * 0.014f, ui.paint);
        ui.text(canvas, timeText(), cx, cy + radius * 0.56f, unit * 0.048f, UiKit.TEXT, Paint.Align.CENTER, true);

        if (landscape) {
            miniMetric(canvas, w * 0.65f, h * 0.29f, w * 0.26f, unit * 0.14f, UiKit.ICON_RUN, "步数", String.valueOf(fakeSteps()), UiKit.PRIMARY, 0);
            miniMetric(canvas, w * 0.65f, h * 0.29f + unit * 0.17f, w * 0.26f, unit * 0.14f, UiKit.ICON_HEART, "心率", heartRate() + " BPM", UiKit.CORAL, 1);
        } else {
            miniMetric(canvas, w * 0.10f, h * 0.72f, w * 0.36f, unit * 0.12f, UiKit.ICON_RUN, "步数", String.valueOf(fakeSteps()), UiKit.PRIMARY, 0);
            miniMetric(canvas, w * 0.54f, h * 0.72f, w * 0.36f, unit * 0.12f, UiKit.ICON_HEART, "心率", String.valueOf(heartRate()), UiKit.CORAL, 1);
        }
    }

    private void drawTrainingFace(Canvas canvas, float w, float h, float unit, boolean landscape) {
        ui.text(canvas, "TRAINING", w * 0.08f, h * 0.18f, unit * 0.047f, UiKit.PRIMARY, Paint.Align.LEFT, true);
        ui.text(canvas, timeText(), w * 0.08f, h * 0.18f + unit * 0.19f, unit * 0.18f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, "今日步数目标", w * 0.08f, h * 0.52f, unit * 0.041f, UiKit.MUTED, Paint.Align.LEFT, false);
        ui.progress(canvas, w * 0.08f, h * 0.56f, landscape ? w * 0.48f : w * 0.84f, unit * 0.052f, stepProgress(), UiKit.PRIMARY);
        ui.text(canvas, fakeSteps() + " / " + stepGoal, w * 0.08f, h * 0.56f + unit * 0.115f, unit * 0.064f, UiKit.TEXT, Paint.Align.LEFT, true);

        if (landscape) {
            miniMetric(canvas, w * 0.67f, h * 0.25f, w * 0.25f, unit * 0.14f, UiKit.ICON_HEART, "心率", heartRate() + " BPM", UiKit.CORAL, 1);
            miniMetric(canvas, w * 0.67f, h * 0.25f + unit * 0.17f, w * 0.25f, unit * 0.14f, UiKit.ICON_BOLT, "热量", calories() + " KCAL", UiKit.PEACH, 2);
        } else {
            miniMetric(canvas, w * 0.08f, h * 0.75f, w * 0.39f, unit * 0.12f, UiKit.ICON_HEART, "心率", heartRate() + " BPM", UiKit.CORAL, 1);
            miniMetric(canvas, w * 0.53f, h * 0.75f, w * 0.39f, unit * 0.12f, UiKit.ICON_BOLT, "热量", calories() + "", UiKit.PEACH, 2);
        }
    }

    private void drawHand(Canvas canvas, float cx, float cy, float degrees, float length, float width, int color) {
        double angle = Math.toRadians(degrees);
        ui.paint.setStyle(Paint.Style.STROKE);
        ui.paint.setStrokeCap(Paint.Cap.ROUND);
        ui.paint.setStrokeWidth(width);
        ui.paint.setColor(color);
        canvas.drawLine(cx, cy,
                cx + (float) Math.cos(angle) * length,
                cy + (float) Math.sin(angle) * length,
                ui.paint);
        ui.paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void miniMetric(Canvas canvas, float x, float y, float width, float height,
                            int icon, String label, String value, int accent, int index) {
        ui.panel(canvas, x, y, x + width, y + height, UiKit.SURFACE, index % 2 == 0 ? UiKit.SHAPE_COOKIE : UiKit.SHAPE_CLOVER, false);
        float bubbleR = height * 0.30f;
        ui.iconBubble(canvas, x + height * 0.38f, y + height * 0.50f, bubbleR,
                index == 1 ? UiKit.SHAPE_CLOVER : UiKit.SHAPE_COOKIE, accent);
        ui.icon(canvas, icon, x + height * 0.38f, y + height * 0.50f, bubbleR * 0.62f, UiKit.DARK_ON_COLOR);
        ui.text(canvas, label, x + height * 0.78f, y + height * 0.37f, height * 0.21f, UiKit.MUTED, Paint.Align.LEFT, false);
        ui.text(canvas, value, x + height * 0.78f, y + height * 0.75f, height * 0.28f, UiKit.TEXT, Paint.Align.LEFT, true);
    }

    private void drawWatchNavigationHints(Canvas canvas, float w, float h, float unit) {
        int color = 0x887A8269;
        ui.icon(canvas, UiKit.ICON_BELL, unit * 0.045f, h * 0.52f, unit * 0.020f, color);
        ui.icon(canvas, UiKit.ICON_CARD, w - unit * 0.045f, h * 0.52f, unit * 0.020f, color);
        ui.icon(canvas, UiKit.ICON_GRID, w * 0.50f, h - unit * 0.035f, unit * 0.019f, color);
        ui.chevron(canvas, w * 0.50f, unit * 0.105f, unit * 0.025f, 2, color);
    }

    private void drawNotifications(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "通知", w * 0.07f, h * 0.16f, unit * 0.060f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, "3 条未读", w * 0.93f, h * 0.16f, unit * 0.036f, UiKit.MUTED, Paint.Align.RIGHT, false);

        String[] apps = {"微信", "运动健康", "系统"};
        String[] titles = {"妈妈", "今日目标", "夜间省电"};
        String[] bodies = {"记得吃晚饭，注意休息", "今日步数已达成 63%", "已准备好 23:30 自动开启"};
        String[] times = {"3分钟前", "12分钟前", "30分钟前"};
        int[] icons = {UiKit.ICON_MESSAGE, UiKit.ICON_RUN, UiKit.ICON_MOON};
        int[] colors = {UiKit.MINT, UiKit.PRIMARY, UiKit.PEACH};

        float rowH = unit * 0.165f;
        float startY = h * 0.22f;
        for (int i = 0; i < 3; i++) {
            float y = startY + i * rowH * 1.10f;
            float x = w * 0.065f;
            float width = w * 0.87f;
            int shape = i == 0 ? UiKit.SHAPE_COOKIE : (i == 1 ? UiKit.SHAPE_CLOVER : UiKit.SHAPE_ARCH);
            ui.panel(canvas, x, y, x + width, y + rowH, UiKit.SURFACE, shape, false);
            ui.iconBubble(canvas, x + rowH * 0.43f, y + rowH * 0.50f, rowH * 0.29f, shape, colors[i]);
            ui.icon(canvas, icons[i], x + rowH * 0.43f, y + rowH * 0.50f, rowH * 0.18f, UiKit.DARK_ON_COLOR);
            ui.text(canvas, apps[i] + " · " + times[i], x + rowH * 0.82f, y + rowH * 0.34f, rowH * 0.19f, UiKit.MUTED, Paint.Align.LEFT, false);
            ui.text(canvas, titles[i], x + rowH * 0.82f, y + rowH * 0.63f, rowH * 0.25f, UiKit.TEXT, Paint.Align.LEFT, true);
            ui.text(canvas, bodies[i], x + rowH * 0.82f, y + rowH * 0.88f, rowH * 0.18f, UiKit.MUTED, Paint.Align.LEFT, false);
        }
        ui.text(canvas, "右滑返回表盘", w / 2f, h - unit * 0.045f, unit * 0.033f, UiKit.DIM, Paint.Align.CENTER, false);
    }

    private void drawCards(Canvas canvas, float w, float h, float unit, boolean landscape) {
        ui.text(canvas, "卡片", w * 0.07f, h * 0.16f, unit * 0.060f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, (cardIndex + 1) + " / 4", w * 0.93f, h * 0.16f, unit * 0.036f, UiKit.MUTED, Paint.Align.RIGHT, false);

        cardRect.set(w * 0.065f, h * 0.22f, w * 0.935f, h * 0.84f);
        boolean pressed = isPressed(KIND_CARD, 0);
        ui.panel(canvas, cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                UiKit.SURFACE, cardIndex % 2 == 0 ? UiKit.SHAPE_COOKIE : UiKit.SHAPE_CLOVER, pressed);

        if (cardIndex == 0) drawActivityCard(canvas, w, h, unit);
        else if (cardIndex == 1) drawHeartCard(canvas, w, h, unit);
        else if (cardIndex == 2) drawSleepCard(canvas, w, h, unit);
        else drawTrainingCard(canvas, w, h, unit);

        float dotsY = h * 0.90f;
        for (int i = 0; i < 4; i++) {
            ui.paint.reset();
            ui.paint.setAntiAlias(true);
            ui.paint.setColor(i == cardIndex ? UiKit.PRIMARY : UiKit.DIM);
            canvas.drawCircle(w / 2f + (i - 1.5f) * unit * 0.045f, dotsY, i == cardIndex ? unit * 0.008f : unit * 0.005f, ui.paint);
        }
        ui.text(canvas, "上下切换 · 左滑返回", w / 2f, h - unit * 0.025f, unit * 0.030f, UiKit.DIM, Paint.Align.CENTER, false);
    }

    private void drawActivityCard(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "活动", cardRect.left + unit * 0.08f, cardRect.top + unit * 0.09f, unit * 0.050f, UiKit.PRIMARY, Paint.Align.LEFT, true);
        float cx = cardRect.left + cardRect.width() * 0.32f;
        float cy = cardRect.centerY() + unit * 0.015f;
        ui.ring(canvas, cx, cy, unit * 0.105f, unit * 0.018f, stepProgress(), UiKit.SURFACE_HIGH, UiKit.PRIMARY, -90f);
        ui.ring(canvas, cx, cy, unit * 0.073f, unit * 0.014f, 0.46f, UiKit.SURFACE_HIGH, UiKit.PEACH, -90f);
        ui.ring(canvas, cx, cy, unit * 0.046f, unit * 0.011f, 0.62f, UiKit.SURFACE_HIGH, UiKit.CORAL, -90f);
        ui.text(canvas, String.valueOf(fakeSteps()), cardRect.left + cardRect.width() * 0.58f, cardRect.top + unit * 0.18f, unit * 0.076f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, "步数 · 目标 " + stepGoal, cardRect.left + cardRect.width() * 0.58f, cardRect.top + unit * 0.25f, unit * 0.032f, UiKit.MUTED, Paint.Align.LEFT, false);
        ui.text(canvas, calories() + " KCAL", cardRect.left + cardRect.width() * 0.58f, cardRect.top + unit * 0.36f, unit * 0.052f, UiKit.PEACH, Paint.Align.LEFT, true);
        ui.text(canvas, "热量消耗", cardRect.left + cardRect.width() * 0.58f, cardRect.top + unit * 0.42f, unit * 0.030f, UiKit.MUTED, Paint.Align.LEFT, false);
    }

    private void drawHeartCard(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "心率", cardRect.left + unit * 0.08f, cardRect.top + unit * 0.09f, unit * 0.050f, UiKit.CORAL, Paint.Align.LEFT, true);
        ui.iconBubble(canvas, cardRect.left + unit * 0.20f, cardRect.centerY() + unit * 0.02f, unit * 0.085f, UiKit.SHAPE_CLOVER, UiKit.CORAL);
        ui.icon(canvas, UiKit.ICON_HEART, cardRect.left + unit * 0.20f, cardRect.centerY() + unit * 0.02f, unit * 0.052f, UiKit.DARK_ON_COLOR);
        ui.text(canvas, String.valueOf(heartRate()), cardRect.left + cardRect.width() * 0.46f, cardRect.centerY() + unit * 0.02f, unit * 0.115f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, "BPM · 实时", cardRect.left + cardRect.width() * 0.46f, cardRect.centerY() + unit * 0.095f, unit * 0.033f, UiKit.MUTED, Paint.Align.LEFT, false);
        drawEcgLine(canvas, cardRect.left + unit * 0.07f, cardRect.bottom - unit * 0.12f, cardRect.right - unit * 0.07f, cardRect.bottom - unit * 0.12f, unit, UiKit.CORAL);
    }

    private void drawSleepCard(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "睡眠", cardRect.left + unit * 0.08f, cardRect.top + unit * 0.09f, unit * 0.050f, UiKit.PEACH, Paint.Align.LEFT, true);
        ui.iconBubble(canvas, cardRect.left + unit * 0.20f, cardRect.centerY(), unit * 0.085f, UiKit.SHAPE_FAN, UiKit.PEACH);
        ui.icon(canvas, UiKit.ICON_MOON, cardRect.left + unit * 0.20f, cardRect.centerY(), unit * 0.052f, UiKit.DARK_ON_COLOR);
        ui.text(canvas, "7H 24M", cardRect.left + cardRect.width() * 0.45f, cardRect.centerY(), unit * 0.080f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, "深睡 2H 08M · 质量良好", cardRect.left + cardRect.width() * 0.45f, cardRect.centerY() + unit * 0.075f, unit * 0.032f, UiKit.MUTED, Paint.Align.LEFT, false);
        ui.progress(canvas, cardRect.left + unit * 0.08f, cardRect.bottom - unit * 0.12f, cardRect.width() - unit * 0.16f, unit * 0.035f, 0.78f, UiKit.PEACH);
    }

    private void drawTrainingCard(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "训练", cardRect.left + unit * 0.08f, cardRect.top + unit * 0.09f, unit * 0.050f, UiKit.MINT, Paint.Align.LEFT, true);
        ui.text(canvas, "本周 4 次 · 128 分钟", cardRect.left + unit * 0.08f, cardRect.top + unit * 0.17f, unit * 0.038f, UiKit.TEXT, Paint.Align.LEFT, true);
        float base = cardRect.bottom - unit * 0.11f;
        float barW = (cardRect.width() - unit * 0.18f) / 7f;
        float[] values = {0.35f, 0.62f, 0.28f, 0.76f, 0.48f, 0.86f, 0.40f};
        for (int i = 0; i < 7; i++) {
            float x = cardRect.left + unit * 0.09f + i * barW;
            float bh = unit * 0.17f * values[i];
            ui.rect.set(x, base - bh, x + barW * 0.52f, base);
            ui.paint.reset();
            ui.paint.setAntiAlias(true);
            ui.paint.setColor(i == 5 ? UiKit.PRIMARY : UiKit.SURFACE_HIGH);
            canvas.drawRoundRect(ui.rect, barW * 0.18f, barW * 0.18f, ui.paint);
        }
        ui.text(canvas, "点击开始户外运动", cardRect.left + unit * 0.08f, cardRect.bottom - unit * 0.035f, unit * 0.030f, UiKit.MUTED, Paint.Align.LEFT, false);
    }

    private void drawApps(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "应用", w * 0.07f, h * 0.16f, unit * 0.060f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, "小工具", w * 0.93f, h * 0.16f, unit * 0.036f, UiKit.MUTED, Paint.Align.RIGHT, false);

        String[] names = {"计时器", "秒表", "手电筒", "呼吸", "运动", "设置"};
        int[] icons = {UiKit.ICON_TIMER, UiKit.ICON_STOPWATCH, UiKit.ICON_FLASHLIGHT, UiKit.ICON_BREATH, UiKit.ICON_RUN, UiKit.ICON_SETTINGS};
        int[] colors = {UiKit.PRIMARY, UiKit.PEACH, UiKit.CORAL, UiKit.MINT, UiKit.PRIMARY, UiKit.PEACH};

        float left = w * 0.065f;
        float top = h * 0.22f;
        float bottom = h * 0.89f;
        float gap = unit * 0.025f;
        float cellW = (w * 0.87f - gap) / 2f;
        float cellH = (bottom - top - gap * 2f) / 3f;
        for (int i = 0; i < 6; i++) {
            int col = i % 2;
            int row = i / 2;
            float x = left + col * (cellW + gap);
            float y = top + row * (cellH + gap);
            appRects[i].set(x, y, x + cellW, y + cellH);
            int shape = i % 3 == 0 ? UiKit.SHAPE_COOKIE : (i % 3 == 1 ? UiKit.SHAPE_CLOVER : UiKit.SHAPE_ARCH);
            ui.panel(canvas, x, y, x + cellW, y + cellH, UiKit.SURFACE, shape, isPressed(KIND_APP, i));
            ui.iconBubble(canvas, x + cellH * 0.42f, y + cellH * 0.50f, cellH * 0.29f, shape, colors[i]);
            ui.icon(canvas, icons[i], x + cellH * 0.42f, y + cellH * 0.50f, cellH * 0.18f, UiKit.DARK_ON_COLOR);
            ui.text(canvas, names[i], x + cellH * 0.82f, y + cellH * 0.58f, cellH * 0.25f, UiKit.TEXT, Paint.Align.LEFT, true);
        }
        ui.text(canvas, overlayMode ? "右滑回到表盘" : "右滑或按返回键回到表盘", w / 2f, h - unit * 0.025f, unit * 0.030f, UiKit.DIM, Paint.Align.CENTER, false);
    }

    private void drawQuick(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "快捷控制", w * 0.07f, h * 0.16f, unit * 0.060f, UiKit.TEXT, Paint.Align.LEFT, true);
        float cx = w * 0.23f;
        float cy = h * 0.40f;
        ui.ring(canvas, cx, cy, unit * 0.13f, unit * 0.022f, batteryLevel() / 100f, UiKit.SURFACE_HIGH, batteryLevel() < 20 ? UiKit.CORAL : UiKit.PRIMARY, -90f);
        ui.text(canvas, batteryLevel() + "%", cx, cy + unit * 0.025f, unit * 0.060f, UiKit.TEXT, Paint.Align.CENTER, true);
        ui.text(canvas, "电量", cx, cy + unit * 0.085f, unit * 0.031f, UiKit.MUTED, Paint.Align.CENTER, false);

        String[] labels = {"亮度 " + brightnessLevel + "/3", "常显 " + (alwaysOn ? "开" : "关"), "振动 " + (vibrationOn ? "开" : "关"), "守护 已启用"};
        int[] icons = {UiKit.ICON_BOLT, UiKit.ICON_TIMER, UiKit.ICON_BELL, UiKit.ICON_CHECK};
        int[] colors = {UiKit.PEACH, UiKit.PRIMARY, UiKit.CORAL, UiKit.MINT};
        float x0 = w * 0.43f;
        float y0 = h * 0.23f;
        float bw = w * 0.48f;
        float bh = unit * 0.125f;
        for (int i = 0; i < 4; i++) {
            float y = y0 + i * bh * 1.16f;
            quickRects[i].set(x0, y, x0 + bw, y + bh);
            ui.panel(canvas, x0, y, x0 + bw, y + bh, UiKit.SURFACE, i % 2 == 0 ? UiKit.SHAPE_PILL : UiKit.SHAPE_COOKIE, isPressed(KIND_QUICK, i));
            ui.iconBubble(canvas, x0 + bh * 0.42f, y + bh * 0.50f, bh * 0.28f, UiKit.SHAPE_CLOVER, colors[i]);
            ui.icon(canvas, icons[i], x0 + bh * 0.42f, y + bh * 0.50f, bh * 0.17f, UiKit.DARK_ON_COLOR);
            ui.text(canvas, labels[i], x0 + bh * 0.82f, y + bh * 0.61f, bh * 0.24f, UiKit.TEXT, Paint.Align.LEFT, true);
        }
        ui.text(canvas, "下滑返回表盘", w / 2f, h - unit * 0.040f, unit * 0.031f, UiKit.DIM, Paint.Align.CENTER, false);
    }

    private void drawSport(Canvas canvas, float w, float h, float unit, boolean landscape) {
        ui.text(canvas, "户外运动", w * 0.07f, h * 0.16f, unit * 0.058f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, workoutRunning ? "进行中" : (workoutElapsed() > 0 ? "已暂停" : "准备"), w * 0.93f, h * 0.16f, unit * 0.035f, workoutRunning ? UiKit.PRIMARY : UiKit.MUTED, Paint.Align.RIGHT, false);
        ui.text(canvas, formatElapsed(workoutElapsed()), w / 2f, h * (landscape ? 0.43f : 0.37f), unit * (landscape ? 0.165f : 0.15f), UiKit.TEXT, Paint.Align.CENTER, true);

        float metricsY = landscape ? h * 0.55f : h * 0.51f;
        miniMetric(canvas, w * 0.07f, metricsY, w * 0.27f, unit * 0.13f, UiKit.ICON_RUN, "距离", distance() + " KM", UiKit.PRIMARY, 0);
        miniMetric(canvas, w * 0.37f, metricsY, w * 0.27f, unit * 0.13f, UiKit.ICON_TIMER, "配速", pace(), UiKit.PEACH, 1);
        miniMetric(canvas, w * 0.67f, metricsY, w * 0.27f, unit * 0.13f, UiKit.ICON_HEART, "心率", String.valueOf(heartRate()), UiKit.CORAL, 2);

        float bw = w * 0.34f;
        float bh = unit * 0.14f;
        float cx = w / 2f;
        float top = landscape ? h * 0.79f : h * 0.82f;
        sportButton.set(cx - bw / 2f, top, cx + bw / 2f, top + bh);
        int color = workoutRunning ? UiKit.PEACH : UiKit.PRIMARY;
        ui.panel(canvas, sportButton.left, sportButton.top, sportButton.right, sportButton.bottom,
                color, UiKit.SHAPE_FAN, isPressed(KIND_PRIMARY, 0));
        ui.icon(canvas, workoutRunning ? UiKit.ICON_PAUSE : UiKit.ICON_PLAY, cx - bw * 0.24f, sportButton.centerY(), bh * 0.22f, UiKit.DARK_ON_COLOR);
        ui.text(canvas, workoutRunning ? "暂停" : "开始", cx + bw * 0.04f, sportButton.centerY() + bh * 0.10f, bh * 0.31f, UiKit.DARK_ON_COLOR, Paint.Align.CENTER, true);
        ui.text(canvas, "长按按钮清零", w / 2f, h - unit * 0.025f, unit * 0.029f, UiKit.DIM, Paint.Align.CENTER, false);
    }

    private void drawHealth(Canvas canvas, float w, float h, float unit, boolean landscape) {
        ui.text(canvas, "健康", w * 0.07f, h * 0.16f, unit * 0.058f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, "实时监测", w * 0.93f, h * 0.16f, unit * 0.035f, UiKit.MUTED, Paint.Align.RIGHT, false);

        float heartX = landscape ? w * 0.27f : w * 0.5f;
        float heartY = landscape ? h * 0.47f : h * 0.37f;
        ui.iconBubble(canvas, heartX - unit * 0.11f, heartY - unit * 0.06f, unit * 0.075f, UiKit.SHAPE_CLOVER, UiKit.CORAL);
        ui.icon(canvas, UiKit.ICON_HEART, heartX - unit * 0.11f, heartY - unit * 0.06f, unit * 0.045f, UiKit.DARK_ON_COLOR);
        ui.text(canvas, String.valueOf(heartRate()), heartX, heartY, unit * 0.16f, UiKit.TEXT, landscape ? Paint.Align.LEFT : Paint.Align.CENTER, true);
        ui.text(canvas, "BPM", heartX, heartY + unit * 0.07f, unit * 0.035f, UiKit.MUTED, landscape ? Paint.Align.LEFT : Paint.Align.CENTER, false);
        drawEcgLine(canvas, w * 0.07f, h * 0.62f, landscape ? w * 0.49f : w * 0.93f, h * 0.62f, unit, UiKit.CORAL);

        if (landscape) {
            miniMetric(canvas, w * 0.58f, h * 0.25f, w * 0.31f, unit * 0.13f, UiKit.ICON_MOON, "睡眠", "7H 24M", UiKit.PEACH, 0);
            miniMetric(canvas, w * 0.58f, h * 0.25f + unit * 0.16f, w * 0.31f, unit * 0.13f, UiKit.ICON_BREATH, "血氧", "98%", UiKit.MINT, 1);
            miniMetric(canvas, w * 0.58f, h * 0.25f + unit * 0.32f, w * 0.31f, unit * 0.13f, UiKit.ICON_BOLT, "压力", "低", UiKit.PRIMARY, 2);
        } else {
            miniMetric(canvas, w * 0.07f, h * 0.68f, w * 0.27f, unit * 0.12f, UiKit.ICON_MOON, "睡眠", "7H24", UiKit.PEACH, 0);
            miniMetric(canvas, w * 0.37f, h * 0.68f, w * 0.27f, unit * 0.12f, UiKit.ICON_BREATH, "血氧", "98%", UiKit.MINT, 1);
            miniMetric(canvas, w * 0.67f, h * 0.68f, w * 0.27f, unit * 0.12f, UiKit.ICON_BOLT, "压力", "低", UiKit.PRIMARY, 2);
        }
    }

    private void drawEcgLine(Canvas canvas, float left, float centerY, float right, float unused, float unit, int color) {
        ui.paint.reset();
        ui.paint.setAntiAlias(true);
        ui.paint.setStyle(Paint.Style.STROKE);
        ui.paint.setStrokeWidth(unit * 0.007f);
        ui.paint.setStrokeCap(Paint.Cap.ROUND);
        ui.paint.setColor(color);
        ui.path.reset();
        float width = right - left;
        float phase = (System.currentTimeMillis() % 1800L) / 1800f;
        ui.path.moveTo(left, centerY);
        for (int i = 0; i <= 48; i++) {
            float t = i / 48f;
            float x = left + width * t;
            float local = (t + phase) % 1f;
            float y = centerY;
            if (local > 0.43f && local < 0.48f) y -= unit * 0.020f;
            if (local >= 0.48f && local < 0.52f) y += unit * 0.058f;
            if (local >= 0.52f && local < 0.56f) y -= unit * 0.040f;
            ui.path.lineTo(x, y);
        }
        canvas.drawPath(ui.path, ui.paint);
        ui.paint.setStyle(Paint.Style.FILL);
    }

    private void drawSettings(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "设置", w * 0.07f, h * 0.16f, unit * 0.060f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, "系统", w * 0.93f, h * 0.16f, unit * 0.035f, UiKit.MUTED, Paint.Align.RIGHT, false);

        String[] titles = {"表盘样式", "运动目标", "全天候显示", "系统守护", "关于本机"};
        String[] faces = {"数字表盘", "经典指针", "训练表盘"};
        String[] values = {faces[faceIndex], stepGoal + " 步", alwaysOn ? "开启" : "关闭", "已启用", "SW-502"};
        int[] accents = {UiKit.PRIMARY, UiKit.PEACH, UiKit.CORAL, UiKit.MINT, UiKit.TEXT};

        float rowH = unit * 0.125f;
        float startY = h * 0.22f;
        for (int i = 0; i < 5; i++) {
            float x = w * 0.065f;
            float y = startY + i * rowH * 1.08f;
            float width = w * 0.87f;
            settingRows[i].set(x, y, x + width, y + rowH);
            ui.panel(canvas, x, y, x + width, y + rowH, i % 2 == 0 ? UiKit.SURFACE : UiKit.SURFACE_SOFT,
                    i % 3 == 0 ? UiKit.SHAPE_COOKIE : UiKit.SHAPE_PILL, isPressed(KIND_SETTING, i));
            ui.iconBubble(canvas, x + rowH * 0.42f, y + rowH * 0.50f, rowH * 0.24f,
                    i % 2 == 0 ? UiKit.SHAPE_COOKIE : UiKit.SHAPE_CLOVER, accents[i]);
            ui.text(canvas, titles[i], x + rowH * 0.78f, y + rowH * 0.61f, rowH * 0.25f, UiKit.TEXT, Paint.Align.LEFT, true);
            ui.text(canvas, values[i], x + width - rowH * 0.22f, y + rowH * 0.60f, rowH * 0.22f, UiKit.MUTED, Paint.Align.RIGHT, false);
        }
    }

    private void drawAbout(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "关于本机", w * 0.07f, h * 0.16f, unit * 0.060f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.iconBubble(canvas, w / 2f, h * 0.30f, unit * 0.085f, UiKit.SHAPE_CLOVER, UiKit.PRIMARY);
        ui.icon(canvas, UiKit.ICON_BOLT, w / 2f, h * 0.30f, unit * 0.050f, UiKit.DARK_ON_COLOR);
        ui.text(canvas, "SW-502 Ultra", w / 2f, h * 0.45f, unit * 0.070f, UiKit.TEXT, Paint.Align.CENTER, true);
        ui.text(canvas, "MotionOS 2.0 · Expressive", w / 2f, h * 0.53f, unit * 0.039f, UiKit.MUTED, Paint.Align.CENTER, false);

        float rowW = w * 0.72f;
        float rowH = unit * 0.115f;
        float left = w / 2f - rowW / 2f;
        float top = h * 0.61f;
        versionRow.set(left, top, left + rowW, top + rowH);
        ui.panel(canvas, left, top, left + rowW, top + rowH, UiKit.SURFACE, UiKit.SHAPE_COOKIE, false);
        ui.text(canvas, "版本", left + unit * 0.06f, top + rowH * 0.61f, unit * 0.038f, UiKit.MUTED, Paint.Align.LEFT, false);
        ui.text(canvas, "2.0.408502", left + rowW - unit * 0.06f, top + rowH * 0.61f, unit * 0.038f, UiKit.TEXT, Paint.Align.RIGHT, true);
        ui.text(canvas, overlayMode ? "右滑回到设置" : "按返回键回到设置", w / 2f, h * 0.88f, unit * 0.031f, UiKit.DIM, Paint.Align.CENTER, false);
    }

    private void drawTimer(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "计时器", w * 0.07f, h * 0.16f, unit * 0.060f, UiKit.TEXT, Paint.Align.LEFT, true);
        long remaining = timerRemaining();
        boolean finished = timerRunning && remaining <= 0;
        ui.text(canvas, formatElapsed(Math.max(0, remaining)), w / 2f, h * 0.43f, unit * 0.155f,
                finished ? UiKit.CORAL : UiKit.TEXT, Paint.Align.CENTER, true);
        ui.text(canvas, timerRunning ? (finished ? "时间到" : "倒计时进行中") : "选择时长后开始", w / 2f, h * 0.52f, unit * 0.036f, UiKit.MUTED, Paint.Align.CENTER, false);

        float controlR = unit * 0.10f;
        float cy = h * 0.66f;
        timerRects[0].set(w * 0.15f, cy - controlR, w * 0.15f + controlR * 2f, cy + controlR);
        timerRects[1].set(w * 0.68f, cy - controlR, w * 0.68f + controlR * 2f, cy + controlR);
        ui.panel(canvas, timerRects[0].left, timerRects[0].top, timerRects[0].right, timerRects[0].bottom,
                UiKit.SURFACE_HIGH, UiKit.SHAPE_CLOVER, isPressed(KIND_TIMER, 0));
        ui.panel(canvas, timerRects[1].left, timerRects[1].top, timerRects[1].right, timerRects[1].bottom,
                UiKit.SURFACE_HIGH, UiKit.SHAPE_CLOVER, isPressed(KIND_TIMER, 1));
        ui.text(canvas, "−", timerRects[0].centerX(), cy + unit * 0.035f, unit * 0.085f, UiKit.TEXT, Paint.Align.CENTER, true);
        ui.text(canvas, "+", timerRects[1].centerX(), cy + unit * 0.035f, unit * 0.075f, UiKit.TEXT, Paint.Align.CENTER, true);

        float bw = w * 0.32f;
        float bh = unit * 0.13f;
        timerRects[2].set(w / 2f - bw / 2f, h * 0.80f, w / 2f + bw / 2f, h * 0.80f + bh);
        ui.panel(canvas, timerRects[2].left, timerRects[2].top, timerRects[2].right, timerRects[2].bottom,
                timerRunning ? UiKit.PEACH : UiKit.PRIMARY, UiKit.SHAPE_FAN, isPressed(KIND_TIMER, 2));
        ui.text(canvas, timerRunning ? "暂停" : "开始", timerRects[2].centerX(), timerRects[2].centerY() + bh * 0.11f,
                bh * 0.30f, UiKit.DARK_ON_COLOR, Paint.Align.CENTER, true);
    }

    private void drawStopwatch(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "秒表", w * 0.07f, h * 0.16f, unit * 0.060f, UiKit.TEXT, Paint.Align.LEFT, true);
        ui.text(canvas, formatElapsed(stopwatchElapsed()), w / 2f, h * 0.45f, unit * 0.165f, UiKit.TEXT, Paint.Align.CENTER, true);
        ui.text(canvas, stopwatchRunning ? "计时时中" : (stopwatchElapsed() > 0 ? "已暂停" : "准备"), w / 2f, h * 0.54f, unit * 0.036f, UiKit.MUTED, Paint.Align.CENTER, false);

        float bw = w * 0.30f;
        float bh = unit * 0.13f;
        stopwatchRects[0].set(w * 0.16f, h * 0.73f, w * 0.16f + bw, h * 0.73f + bh);
        stopwatchRects[1].set(w * 0.54f, h * 0.73f, w * 0.54f + bw, h * 0.73f + bh);
        ui.panel(canvas, stopwatchRects[0].left, stopwatchRects[0].top, stopwatchRects[0].right, stopwatchRects[0].bottom,
                stopwatchRunning ? UiKit.PEACH : UiKit.PRIMARY, UiKit.SHAPE_FAN, isPressed(KIND_STOPWATCH, 0));
        ui.panel(canvas, stopwatchRects[1].left, stopwatchRects[1].top, stopwatchRects[1].right, stopwatchRects[1].bottom,
                UiKit.SURFACE_HIGH, UiKit.SHAPE_COOKIE, isPressed(KIND_STOPWATCH, 1));
        ui.text(canvas, stopwatchRunning ? "暂停" : "开始", stopwatchRects[0].centerX(), stopwatchRects[0].centerY() + bh * 0.10f, bh * 0.29f,
                stopwatchRunning ? UiKit.DARK_ON_COLOR : UiKit.DARK_ON_COLOR, Paint.Align.CENTER, true);
        ui.text(canvas, "清零", stopwatchRects[1].centerX(), stopwatchRects[1].centerY() + bh * 0.10f, bh * 0.29f, UiKit.TEXT, Paint.Align.CENTER, true);
    }

    private void drawFlashlight(Canvas canvas, float w, float h, float unit) {
        canvas.drawColor(0xFFF6F1C8);
        ui.text(canvas, "手电筒", w / 2f, h * 0.44f, unit * 0.085f, 0xFF302C12, Paint.Align.CENTER, true);
        ui.text(canvas, overlayMode ? "点击退出" : "点击或按返回键退出", w / 2f, h * 0.55f, unit * 0.040f, 0xFF6A6334, Paint.Align.CENTER, false);
    }

    private void drawBreathe(Canvas canvas, float w, float h, float unit) {
        ui.text(canvas, "呼吸训练", w * 0.07f, h * 0.16f, unit * 0.060f, UiKit.TEXT, Paint.Align.LEFT, true);
        float phase = (System.currentTimeMillis() % 8000L) / 8000f;
        boolean inhale = phase < 0.5f;
        float local = inhale ? phase * 2f : (phase - 0.5f) * 2f;
        float eased = inhale ? local : 1f - local;
        float radius = unit * (0.10f + eased * 0.09f);
        float cx = w / 2f;
        float cy = h * 0.53f;
        ui.paint.reset();
        ui.paint.setAntiAlias(true);
        ui.paint.setStyle(Paint.Style.FILL);
        ui.paint.setColor(UiKit.MINT);
        ui.paint.setAlpha(32);
        canvas.drawCircle(cx, cy, radius * 1.50f, ui.paint);
        ui.paint.setAlpha(82);
        canvas.drawCircle(cx, cy, radius * 1.18f, ui.paint);
        ui.paint.setAlpha(255);
        canvas.drawCircle(cx, cy, radius * 0.78f, ui.paint);
        ui.text(canvas, inhale ? "吸气" : "呼气", cx, cy + unit * 0.018f, unit * 0.052f, UiKit.DARK_ON_COLOR, Paint.Align.CENTER, true);
        ui.text(canvas, "跟随圆球节奏 · 1 分钟", cx, h * 0.82f, unit * 0.033f, UiKit.MUTED, Paint.Align.CENTER, false);
    }

    private void drawSetup(Canvas canvas, float w, float h, float unit) {
        ui.iconBubble(canvas, w / 2f, h * 0.25f, unit * 0.10f, UiKit.SHAPE_CLOVER, UiKit.PRIMARY);
        ui.icon(canvas, UiKit.ICON_PLAY, w / 2f, h * 0.25f, unit * 0.055f, UiKit.DARK_ON_COLOR);
        ui.text(canvas, "MotionOS 初始化", w / 2f, h * 0.45f, unit * 0.068f, UiKit.TEXT, Paint.Align.CENTER, true);
        ui.text(canvas, "启用上层显示后，手表界面将保持完整运行", w / 2f, h * 0.535f, unit * 0.038f, UiKit.MUTED, Paint.Align.CENTER, false);
        ui.text(canvas, "请允许“显示在其他应用上层”", w / 2f, h * 0.59f, unit * 0.038f, UiKit.MUTED, Paint.Align.CENTER, false);

        float bw = w * 0.54f;
        float bh = unit * 0.13f;
        setupButton.set(w / 2f - bw / 2f, h * 0.69f, w / 2f + bw / 2f, h * 0.69f + bh);
        ui.panel(canvas, setupButton.left, setupButton.top, setupButton.right, setupButton.bottom,
                UiKit.PRIMARY, UiKit.SHAPE_FAN, pressedTarget != TARGET_NONE);
        ui.text(canvas, "开启系统守护", setupButton.centerX(), setupButton.centerY() + bh * 0.10f,
                bh * 0.29f, UiKit.DARK_ON_COLOR, Paint.Align.CENTER, true);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                downAt = event.getEventTime();
                pressedTarget = targetAt(event.getX(), event.getY());
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressedTarget = TARGET_NONE;
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                float x = event.getX();
                float y = event.getY();
                float dx = x - downX;
                float dy = y - downY;
                long duration = event.getEventTime() - downAt;
                int target = pressedTarget;
                pressedTarget = TARGET_NONE;

                if (setupRequired) {
                    if (setupButton.contains(x, y) && permissionRequestListener != null) {
                        permissionRequestListener.onPermissionRequested();
                    }
                    invalidate();
                    return true;
                }

                boolean horizontal = Math.abs(dx) > 66 && Math.abs(dx) > Math.abs(dy) * 1.18f;
                boolean vertical = Math.abs(dy) > 66 && Math.abs(dy) > Math.abs(dx) * 1.18f;
                if (horizontal || vertical) {
                    handleSwipe(dx, dy);
                } else if (Math.hypot(dx, dy) < 34) {
                    activateTarget(target, x, y, duration);
                }
                invalidate();
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void handleSwipe(float dx, float dy) {
        if (page == PAGE_WATCH) {
            if (Math.abs(dx) > Math.abs(dy)) {
                if (dx < 0) changePage(PAGE_NOTIFICATIONS, 1f, 0f);
                else changePage(PAGE_CARDS, -1f, 0f);
            } else {
                if (dy > 0) changePage(PAGE_APPS, 0f, -1f);
                else changePage(PAGE_QUICK, 0f, 1f);
            }
            return;
        }

        if (page == PAGE_NOTIFICATIONS && dx > 0) {
            goHome();
        } else if (page == PAGE_CARDS) {
            if (dx < 0) {
                goHome();
            } else if (Math.abs(dy) > Math.abs(dx)) {
                cardIndex = (cardIndex + (dy < 0 ? 1 : 3)) % 4;
            }
        } else if (page == PAGE_APPS && (dx > 0 || dy < 0)) {
            goHome();
        } else if (page == PAGE_QUICK && dy > 0) {
            goHome();
        } else if (page != PAGE_WATCH && dx > 0) {
            goHome();
        }
    }

    private int targetAt(float x, float y) {
        if (page == PAGE_APPS) {
            for (int i = 0; i < appRects.length; i++) if (appRects[i].contains(x, y)) return KIND_APP * 100 + i;
        } else if (page == PAGE_SETTINGS) {
            for (int i = 0; i < settingRows.length; i++) if (settingRows[i].contains(x, y)) return KIND_SETTING * 100 + i;
        } else if (page == PAGE_CARDS && cardRect.contains(x, y)) {
            return KIND_CARD * 100;
        } else if (page == PAGE_SPORT && sportButton.contains(x, y)) {
            return KIND_PRIMARY * 100;
        } else if (page == PAGE_QUICK) {
            for (int i = 0; i < quickRects.length; i++) if (quickRects[i].contains(x, y)) return KIND_QUICK * 100 + i;
        } else if (page == PAGE_TIMER) {
            for (int i = 0; i < timerRects.length; i++) if (timerRects[i].contains(x, y)) return KIND_TIMER * 100 + i;
        } else if (page == PAGE_STOPWATCH) {
            for (int i = 0; i < stopwatchRects.length; i++) if (stopwatchRects[i].contains(x, y)) return KIND_STOPWATCH * 100 + i;
        }
        return TARGET_NONE;
    }

    private boolean isPressed(int kind, int index) {
        return pressedTarget == kind * 100 + index;
    }

    private void activateTarget(int target, float x, float y, long duration) {
        if (target != TARGET_NONE) {
            int kind = target / 100;
            int index = target % 100;
            if (kind == KIND_APP) activateApp(index);
            else if (kind == KIND_SETTING) activateSetting(index);
            else if (kind == KIND_CARD) activateCard();
            else if (kind == KIND_PRIMARY) activateSport(duration);
            else if (kind == KIND_QUICK) activateQuick(index);
            else if (kind == KIND_TIMER) activateTimer(index);
            else if (kind == KIND_STOPWATCH) activateStopwatch(index);
            return;
        }
        if (page == PAGE_ABOUT && versionRow.contains(x, y)) {
            handleVersionTap();
        } else if (page == PAGE_FLASHLIGHT) {
            goHome();
        }
    }

    private void activateApp(int index) {
        if (index == 0) changePage(PAGE_TIMER, 1f, 0f);
        else if (index == 1) changePage(PAGE_STOPWATCH, 1f, 0f);
        else if (index == 2) changePage(PAGE_FLASHLIGHT, 1f, 0f);
        else if (index == 3) changePage(PAGE_BREATHE, 1f, 0f);
        else if (index == 4) changePage(PAGE_SPORT, 1f, 0f);
        else if (index == 5) changePage(PAGE_SETTINGS, 1f, 0f);
    }

    private void activateCard() {
        if (cardIndex == 0 || cardIndex == 3) changePage(PAGE_SPORT, 1f, 0f);
        else changePage(PAGE_HEALTH, 1f, 0f);
    }

    private void activateSport(long duration) {
        if (duration > 650) resetWorkout();
        else toggleWorkout();
    }

    private void activateQuick(int index) {
        if (index == 0) brightnessLevel = brightnessLevel % 3 + 1;
        else if (index == 1) {
            alwaysOn = !alwaysOn;
            ShellState.setAlwaysOn(getContext(), alwaysOn);
        } else if (index == 2) vibrationOn = !vibrationOn;
        else Toast.makeText(getContext(), "系统守护处于开启状态", Toast.LENGTH_SHORT).show();
    }

    private void activateSetting(int index) {
        if (index == 0) {
            faceIndex = (faceIndex + 1) % 3;
            ShellState.setFaceIndex(getContext(), faceIndex);
        } else if (index == 1) {
            int[] goals = {6000, 8000, 10000, 12000};
            int current = 0;
            for (int i = 0; i < goals.length; i++) if (goals[i] == stepGoal) current = i;
            stepGoal = goals[(current + 1) % goals.length];
            ShellState.setStepGoal(getContext(), stepGoal);
        } else if (index == 2) {
            alwaysOn = !alwaysOn;
            ShellState.setAlwaysOn(getContext(), alwaysOn);
        } else if (index == 3) {
            Toast.makeText(getContext(), "系统守护处于开启状态", Toast.LENGTH_SHORT).show();
        } else if (index == 4) {
            changePage(PAGE_ABOUT, 1f, 0f);
        }
    }

    private void handleVersionTap() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastVersionTapAt > 3500) versionTaps = 0;
        lastVersionTapAt = now;
        versionTaps++;
        int remaining = 7 - versionTaps;
        if (remaining <= 0) {
            versionTaps = 0;
            if (exitListener != null) exitListener.onExitRequested();
        } else if (remaining <= 3) {
            Toast.makeText(getContext(), "再点击 " + remaining + " 次退出系统守护", Toast.LENGTH_SHORT).show();
        }
    }

    private void activateTimer(int index) {
        int[] presets = {60_000, 180_000, 300_000, 600_000};
        if (index == 0 && !timerRunning) {
            timerPresetIndex = (timerPresetIndex + presets.length - 1) % presets.length;
            timerPausedRemaining = presets[timerPresetIndex];
        } else if (index == 1 && !timerRunning) {
            timerPresetIndex = (timerPresetIndex + 1) % presets.length;
            timerPausedRemaining = presets[timerPresetIndex];
        } else if (index == 2) {
            long now = SystemClock.elapsedRealtime();
            if (timerRunning) {
                timerPausedRemaining = Math.max(0, timerEndAt - now);
                timerRunning = false;
            } else {
                timerEndAt = now + timerPausedRemaining;
                timerRunning = true;
            }
        }
    }

    private long timerRemaining() {
        if (!timerRunning) return timerPausedRemaining;
        long remaining = timerEndAt - SystemClock.elapsedRealtime();
        if (remaining <= 0) return 0;
        return remaining;
    }

    private void activateStopwatch(int index) {
        if (index == 0) {
            long now = SystemClock.elapsedRealtime();
            if (stopwatchRunning) {
                stopwatchAccumulated += now - stopwatchStartedAt;
                stopwatchRunning = false;
            } else {
                stopwatchStartedAt = now;
                stopwatchRunning = true;
            }
        } else {
            stopwatchRunning = false;
            stopwatchAccumulated = 0;
        }
    }

    private long stopwatchElapsed() {
        long elapsed = stopwatchAccumulated;
        if (stopwatchRunning) elapsed += SystemClock.elapsedRealtime() - stopwatchStartedAt;
        return elapsed;
    }

    private void toggleWorkout() {
        long now = SystemClock.elapsedRealtime();
        if (workoutRunning) {
            workoutAccumulated += now - workoutStartedAt;
            workoutRunning = false;
        } else {
            workoutStartedAt = now;
            workoutRunning = true;
        }
    }

    private void resetWorkout() {
        workoutRunning = false;
        workoutAccumulated = 0;
        workoutStartedAt = 0;
    }

    private long workoutElapsed() {
        long elapsed = workoutAccumulated;
        if (workoutRunning) elapsed += SystemClock.elapsedRealtime() - workoutStartedAt;
        return elapsed;
    }

    private String formatElapsed(long millis) {
        long totalSeconds = millis / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds / 60) % 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    private String distance() {
        double km = workoutElapsed() / 3600000.0 * 8.4;
        return String.format(Locale.US, "%.2f", km);
    }

    private String pace() {
        double km = workoutElapsed() / 3600000.0 * 8.4;
        if (km < 0.01) return "--:--";
        double minutesPerKm = workoutElapsed() / 60000.0 / km;
        int minutes = (int) minutesPerKm;
        int seconds = (int) Math.round((minutesPerKm - minutes) * 60);
        if (seconds == 60) {
            minutes++;
            seconds = 0;
        }
        return String.format(Locale.US, "%d:%02d", minutes, seconds);
    }

    private int calories() {
        double km = workoutElapsed() / 3600000.0 * 8.4;
        return (int) Math.round(km * 62) + fakeSteps() / 120;
    }

    private int fakeSteps() {
        int passive = 4380 + (int) ((System.currentTimeMillis() / 60000L) % 700L);
        int active = (int) (workoutElapsed() / 60000.0 * 145.0);
        return passive + active;
    }

    private float stepProgress() {
        return fakeSteps() / (float) Math.max(1, stepGoal);
    }

    private int heartRate() {
        double wave = Math.sin(System.currentTimeMillis() / 4200.0) * 4.0;
        int base = workoutRunning ? 122 : 72;
        return (int) Math.round(base + wave);
    }

    private String timeText() {
        return DateFormat.format("HH:mm", System.currentTimeMillis()).toString();
    }

    private String secondsText() {
        return DateFormat.format("ss", System.currentTimeMillis()).toString();
    }

    private String dateText() {
        Calendar calendar = Calendar.getInstance();
        String[] week = {"日", "一", "二", "三", "四", "五", "六"};
        return (calendar.get(Calendar.MONTH) + 1) + "月" + calendar.get(Calendar.DAY_OF_MONTH) + "日 周" + week[calendar.get(Calendar.DAY_OF_WEEK) - 1];
    }

    private int batteryLevel() {
        BatteryManager manager = (BatteryManager) getContext().getSystemService(Context.BATTERY_SERVICE);
        if (manager != null) {
            int capacity = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if (capacity >= 0 && capacity <= 100) return capacity;
        }
        Intent battery = getContext().registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) return 100;
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return level < 0 || scale <= 0 ? 100 : Math.round(level * 100f / scale);
    }
}

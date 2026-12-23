package com.silverwhale.motionshell;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

import java.util.Locale;

final class ShellView extends View {
    interface PermissionRequestListener {
        void onPermissionRequested();
    }

    interface ExitListener {
        void onExitRequested();
    }

    private static final int PAGE_WATCH = 0;
    private static final int PAGE_SPORT = 1;
    private static final int PAGE_HEALTH = 2;
    private static final int PAGE_SETTINGS = 3;
    private static final int PAGE_COUNT = 4;

    private static final int BG = 0xFF050705;
    private static final int PANEL = 0xFF11170E;
    private static final int PANEL_ALT = 0xFF182012;
    private static final int TEXT = 0xFFF2F3E8;
    private static final int MUTED = 0xFF899078;
    private static final int DIM = 0xFF59634C;
    private static final int LIME = 0xFFC7F04A;
    private static final int AMBER = 0xFFF2A33C;
    private static final int RED = 0xFFFF665C;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF setupButton = new RectF();
    private final RectF sportButton = new RectF();
    private final RectF versionRow = new RectF();
    private final RectF[] settingRows = new RectF[] {
            new RectF(), new RectF(), new RectF(), new RectF(), new RectF()
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            invalidate();
            handler.postDelayed(this, 1000);
        }
    };

    private PermissionRequestListener permissionRequestListener;
    private ExitListener exitListener;
    private boolean setupRequired;
    private boolean aboutOpen;
    private int page = PAGE_WATCH;

    private int faceIndex;
    private int stepGoal;
    private boolean alwaysOn;

    private boolean workoutRunning;
    private long workoutStartedAt;
    private long workoutAccumulated;

    private float downX;
    private float downY;
    private long downAt;
    private int versionTaps;
    private long lastVersionTapAt;

    ShellView(Context context) {
        super(context);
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

    void setSetupRequired(boolean required) {
        if (setupRequired != required) {
            setupRequired = required;
            invalidate();
        }
    }

    void handleBack() {
        if (setupRequired) return;
        if (aboutOpen) {
            aboutOpen = false;
        } else if (page != PAGE_WATCH) {
            page = PAGE_WATCH;
        }
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.post(ticker);
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacks(ticker);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float unit = Math.min(w, h);
        boolean landscape = w > h * 1.08f;

        canvas.drawColor(BG);
        drawTerrain(canvas, w, h, unit);

        if (setupRequired) {
            drawSetup(canvas, w, h, unit);
            return;
        }

        drawStatusBar(canvas, w, h, unit);
        if (aboutOpen) {
            drawAbout(canvas, w, h, unit);
            return;
        }

        switch (page) {
            case PAGE_SPORT:
                drawSport(canvas, w, h, unit, landscape);
                break;
            case PAGE_HEALTH:
                drawHealth(canvas, w, h, unit, landscape);
                break;
            case PAGE_SETTINGS:
                drawSettings(canvas, w, h, unit);
                break;
            case PAGE_WATCH:
            default:
                drawWatchFace(canvas, w, h, unit, landscape);
                break;
        }
        drawNavigationDots(canvas, w, h, unit);
        drawCornerBrackets(canvas, w, h, unit);
    }

    private void drawTerrain(Canvas canvas, float w, float h, float unit) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, unit * 0.0035f));
        paint.setColor(0xFF141D10);
        for (int i = -4; i < 11; i++) {
            float x = i * w * 0.13f;
            path.reset();
            path.moveTo(x, h + 8);
            path.lineTo(x + w * 0.46f, -8);
            canvas.drawPath(path, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF0B1009);
        path.reset();
        path.moveTo(w * 0.78f, 0);
        path.lineTo(w, 0);
        path.lineTo(w, h * 0.19f);
        path.lineTo(w * 0.88f, h * 0.31f);
        path.close();
        canvas.drawPath(path, paint);

        paint.setColor(0x331B2814);
        canvas.drawCircle(w * 0.92f, h * 0.82f, unit * 0.24f, paint);
    }

    private void drawStatusBar(Canvas canvas, float w, float h, float unit) {
        float baseline = unit * 0.074f;
        float pad = unit * 0.045f;
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.043f);
        paint.setColor(LIME);
        canvas.drawText("SPORT OS", pad, baseline, paint);

        paint.setColor(MUTED);
        paint.setFakeBoldText(false);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(DateFormat.format("HH:mm", System.currentTimeMillis()).toString(), w / 2f, baseline, paint);
        paint.setTextAlign(Paint.Align.LEFT);

        float bx = w - pad - unit * 0.105f;
        float by = baseline - unit * 0.036f;
        float bw = unit * 0.092f;
        float bh = unit * 0.04f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, unit * 0.005f));
        paint.setColor(TEXT);
        canvas.drawRoundRect(new RectF(bx, by, bx + bw, by + bh), bh * 0.22f, bh * 0.22f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(batteryLevel() < 20 ? RED : LIME);
        float fillWidth = bw * batteryLevel() / 100f;
        canvas.drawRect(bx + 2, by + 2, bx + Math.max(3f, fillWidth) - 2, by + bh - 2, paint);
        canvas.drawRect(bx + bw + 2, by + bh * 0.28f, bx + bw + unit * 0.012f, by + bh * 0.72f, paint);

        float signalX = bx - unit * 0.08f;
        paint.setColor(MUTED);
        for (int i = 0; i < 4; i++) {
            float barH = unit * (0.012f + i * 0.007f);
            canvas.drawRect(signalX + i * unit * 0.014f, baseline - barH,
                    signalX + i * unit * 0.014f + unit * 0.008f, baseline, paint);
        }
    }

    private void drawWatchFace(Canvas canvas, float w, float h, float unit, boolean landscape) {
        if (faceIndex == 1) {
            drawAnalogFace(canvas, w, h, unit, landscape);
        } else if (faceIndex == 2) {
            drawTrainingFace(canvas, w, h, unit, landscape);
        } else {
            drawDigitalFace(canvas, w, h, unit, landscape);
        }
    }

    private void drawDigitalFace(Canvas canvas, float w, float h, float unit, boolean landscape) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);

        float timeY = landscape ? h * 0.47f : h * 0.34f;
        float timeX = landscape ? w * 0.09f : w * 0.5f;
        paint.setColor(TEXT);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * (landscape ? 0.225f : 0.215f));
        String time = DateFormat.format("HH:mm", System.currentTimeMillis()).toString();
        if (!landscape) paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(time, timeX, timeY, paint);
        float timeWidth = paint.measureText(time);

        paint.setTextSize(unit * 0.064f);
        paint.setColor(LIME);
        String seconds = DateFormat.format("ss", System.currentTimeMillis()).toString();
        if (landscape) {
            canvas.drawText(seconds, timeX + timeWidth + unit * 0.025f, timeY, paint);
        } else {
            canvas.drawText(seconds, w * 0.68f, timeY, paint);
        }

        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(false);
        paint.setColor(MUTED);
        paint.setTextSize(unit * 0.048f);
        String date = DateFormat.format("M月d日 E", System.currentTimeMillis()).toString();
        if (landscape) {
            canvas.drawText(date + "  ·  户外运动", timeX, timeY + unit * 0.08f, paint);
        } else {
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(date + "  ·  户外运动", w / 2f, timeY + unit * 0.078f, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }

        if (landscape) {
            float x = w * 0.69f;
            float top = h * 0.24f;
            drawVerticalMetric(canvas, x, top, w * 0.22f, unit * 0.13f, "步数", String.valueOf(fakeSteps()), stepProgress(), LIME);
            drawVerticalMetric(canvas, x, top + unit * 0.15f, w * 0.22f, unit * 0.13f, "心率", heartRate() + " BPM", 0.58f, AMBER);
            drawVerticalMetric(canvas, x, top + unit * 0.30f, w * 0.22f, unit * 0.13f, "电量", batteryLevel() + "%", batteryLevel() / 100f, TEXT);
        } else {
            float y = h * 0.68f;
            drawSlashMetric(canvas, w * 0.07f, y, w * 0.27f, unit * 0.12f, "步数", String.valueOf(fakeSteps()), LIME);
            drawSlashMetric(canvas, w * 0.37f, y, w * 0.27f, unit * 0.12f, "心率", heartRate() + "", AMBER);
            drawSlashMetric(canvas, w * 0.67f, y, w * 0.27f, unit * 0.12f, "电量", batteryLevel() + "%", TEXT);
        }
    }

    private void drawAnalogFace(Canvas canvas, float w, float h, float unit, boolean landscape) {
        float cx = landscape ? w * 0.34f : w * 0.5f;
        float cy = landscape ? h * 0.53f : h * 0.43f;
        float radius = unit * 0.285f;

        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(unit * 0.012f);
        paint.setColor(PANEL_ALT);
        canvas.drawCircle(cx, cy, radius, paint);

        for (int i = 0; i < 60; i++) {
            double angle = Math.toRadians(i * 6 - 90);
            boolean major = i % 5 == 0;
            float inner = radius * (major ? 0.84f : 0.91f);
            float outer = radius * 0.97f;
            paint.setStrokeWidth(major ? unit * 0.009f : unit * 0.0035f);
            paint.setColor(major ? LIME : DIM);
            canvas.drawLine(
                    cx + (float) Math.cos(angle) * inner,
                    cy + (float) Math.sin(angle) * inner,
                    cx + (float) Math.cos(angle) * outer,
                    cy + (float) Math.sin(angle) * outer,
                    paint);
        }

        long now = System.currentTimeMillis();
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(now);
        float minute = cal.get(java.util.Calendar.MINUTE) + cal.get(java.util.Calendar.SECOND) / 60f;
        float hour = (cal.get(java.util.Calendar.HOUR) % 12) + minute / 60f;
        float second = cal.get(java.util.Calendar.SECOND);

        drawHand(canvas, cx, cy, hour * 30f - 90f, radius * 0.48f, unit * 0.018f, TEXT);
        drawHand(canvas, cx, cy, minute * 6f - 90f, radius * 0.68f, unit * 0.011f, LIME);
        drawHand(canvas, cx, cy, second * 6f - 90f, radius * 0.78f, unit * 0.005f, AMBER);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(BG);
        canvas.drawCircle(cx, cy, unit * 0.025f, paint);
        paint.setColor(LIME);
        canvas.drawCircle(cx, cy, unit * 0.012f, paint);

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.052f);
        paint.setColor(TEXT);
        canvas.drawText(DateFormat.format("HH:mm", now).toString(), cx, cy + radius * 0.56f, paint);

        float metricsX = landscape ? w * 0.64f : w * 0.12f;
        float metricsY = landscape ? h * 0.30f : h * 0.72f;
        if (landscape) {
            drawVerticalMetric(canvas, metricsX, metricsY, w * 0.25f, unit * 0.13f, "步数", String.valueOf(fakeSteps()), stepProgress(), LIME);
            drawVerticalMetric(canvas, metricsX, metricsY + unit * 0.15f, w * 0.25f, unit * 0.13f, "心率", heartRate() + " BPM", 0.58f, AMBER);
        } else {
            drawSlashMetric(canvas, metricsX, metricsY, w * 0.34f, unit * 0.11f, "步数", String.valueOf(fakeSteps()), LIME);
            drawSlashMetric(canvas, metricsX + w * 0.39f, metricsY, w * 0.34f, unit * 0.11f, "心率", heartRate() + "", AMBER);
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawTrainingFace(Canvas canvas, float w, float h, float unit, boolean landscape) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);

        float titleY = h * 0.19f;
        paint.setColor(LIME);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.048f);
        canvas.drawText("TRAINING MODE", w * 0.08f, titleY, paint);

        paint.setColor(TEXT);
        paint.setTextSize(unit * (landscape ? 0.19f : 0.17f));
        String time = DateFormat.format("HH:mm", System.currentTimeMillis()).toString();
        canvas.drawText(time, w * 0.08f, titleY + unit * 0.19f, paint);

        float centerY = landscape ? h * 0.58f : h * 0.56f;
        float barX = w * 0.08f;
        float barW = landscape ? w * 0.50f : w * 0.84f;
        paint.setColor(MUTED);
        paint.setFakeBoldText(false);
        paint.setTextSize(unit * 0.044f);
        canvas.drawText("今日步数目标", barX, centerY - unit * 0.055f, paint);
        drawProgressBar(canvas, barX, centerY, barW, unit * 0.052f, stepProgress(), LIME);
        paint.setColor(TEXT);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.065f);
        canvas.drawText(fakeSteps() + " / " + stepGoal, barX, centerY + unit * 0.115f, paint);

        float mx = landscape ? w * 0.68f : w * 0.08f;
        float my = landscape ? h * 0.25f : h * 0.75f;
        if (landscape) {
            drawVerticalMetric(canvas, mx, my, w * 0.24f, unit * 0.13f, "心率", heartRate() + " BPM", 0.58f, AMBER);
            drawVerticalMetric(canvas, mx, my + unit * 0.15f, w * 0.24f, unit * 0.13f, "热量", calories() + " KCAL", 0.44f, TEXT);
        } else {
            drawSlashMetric(canvas, mx, my, w * 0.39f, unit * 0.11f, "心率", heartRate() + " BPM", AMBER);
            drawSlashMetric(canvas, mx + w * 0.43f, my, w * 0.39f, unit * 0.11f, "热量", calories() + " KCAL", TEXT);
        }
    }

    private void drawHand(Canvas canvas, float cx, float cy, float degrees, float length, float width, int color) {
        double angle = Math.toRadians(degrees);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        canvas.drawLine(cx, cy,
                cx + (float) Math.cos(angle) * length,
                cy + (float) Math.sin(angle) * length,
                paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawSport(Canvas canvas, float w, float h, float unit, boolean landscape) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);

        float top = h * 0.17f;
        paint.setColor(LIME);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.05f);
        canvas.drawText("户外运动 · 跑步", w * 0.08f, top, paint);

        paint.setColor(TEXT);
        paint.setTextSize(unit * (landscape ? 0.17f : 0.15f));
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(formatElapsed(workoutElapsed()), w / 2f, h * (landscape ? 0.42f : 0.37f), paint);

        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(unit * 0.043f);
        paint.setFakeBoldText(false);
        paint.setColor(MUTED);
        String state = workoutRunning ? "进行中" : (workoutElapsed() > 0 ? "已暂停" : "准备就绪");
        canvas.drawText(state, w * 0.08f, top + unit * 0.055f, paint);

        float metricsY = landscape ? h * 0.55f : h * 0.51f;
        if (landscape) {
            drawSlashMetric(canvas, w * 0.07f, metricsY, w * 0.27f, unit * 0.12f, "距离", distance() + " KM", LIME);
            drawSlashMetric(canvas, w * 0.37f, metricsY, w * 0.27f, unit * 0.12f, "配速", pace(), AMBER);
            drawSlashMetric(canvas, w * 0.67f, metricsY, w * 0.27f, unit * 0.12f, "心率", heartRate() + "", RED);
        } else {
            drawVerticalMetric(canvas, w * 0.08f, metricsY, w * 0.39f, unit * 0.12f, "距离", distance() + " KM", 0.42f, LIME);
            drawVerticalMetric(canvas, w * 0.53f, metricsY, w * 0.39f, unit * 0.12f, "配速", pace(), 0.55f, AMBER);
            drawVerticalMetric(canvas, w * 0.08f, metricsY + unit * 0.14f, w * 0.39f, unit * 0.12f, "心率", heartRate() + " BPM", 0.66f, RED);
            drawVerticalMetric(canvas, w * 0.53f, metricsY + unit * 0.14f, w * 0.39f, unit * 0.12f, "热量", calories() + " KCAL", 0.38f, TEXT);
        }

        float buttonSize = unit * 0.16f;
        float cx = w / 2f;
        float cy = landscape ? h * 0.86f : h * 0.88f;
        sportButton.set(cx - buttonSize * 0.72f, cy - buttonSize * 0.50f,
                cx + buttonSize * 0.72f, cy + buttonSize * 0.50f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(workoutRunning ? AMBER : LIME);
        path.reset();
        float slant = buttonSize * 0.18f;
        path.moveTo(sportButton.left + slant, sportButton.top);
        path.lineTo(sportButton.right, sportButton.top);
        path.lineTo(sportButton.right - slant, sportButton.bottom);
        path.lineTo(sportButton.left, sportButton.bottom);
        path.close();
        canvas.drawPath(path, paint);

        paint.setColor(0xFF111508);
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(unit * 0.043f);
        canvas.drawText(workoutRunning ? "暂停" : "开始", cx, cy + unit * 0.015f, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawHealth(Canvas canvas, float w, float h, float unit, boolean landscape) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);

        float top = h * 0.17f;
        paint.setColor(LIME);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.05f);
        canvas.drawText("健康监测", w * 0.08f, top, paint);

        float heartX = landscape ? w * 0.27f : w * 0.5f;
        float heartY = landscape ? h * 0.48f : h * 0.37f;
        paint.setColor(RED);
        paint.setTextSize(unit * 0.18f);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(String.valueOf(heartRate()), heartX, heartY, paint);
        paint.setTextSize(unit * 0.04f);
        paint.setColor(MUTED);
        paint.setFakeBoldText(false);
        canvas.drawText("BPM · 实时心率", heartX, heartY + unit * 0.068f, paint);

        drawEcg(canvas, w, h, unit, landscape);

        float metricsY = landscape ? h * 0.62f : h * 0.63f;
        if (landscape) {
            drawVerticalMetric(canvas, w * 0.58f, h * 0.28f, w * 0.31f, unit * 0.12f, "睡眠", "7H 24M", 0.78f, LIME);
            drawVerticalMetric(canvas, w * 0.58f, h * 0.43f, w * 0.31f, unit * 0.12f, "血氧", "98%", 0.92f, AMBER);
            drawVerticalMetric(canvas, w * 0.58f, h * 0.58f, w * 0.31f, unit * 0.12f, "压力", "低", 0.28f, TEXT);
        } else {
            drawSlashMetric(canvas, w * 0.07f, metricsY, w * 0.27f, unit * 0.12f, "睡眠", "7H24", LIME);
            drawSlashMetric(canvas, w * 0.37f, metricsY, w * 0.27f, unit * 0.12f, "血氧", "98%", AMBER);
            drawSlashMetric(canvas, w * 0.67f, metricsY, w * 0.27f, unit * 0.12f, "压力", "低", TEXT);
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawEcg(Canvas canvas, float w, float h, float unit, boolean landscape) {
        float left = landscape ? w * 0.07f : w * 0.08f;
        float right = landscape ? w * 0.50f : w * 0.92f;
        float centerY = landscape ? h * 0.70f : h * 0.52f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(unit * 0.008f);
        paint.setColor(LIME);
        path.reset();
        float width = right - left;
        float phase = (System.currentTimeMillis() % 1800L) / 1800f;
        path.moveTo(left, centerY);
        for (int i = 0; i <= 48; i++) {
            float t = i / 48f;
            float x = left + width * t;
            float local = (t + phase) % 1f;
            float y = centerY;
            if (local > 0.43f && local < 0.48f) y -= unit * 0.025f;
            if (local >= 0.48f && local < 0.52f) y += unit * 0.065f;
            if (local >= 0.52f && local < 0.56f) y -= unit * 0.045f;
            path.lineTo(x, y);
        }
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawSettings(Canvas canvas, float w, float h, float unit) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setColor(LIME);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.052f);
        canvas.drawText("系统设置", w * 0.07f, h * 0.17f, paint);

        float rowH = unit * 0.135f;
        float startY = h * 0.23f;
        float width = w * 0.86f;
        float x = w * 0.07f;
        String[] faceNames = {"数字表盘", "经典指针", "训练表盘"};
        drawSettingRow(canvas, 0, x, startY, width, rowH, "表盘样式", faceNames[faceIndex], LIME);
        drawSettingRow(canvas, 1, x, startY + rowH * 1.08f, width, rowH, "运动目标", stepGoal + " 步", AMBER);
        drawSettingRow(canvas, 2, x, startY + rowH * 2.16f, width, rowH, "全天候显示", alwaysOn ? "开启" : "关闭", LIME);
        drawSettingRow(canvas, 3, x, startY + rowH * 3.24f, width, rowH, "系统守护", "已启用", AMBER);
        drawSettingRow(canvas, 4, x, startY + rowH * 4.32f, width, rowH, "关于本机", "SW-502", TEXT);
    }

    private void drawSettingRow(Canvas canvas, int index, float x, float y, float width, float height,
                                String title, String value, int accent) {
        RectF rect = settingRows[index];
        rect.set(x, y, x + width, y + height);
        float slant = height * 0.25f;
        path.reset();
        path.moveTo(x + slant, y);
        path.lineTo(x + width, y);
        path.lineTo(x + width - slant, y + height);
        path.lineTo(x, y + height);
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(index % 2 == 0 ? PANEL : PANEL_ALT);
        canvas.drawPath(path, paint);

        paint.setColor(accent);
        canvas.drawRect(x + slant * 0.58f, y + height * 0.18f,
                x + slant * 0.78f, y + height * 0.82f, paint);

        paint.setColor(TEXT);
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(height * 0.29f);
        canvas.drawText(title, x + slant + height * 0.14f, y + height * 0.60f, paint);

        paint.setColor(MUTED);
        paint.setFakeBoldText(false);
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(height * 0.25f);
        canvas.drawText(value, x + width - height * 0.20f, y + height * 0.60f, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawAbout(Canvas canvas, float w, float h, float unit) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setColor(LIME);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.052f);
        canvas.drawText("关于本机", w * 0.07f, h * 0.17f, paint);

        float centerX = w / 2f;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(TEXT);
        paint.setTextSize(unit * 0.07f);
        canvas.drawText("SW-502 Ultra", centerX, h * 0.31f, paint);

        paint.setColor(MUTED);
        paint.setFakeBoldText(false);
        paint.setTextSize(unit * 0.043f);
        canvas.drawText("MotionOS 1.0 · 低功耗运动系统", centerX, h * 0.40f, paint);

        float rowW = w * 0.72f;
        float rowH = unit * 0.115f;
        float left = centerX - rowW / 2f;
        float top = h * 0.49f;
        versionRow.set(left, top, left + rowW, top + rowH);
        paint.setColor(PANEL);
        canvas.drawRect(versionRow, paint);
        paint.setColor(LIME);
        canvas.drawRect(left, top, left + unit * 0.012f, top + rowH, paint);

        paint.setTextAlign(Paint.Align.LEFT);
        paint.setColor(MUTED);
        paint.setTextSize(unit * 0.040f);
        canvas.drawText("版本", left + unit * 0.06f, top + rowH * 0.61f, paint);
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setColor(TEXT);
        paint.setFakeBoldText(true);
        canvas.drawText("1.0.408502", left + rowW - unit * 0.06f, top + rowH * 0.61f, paint);

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(false);
        paint.setColor(DIM);
        paint.setTextSize(unit * 0.034f);
        canvas.drawText("按返回键回到设置", centerX, h * 0.82f, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawSetup(Canvas canvas, float w, float h, float unit) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);

        float cx = w / 2f;
        float logoY = h * 0.29f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(unit * 0.012f);
        paint.setColor(LIME);
        canvas.drawCircle(cx, logoY, unit * 0.10f, paint);
        paint.setStyle(Paint.Style.FILL);
        path.reset();
        path.moveTo(cx - unit * 0.030f, logoY - unit * 0.052f);
        path.lineTo(cx + unit * 0.048f, logoY);
        path.lineTo(cx - unit * 0.030f, logoY + unit * 0.052f);
        path.close();
        canvas.drawPath(path, paint);

        paint.setColor(TEXT);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.070f);
        canvas.drawText("MotionOS 初始化", cx, h * 0.48f, paint);

        paint.setColor(MUTED);
        paint.setFakeBoldText(false);
        paint.setTextSize(unit * 0.041f);
        canvas.drawText("启用上层显示后，手表界面将保持完整运行", cx, h * 0.56f, paint);
        canvas.drawText("请在系统弹出的权限页中允许“显示在其他应用上层”", cx, h * 0.615f, paint);

        float bw = w * 0.52f;
        float bh = unit * 0.13f;
        setupButton.set(cx - bw / 2f, h * 0.69f, cx + bw / 2f, h * 0.69f + bh);
        paint.setColor(LIME);
        path.reset();
        float slant = bh * 0.28f;
        path.moveTo(setupButton.left + slant, setupButton.top);
        path.lineTo(setupButton.right, setupButton.top);
        path.lineTo(setupButton.right - slant, setupButton.bottom);
        path.lineTo(setupButton.left, setupButton.bottom);
        path.close();
        canvas.drawPath(path, paint);

        paint.setColor(0xFF111508);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.044f);
        canvas.drawText("开启系统守护", cx, setupButton.centerY() + unit * 0.015f, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawNavigationDots(Canvas canvas, float w, float h, float unit) {
        if (page == PAGE_SETTINGS) return;
        float y = h - unit * 0.035f;
        float spacing = unit * 0.045f;
        float start = w / 2f - spacing * (PAGE_COUNT - 1) / 2f;
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < PAGE_COUNT; i++) {
            paint.setColor(i == page ? LIME : DIM);
            float radius = i == page ? unit * 0.009f : unit * 0.006f;
            canvas.drawCircle(start + i * spacing, y, radius, paint);
        }
    }

    private void drawCornerBrackets(Canvas canvas, float w, float h, float unit) {
        float len = unit * 0.055f;
        float pad = unit * 0.022f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(unit * 0.006f);
        paint.setColor(0x554A5B36);
        canvas.drawLine(pad, pad + len, pad, pad, paint);
        canvas.drawLine(pad, pad, pad + len, pad, paint);
        canvas.drawLine(w - pad - len, pad, w - pad, pad, paint);
        canvas.drawLine(w - pad, pad, w - pad, pad + len, paint);
        canvas.drawLine(pad, h - pad - len, pad, h - pad, paint);
        canvas.drawLine(pad, h - pad, pad + len, h - pad, paint);
        canvas.drawLine(w - pad - len, h - pad, w - pad, h - pad, paint);
        canvas.drawLine(w - pad, h - pad, w - pad, h - pad - len, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawVerticalMetric(Canvas canvas, float x, float y, float width, float height,
                                    String label, String value, float progress, int accent) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(PANEL);
        path.reset();
        float slant = height * 0.28f;
        path.moveTo(x + slant, y);
        path.lineTo(x + width, y);
        path.lineTo(x + width - slant, y + height);
        path.lineTo(x, y + height);
        path.close();
        canvas.drawPath(path, paint);

        paint.setColor(MUTED);
        paint.setFakeBoldText(false);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(height * 0.22f);
        canvas.drawText(label, x + slant + height * 0.10f, y + height * 0.34f, paint);
        paint.setColor(TEXT);
        paint.setFakeBoldText(true);
        paint.setTextSize(height * 0.31f);
        canvas.drawText(value, x + slant + height * 0.10f, y + height * 0.72f, paint);
        drawProgressBar(canvas, x + slant + height * 0.10f, y + height * 0.83f,
                width - slant - height * 0.24f, height * 0.07f, progress, accent);
    }

    private void drawSlashMetric(Canvas canvas, float x, float y, float width, float height,
                                 String label, String value, int accent) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(PANEL);
        path.reset();
        float slant = height * 0.34f;
        path.moveTo(x + slant, y);
        path.lineTo(x + width, y);
        path.lineTo(x + width - slant, y + height);
        path.lineTo(x, y + height);
        path.close();
        canvas.drawPath(path, paint);

        paint.setColor(accent);
        canvas.drawRect(x + slant * 0.55f, y + height * 0.15f,
                x + slant * 0.75f, y + height * 0.85f, paint);
        paint.setColor(MUTED);
        paint.setFakeBoldText(false);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(height * 0.24f);
        canvas.drawText(label, x + slant + height * 0.10f, y + height * 0.37f, paint);
        paint.setColor(TEXT);
        paint.setFakeBoldText(true);
        paint.setTextSize(height * 0.31f);
        canvas.drawText(value, x + slant + height * 0.10f, y + height * 0.76f, paint);
    }

    private void drawProgressBar(Canvas canvas, float x, float y, float width, float height, float progress, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF26301D);
        canvas.drawRect(x, y, x + width, y + height, paint);
        paint.setColor(color);
        canvas.drawRect(x, y, x + width * clamp01(progress), y + height, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                downAt = event.getEventTime();
                return true;
            case MotionEvent.ACTION_UP:
                float x = event.getX();
                float y = event.getY();
                float dx = x - downX;
                float dy = y - downY;
                long duration = event.getEventTime() - downAt;
                if (setupRequired) {
                    if (setupButton.contains(x, y) && permissionRequestListener != null) {
                        permissionRequestListener.onPermissionRequested();
                    }
                    return true;
                }
                if (aboutOpen) {
                    handleAboutTap(x, y);
                    return true;
                }
                boolean horizontal = Math.abs(dx) > 68 && Math.abs(dx) > Math.abs(dy) * 1.2f;
                if (horizontal) {
                    page = (page + (dx < 0 ? 1 : -1) + PAGE_COUNT) % PAGE_COUNT;
                    invalidate();
                    return true;
                }
                if (Math.hypot(dx, dy) < 32) {
                    handleTap(x, y, duration);
                }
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

    private void handleTap(float x, float y, long duration) {
        if (page == PAGE_SPORT && sportButton.contains(x, y)) {
            if (duration > 650) {
                resetWorkout();
            } else {
                toggleWorkout();
            }
            invalidate();
            return;
        }
        if (page == PAGE_SETTINGS) {
            for (int i = 0; i < settingRows.length; i++) {
                if (settingRows[i].contains(x, y)) {
                    activateSetting(i);
                    invalidate();
                    return;
                }
            }
        }
    }

    private void handleAboutTap(float x, float y) {
        if (!versionRow.contains(x, y)) return;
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
            aboutOpen = true;
        }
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
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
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
        int base = (int) Math.round(km * 62);
        return base + fakeSteps() / 120;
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

    private float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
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

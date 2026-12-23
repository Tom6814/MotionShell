package com.silverwhale.motionshell;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.MotionEvent;
import android.view.View;

final class OverlayWatchView extends View {
    private static final int BG = 0xFF050705;
    private static final int PANEL = 0xFF12170E;
    private static final int TEXT = 0xFFF2F3E8;
    private static final int MUTED = 0xFF858B73;
    private static final int LIME = 0xFFC7F04A;
    private static final int AMBER = 0xFFF2A33C;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            invalidate();
            handler.postDelayed(this, 1000);
        }
    };
    private float downX;
    private float downY;
    private long downAt;

    OverlayWatchView(Context context) {
        super(context);
        setFocusable(false);
        setWillNotDraw(false);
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
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                downAt = event.getEventTime();
                return true;
            case MotionEvent.ACTION_UP:
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                boolean tap = Math.hypot(dx, dy) < 28 && event.getEventTime() - downAt < 650;
                boolean swipeUp = dy < -70 && Math.abs(dy) > Math.abs(dx) * 1.15f;
                if (tap || swipeUp) openShell();
                return true;
            default:
                return true;
        }
    }

    private void openShell() {
        Intent intent = new Intent(getContext(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            getContext().startActivity(intent);
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float unit = Math.min(w, h);
        canvas.drawColor(BG);
        drawTerrain(canvas, w, h, unit);

        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(true);
        paint.setColor(TEXT);
        paint.setTextSize(unit * 0.205f);
        String time = DateFormat.format("HH:mm", System.currentTimeMillis()).toString();
        float timeX = w * 0.105f;
        float timeY = h * 0.50f;
        canvas.drawText(time, timeX, timeY, paint);
        float timeWidth = paint.measureText(time);

        paint.setTextSize(unit * 0.064f);
        paint.setColor(LIME);
        String seconds = DateFormat.format("ss", System.currentTimeMillis()).toString();
        canvas.drawText(seconds, timeX + timeWidth + unit * 0.025f, timeY, paint);

        paint.setFakeBoldText(false);
        paint.setColor(MUTED);
        paint.setTextSize(unit * 0.052f);
        String date = DateFormat.format("M月d日 E", System.currentTimeMillis()).toString();
        canvas.drawText(date + "  ·  运动模式", timeX, timeY + unit * 0.085f, paint);

        drawSlashMetric(canvas, w * 0.08f, h * 0.67f, w * 0.25f, unit * 0.12f, "步数", String.valueOf(fakeSteps()), LIME);
        drawSlashMetric(canvas, w * 0.38f, h * 0.67f, w * 0.25f, unit * 0.12f, "心率", fakeHeartRate() + " BPM", AMBER);
        drawSlashMetric(canvas, w * 0.68f, h * 0.67f, w * 0.25f, unit * 0.12f, "电量", batteryLevel() + "%", TEXT);

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(0xFF454D39);
        paint.setTextSize(unit * 0.034f);
        canvas.drawText("SPORT MODE", w / 2f, h - unit * 0.045f, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawTerrain(Canvas canvas, float w, float h, float unit) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, unit * 0.004f));
        paint.setColor(0xFF172012);
        for (int i = -3; i < 9; i++) {
            float x = i * w * 0.16f;
            Path path = new Path();
            path.moveTo(x, h + 10);
            path.lineTo(x + w * 0.42f, -10);
            canvas.drawPath(path, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF0D120A);
        Path slash = new Path();
        slash.moveTo(w * 0.74f, 0);
        slash.lineTo(w, 0);
        slash.lineTo(w, h * 0.24f);
        slash.lineTo(w * 0.86f, h * 0.34f);
        slash.close();
        canvas.drawPath(slash, paint);
    }

    private void drawStatus(Canvas canvas, float w, float h, float unit) {
        float y = unit * 0.065f;
        paint.setColor(MUTED);
        paint.setTextSize(unit * 0.042f);
        paint.setFakeBoldText(true);
        canvas.drawText("SPORT OS", unit * 0.045f, y, paint);

        float batteryW = unit * 0.095f;
        float batteryH = unit * 0.04f;
        float x = w - unit * 0.045f - batteryW;
        float top = y - batteryH * 0.82f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, unit * 0.006f));
        paint.setColor(TEXT);
        canvas.drawRoundRect(new RectF(x, top, x + batteryW, top + batteryH), batteryH * 0.2f, batteryH * 0.2f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(LIME);
        float fill = batteryW * batteryLevel() / 100f;
        canvas.drawRect(x + 2, top + 2, x + Math.max(3, fill) - 2, top + batteryH - 2, paint);
        canvas.drawRect(x + batteryW + 2, top + batteryH * 0.28f, x + batteryW + unit * 0.012f, top + batteryH * 0.72f, paint);
    }

    private void drawSlashMetric(Canvas canvas, float x, float y, float width, float height, String label, String value, int color) {
        float slant = height * 0.36f;
        Path path = new Path();
        path.moveTo(x + slant, y);
        path.lineTo(x + width, y);
        path.lineTo(x + width - slant, y + height);
        path.lineTo(x, y + height);
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(PANEL);
        canvas.drawPath(path, paint);
        paint.setColor(color);
        canvas.drawRect(x + slant * 0.55f, y + height * 0.14f, x + slant * 0.75f, y + height * 0.86f, paint);

        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(false);
        paint.setColor(MUTED);
        paint.setTextSize(height * 0.25f);
        canvas.drawText(label, x + slant + height * 0.12f, y + height * 0.36f, paint);
        paint.setColor(TEXT);
        paint.setFakeBoldText(true);
        paint.setTextSize(height * 0.34f);
        canvas.drawText(value, x + slant + height * 0.12f, y + height * 0.78f, paint);
    }

    private int fakeSteps() {
        return 4380 + (int) ((System.currentTimeMillis() / 60000L) % 700L);
    }

    private int fakeHeartRate() {
        double wave = Math.sin(System.currentTimeMillis() / 4200.0) * 4.0;
        return (int) Math.round(72 + wave);
    }

    private int batteryLevel() {
        android.content.Intent battery = getContext().registerReceiver(null,
                new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) return 100;
        int level = battery.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
        return level < 0 || scale <= 0 ? 100 : Math.round(level * 100f / scale);
    }
}

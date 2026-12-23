package com.silverwhale.motionshell;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

final class UiKit {
    static final int BG = 0xFF070806;
    static final int SURFACE = 0xFF171B13;
    static final int SURFACE_HIGH = 0xFF252A1D;
    static final int SURFACE_SOFT = 0xFF20251A;
    static final int TEXT = 0xFFF7F4E8;
    static final int MUTED = 0xFFAAB096;
    static final int DIM = 0xFF697158;
    static final int PRIMARY = 0xFFC9F24D;
    static final int PEACH = 0xFFFFB85C;
    static final int CORAL = 0xFFFF6F91;
    static final int MINT = 0xFF91E7B0;
    static final int DARK_ON_COLOR = 0xFF151807;

    static final int SHAPE_COOKIE = 0;
    static final int SHAPE_CLOVER = 1;
    static final int SHAPE_ARCH = 2;
    static final int SHAPE_PILL = 3;
    static final int SHAPE_FAN = 4;

    static final int ICON_BELL = 0;
    static final int ICON_GRID = 1;
    static final int ICON_HEART = 2;
    static final int ICON_RUN = 3;
    static final int ICON_TIMER = 4;
    static final int ICON_STOPWATCH = 5;
    static final int ICON_FLASHLIGHT = 6;
    static final int ICON_BREATH = 7;
    static final int ICON_SETTINGS = 8;
    static final int ICON_MOON = 9;
    static final int ICON_BOLT = 10;
    static final int ICON_MESSAGE = 11;
    static final int ICON_CARD = 12;
    static final int ICON_CHECK = 13;
    static final int ICON_PLAY = 14;
    static final int ICON_PAUSE = 15;

    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    final RectF rect = new RectF();
    final Typeface displayTypeface = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    final Typeface bodyTypeface = Typeface.create("sans-serif", Typeface.NORMAL);

    void background(Canvas canvas, float w, float h) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawColor(BG);

        paint.setColor(0xFF10150D);
        canvas.drawCircle(w * 0.96f, h * 0.03f, Math.min(w, h) * 0.34f, paint);
        paint.setColor(0xFF0E130D);
        canvas.drawCircle(w * 0.02f, h * 0.98f, Math.min(w, h) * 0.30f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, Math.min(w, h) * 0.006f));
        paint.setColor(0xFF1B2415);
        canvas.drawArc(new RectF(w * 0.68f, -h * 0.34f, w * 1.30f, h * 0.28f), 20, 245, false, paint);
        paint.setColor(0xFF171F15);
        canvas.drawArc(new RectF(-w * 0.28f, h * 0.66f, w * 0.35f, h * 1.30f), 195, 230, false, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    void statusBar(Canvas canvas, float w, float h, float unit, String time, int battery) {
        float baseline = unit * 0.070f;
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(displayTypeface);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setColor(TEXT);
        paint.setTextSize(unit * 0.045f);
        canvas.drawText(time, w / 2f, baseline, paint);

        paint.setTextAlign(Paint.Align.LEFT);
        paint.setColor(PRIMARY);
        paint.setTextSize(unit * 0.034f);
        canvas.drawText("SPORT", unit * 0.045f, baseline, paint);

        float bw = unit * 0.105f;
        float bh = unit * 0.047f;
        float x = w - unit * 0.045f - bw;
        float y = baseline - bh * 0.80f;
        rect.set(x, y, x + bw, y + bh);
        paint.setColor(battery < 20 ? CORAL : PRIMARY);
        paint.setAlpha(42);
        canvas.drawRoundRect(rect, bh * 0.50f, bh * 0.50f, paint);
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, unit * 0.004f));
        canvas.drawRoundRect(rect, bh * 0.50f, bh * 0.50f, paint);
        paint.setStyle(Paint.Style.FILL);
        float fill = (bw - unit * 0.012f) * Math.max(0, Math.min(100, battery)) / 100f;
        rect.set(x + unit * 0.006f, y + unit * 0.006f,
                x + unit * 0.006f + Math.max(unit * 0.008f, fill), y + bh - unit * 0.006f);
        canvas.drawRoundRect(rect, bh * 0.35f, bh * 0.35f, paint);
    }

    void text(Canvas canvas, String value, float x, float y, float size, int color,
              Paint.Align align, boolean emphasized) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(emphasized ? displayTypeface : bodyTypeface);
        paint.setFakeBoldText(emphasized);
        paint.setTextAlign(align);
        paint.setTextSize(size);
        paint.setColor(color);
        paint.setLetterSpacing(emphasized ? 0.01f : 0f);
        canvas.drawText(value, x, y, paint);
        paint.setLetterSpacing(0f);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    void panel(Canvas canvas, float left, float top, float right, float bottom,
               int color, int shape, boolean pressed) {
        float inset = pressed ? Math.min(right - left, bottom - top) * 0.025f : 0f;
        rect.set(left + inset, top + inset, right - inset, bottom - inset);
        shapePath(rect, shape);
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawPath(path, paint);
    }

    void shapePath(RectF bounds, int shape) {
        path.reset();
        float w = bounds.width();
        float h = bounds.height();
        float l = bounds.left;
        float t = bounds.top;
        float r = bounds.right;
        float b = bounds.bottom;
        if (shape == SHAPE_PILL) {
            float radius = h / 2f;
            path.addRoundRect(bounds, radius, radius, Path.Direction.CW);
        } else if (shape == SHAPE_ARCH) {
            float big = Math.min(w, h) * 0.48f;
            float small = Math.min(w, h) * 0.10f;
            float[] radii = {big, big, big, big, small, small, small, small};
            path.addRoundRect(bounds, radii, Path.Direction.CW);
        } else if (shape == SHAPE_FAN) {
            path.moveTo(l, b);
            path.cubicTo(l, t + h * 0.18f, l + w * 0.18f, t, l + w * 0.52f, t);
            path.cubicTo(r, t, r, t + h * 0.42f, r, b);
            path.lineTo(l, b);
            path.close();
        } else if (shape == SHAPE_CLOVER) {
            float cx = bounds.centerX();
            float cy = bounds.centerY();
            float rx = w * 0.50f;
            float ry = h * 0.50f;
            path.moveTo(cx, t);
            path.cubicTo(cx + rx * 0.58f, t, r, cy - ry * 0.56f, r, cy);
            path.cubicTo(r, cy + ry * 0.58f, cx + rx * 0.58f, b, cx, b);
            path.cubicTo(cx - rx * 0.58f, b, l, cy + ry * 0.58f, l, cy);
            path.cubicTo(l, cy - ry * 0.56f, cx - rx * 0.58f, t, cx, t);
            path.close();
        } else {
            float big = Math.min(w, h) * 0.38f;
            float medium = Math.min(w, h) * 0.22f;
            float small = Math.min(w, h) * 0.12f;
            float[] radii = {
                    big, big,
                    small, small,
                    medium, medium,
                    big, big
            };
            path.addRoundRect(bounds, radii, Path.Direction.CW);
        }
    }

    void iconBubble(Canvas canvas, float cx, float cy, float radius, int shape, int color) {
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius);
        shapePath(rect, shape);
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawPath(path, paint);
    }

    void ring(Canvas canvas, float cx, float cy, float radius, float stroke,
              float progress, int trackColor, int color, float startAngle) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(stroke);
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius);
        paint.setColor(trackColor);
        canvas.drawArc(rect, 0, 360, false, paint);
        paint.setColor(color);
        canvas.drawArc(rect, startAngle, 360f * clamp01(progress), false, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    void progress(Canvas canvas, float x, float y, float width, float height,
                  float progress, int color) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        rect.set(x, y, x + width, y + height);
        paint.setColor(SURFACE_HIGH);
        canvas.drawRoundRect(rect, height / 2f, height / 2f, paint);
        float fillWidth = Math.max(height, width * clamp01(progress));
        rect.set(x, y, x + fillWidth, y + height);
        paint.setColor(color);
        canvas.drawRoundRect(rect, height / 2f, height / 2f, paint);
    }

    void chevron(Canvas canvas, float cx, float cy, float size, int direction, int color) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(size * 0.22f);
        paint.setColor(color);
        path.reset();
        if (direction == 0) {
            path.moveTo(cx + size * 0.25f, cy - size * 0.45f);
            path.lineTo(cx - size * 0.25f, cy);
            path.lineTo(cx + size * 0.25f, cy + size * 0.45f);
        } else if (direction == 1) {
            path.moveTo(cx - size * 0.25f, cy - size * 0.45f);
            path.lineTo(cx + size * 0.25f, cy);
            path.lineTo(cx - size * 0.25f, cy + size * 0.45f);
        } else if (direction == 2) {
            path.moveTo(cx - size * 0.45f, cy + size * 0.25f);
            path.lineTo(cx, cy - size * 0.25f);
            path.lineTo(cx + size * 0.45f, cy + size * 0.25f);
        } else {
            path.moveTo(cx - size * 0.45f, cy - size * 0.25f);
            path.lineTo(cx, cy + size * 0.25f);
            path.lineTo(cx + size * 0.45f, cy - size * 0.25f);
        }
        canvas.drawPath(path, paint);
    }

    void icon(Canvas canvas, int icon, float cx, float cy, float radius, int color) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(color);
        paint.setStrokeWidth(radius * 0.13f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        path.reset();
        switch (icon) {
            case ICON_BELL:
                paint.setStyle(Paint.Style.STROKE);
                path.moveTo(cx - radius * 0.50f, cy + radius * 0.24f);
                path.lineTo(cx - radius * 0.50f, cy - radius * 0.08f);
                path.cubicTo(cx - radius * 0.50f, cy - radius * 0.52f, cx - radius * 0.25f, cy - radius * 0.62f, cx, cy - radius * 0.62f);
                path.cubicTo(cx + radius * 0.25f, cy - radius * 0.62f, cx + radius * 0.50f, cy - radius * 0.52f, cx + radius * 0.50f, cy - radius * 0.08f);
                path.lineTo(cx + radius * 0.50f, cy + radius * 0.24f);
                path.lineTo(cx + radius * 0.66f, cy + radius * 0.48f);
                path.lineTo(cx - radius * 0.66f, cy + radius * 0.48f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawLine(cx, cy + radius * 0.56f, cx, cy + radius * 0.68f, paint);
                break;
            case ICON_GRID:
                paint.setStyle(Paint.Style.FILL);
                for (int ix = -1; ix <= 1; ix += 2) {
                    for (int iy = -1; iy <= 1; iy += 2) {
                        float x = cx + ix * radius * 0.27f;
                        float y = cy + iy * radius * 0.27f;
                        rect.set(x - radius * 0.18f, y - radius * 0.18f, x + radius * 0.18f, y + radius * 0.18f);
                        canvas.drawRoundRect(rect, radius * 0.07f, radius * 0.07f, paint);
                    }
                }
                break;
            case ICON_HEART:
                paint.setStyle(Paint.Style.FILL);
                path.moveTo(cx, cy + radius * 0.60f);
                path.cubicTo(cx - radius * 0.86f, cy + radius * 0.06f, cx - radius * 0.76f, cy - radius * 0.58f, cx - radius * 0.30f, cy - radius * 0.56f);
                path.cubicTo(cx - radius * 0.10f, cy - radius * 0.56f, cx, cy - radius * 0.40f, cx, cy - radius * 0.27f);
                path.cubicTo(cx, cy - radius * 0.40f, cx + radius * 0.10f, cy - radius * 0.56f, cx + radius * 0.30f, cy - radius * 0.56f);
                path.cubicTo(cx + radius * 0.76f, cy - radius * 0.58f, cx + radius * 0.86f, cy + radius * 0.06f, cx, cy + radius * 0.60f);
                canvas.drawPath(path, paint);
                break;
            case ICON_RUN:
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(cx + radius * 0.24f, cy - radius * 0.48f, radius * 0.16f, paint);
                path.moveTo(cx + radius * 0.08f, cy - radius * 0.25f);
                path.lineTo(cx - radius * 0.12f, cy + radius * 0.02f);
                path.lineTo(cx - radius * 0.48f, cy + radius * 0.16f);
                path.moveTo(cx - radius * 0.10f, cy + radius * 0.02f);
                path.lineTo(cx + radius * 0.10f, cy + radius * 0.32f);
                path.lineTo(cx + radius * 0.38f, cy + radius * 0.56f);
                path.moveTo(cx + radius * 0.08f, cy - radius * 0.24f);
                path.lineTo(cx + radius * 0.45f, cy - radius * 0.02f);
                path.moveTo(cx - radius * 0.05f, cy - radius * 0.12f);
                path.lineTo(cx - radius * 0.43f, cy - radius * 0.16f);
                canvas.drawPath(path, paint);
                break;
            case ICON_TIMER:
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(cx, cy + radius * 0.05f, radius * 0.56f, paint);
                canvas.drawLine(cx, cy - radius * 0.72f, cx, cy - radius * 0.92f, paint);
                canvas.drawLine(cx, cy + radius * 0.05f, cx + radius * 0.28f, cy - radius * 0.18f, paint);
                break;
            case ICON_STOPWATCH:
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(cx, cy + radius * 0.08f, radius * 0.54f, paint);
                canvas.drawLine(cx, cy + radius * 0.08f, cx, cy - radius * 0.25f, paint);
                canvas.drawLine(cx, cy + radius * 0.08f, cx + radius * 0.24f, cy + radius * 0.24f, paint);
                canvas.drawLine(cx - radius * 0.17f, cy - radius * 0.72f, cx + radius * 0.17f, cy - radius * 0.72f, paint);
                break;
            case ICON_FLASHLIGHT:
                paint.setStyle(Paint.Style.STROKE);
                path.moveTo(cx - radius * 0.36f, cy - radius * 0.48f);
                path.lineTo(cx + radius * 0.36f, cy - radius * 0.48f);
                path.lineTo(cx + radius * 0.20f, cy - radius * 0.08f);
                path.lineTo(cx + radius * 0.20f, cy + radius * 0.55f);
                path.lineTo(cx - radius * 0.20f, cy + radius * 0.55f);
                path.lineTo(cx - radius * 0.20f, cy - radius * 0.08f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawLine(cx - radius * 0.28f, cy - radius * 0.72f, cx - radius * 0.44f, cy - radius * 0.90f, paint);
                canvas.drawLine(cx, cy - radius * 0.78f, cx, cy - radius * 0.98f, paint);
                canvas.drawLine(cx + radius * 0.28f, cy - radius * 0.72f, cx + radius * 0.44f, cy - radius * 0.90f, paint);
                break;
            case ICON_BREATH:
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(cx, cy, radius * 0.24f, paint);
                paint.setAlpha(165);
                canvas.drawCircle(cx, cy, radius * 0.47f, paint);
                paint.setAlpha(85);
                canvas.drawCircle(cx, cy, radius * 0.68f, paint);
                paint.setAlpha(255);
                break;
            case ICON_SETTINGS:
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(cx, cy, radius * 0.28f, paint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45);
                    canvas.drawLine(
                            cx + (float) Math.cos(a) * radius * 0.45f,
                            cy + (float) Math.sin(a) * radius * 0.45f,
                            cx + (float) Math.cos(a) * radius * 0.67f,
                            cy + (float) Math.sin(a) * radius * 0.67f,
                            paint);
                }
                break;
            case ICON_MOON:
                paint.setStyle(Paint.Style.FILL);
                path.moveTo(cx + radius * 0.43f, cy - radius * 0.55f);
                path.cubicTo(cx - radius * 0.05f, cy - radius * 0.42f, cx - radius * 0.34f, cy - radius * 0.08f, cx - radius * 0.34f, cy + radius * 0.18f);
                path.cubicTo(cx - radius * 0.34f, cy + radius * 0.52f, cx + radius * 0.02f, cy + radius * 0.68f, cx + radius * 0.45f, cy + radius * 0.54f);
                path.cubicTo(cx + radius * 0.06f, cy + radius * 0.29f, cx + radius * 0.06f, cy - radius * 0.22f, cx + radius * 0.43f, cy - radius * 0.55f);
                canvas.drawPath(path, paint);
                break;
            case ICON_BOLT:
                paint.setStyle(Paint.Style.FILL);
                path.moveTo(cx + radius * 0.12f, cy - radius * 0.70f);
                path.lineTo(cx - radius * 0.40f, cy + radius * 0.06f);
                path.lineTo(cx - radius * 0.02f, cy + radius * 0.06f);
                path.lineTo(cx - radius * 0.12f, cy + radius * 0.70f);
                path.lineTo(cx + radius * 0.42f, cy - radius * 0.08f);
                path.lineTo(cx + radius * 0.03f, cy - radius * 0.08f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case ICON_MESSAGE:
                paint.setStyle(Paint.Style.STROKE);
                rect.set(cx - radius * 0.60f, cy - radius * 0.43f, cx + radius * 0.60f, cy + radius * 0.32f);
                canvas.drawRoundRect(rect, radius * 0.18f, radius * 0.18f, paint);
                path.moveTo(cx - radius * 0.25f, cy + radius * 0.30f);
                path.lineTo(cx - radius * 0.36f, cy + radius * 0.62f);
                path.lineTo(cx + radius * 0.10f, cy + radius * 0.31f);
                canvas.drawPath(path, paint);
                break;
            case ICON_CARD:
                paint.setStyle(Paint.Style.STROKE);
                rect.set(cx - radius * 0.55f, cy - radius * 0.42f, cx + radius * 0.45f, cy + radius * 0.34f);
                canvas.drawRoundRect(rect, radius * 0.15f, radius * 0.15f, paint);
                rect.set(cx - radius * 0.28f, cy - radius * 0.18f, cx + radius * 0.65f, cy + radius * 0.58f);
                canvas.drawRoundRect(rect, radius * 0.15f, radius * 0.15f, paint);
                break;
            case ICON_CHECK:
                paint.setStyle(Paint.Style.STROKE);
                path.moveTo(cx - radius * 0.52f, cy);
                path.lineTo(cx - radius * 0.12f, cy + radius * 0.38f);
                path.lineTo(cx + radius * 0.58f, cy - radius * 0.40f);
                canvas.drawPath(path, paint);
                break;
            case ICON_PLAY:
                paint.setStyle(Paint.Style.FILL);
                path.moveTo(cx - radius * 0.28f, cy - radius * 0.48f);
                path.lineTo(cx + radius * 0.52f, cy);
                path.lineTo(cx - radius * 0.28f, cy + radius * 0.48f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case ICON_PAUSE:
                paint.setStyle(Paint.Style.FILL);
                rect.set(cx - radius * 0.42f, cy - radius * 0.48f, cx - radius * 0.10f, cy + radius * 0.48f);
                canvas.drawRoundRect(rect, radius * 0.08f, radius * 0.08f, paint);
                rect.set(cx + radius * 0.10f, cy - radius * 0.48f, cx + radius * 0.42f, cy + radius * 0.48f);
                canvas.drawRoundRect(rect, radius * 0.08f, radius * 0.08f, paint);
                break;
            default:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, radius * 0.45f, paint);
                break;
        }
        paint.setAlpha(255);
    }

    float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}

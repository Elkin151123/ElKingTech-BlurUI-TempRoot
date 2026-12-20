package com.elkingtech.blurui.hook;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Iconos vectoriales minimalistas blancos puros (sin emojis) para la tarjeta Media iOS 26.
 * Pre-aloja Paint y Path fuera de draw() para mantener 0 asignaciones por fotograma a 120 Hz.
 */
public final class VectorIconDrawable extends Drawable {
    public static final int ICON_PLAY = 1;
    public static final int ICON_PAUSE = 2;
    public static final int ICON_PREV = 3;
    public static final int ICON_NEXT = 4;
    public static final int ICON_VOL_LOW = 5;
    public static final int ICON_VOL_HIGH = 6;
    public static final int ICON_AUDIO_OUTPUT = 7;
    public static final int ICON_WIFI = 8;
    public static final int ICON_DATA = 9;
    public static final int ICON_BLUETOOTH = 10;
    public static final int ICON_AIRPLANE = 11;
    public static final int ICON_DND = 12;
    public static final int ICON_RINGER = 13;
    public static final int ICON_TORCH = 14;
    public static final int ICON_HOTSPOT = 15;
    public static final int ICON_SUN = 16;
    public static final int ICON_DARK_MODE = 17;
    public static final int ICON_NIGHT_LIGHT = 18;
    public static final int ICON_AUTO_BRIGHT = 19;
    public static final int ICON_VOL_MUTE = 20;
    public static final int ICON_ALARM = 21;

    private final int iconType;
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF arcRect = new RectF();
    private final RectF barRect = new RectF();
    private int lastW = -1;
    private int lastH = -1;

    public VectorIconDrawable(int iconType, int color) {
        this.iconType = iconType;
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(color);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setColor(color);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        lastW = -1;
    }

    private void rebuildIfNeeded(int w, int h) {
        if (w <= 0 || h <= 0 || (w == lastW && h == lastH)) return;
        lastW = w;
        lastH = h;
        path.reset();
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float s = Math.min(w, h);
        strokePaint.setStrokeWidth(Math.max(1.8f, s * 0.09f));

        if (iconType == ICON_PLAY) {
            float halfH = s * 0.34f;
            float left = cx - s * 0.22f;
            float right = cx + s * 0.30f;
            path.moveTo(left, cy - halfH);
            path.lineTo(right, cy);
            path.lineTo(left, cy + halfH);
            path.close();
        } else if (iconType == ICON_PREV) {
            float hSpan = s * 0.26f;
            // Dos flechas apuntando a la izquierda
            path.moveTo(cx + s * 0.04f, cy - hSpan);
            path.lineTo(cx - s * 0.22f, cy);
            path.lineTo(cx + s * 0.04f, cy + hSpan);
            path.close();

            path.moveTo(cx + s * 0.30f, cy - hSpan);
            path.lineTo(cx + s * 0.04f, cy);
            path.lineTo(cx + s * 0.30f, cy + hSpan);
            path.close();
        } else if (iconType == ICON_NEXT) {
            float hSpan = s * 0.26f;
            // Dos flechas apuntando a la derecha
            path.moveTo(cx - s * 0.30f, cy - hSpan);
            path.lineTo(cx - s * 0.04f, cy);
            path.lineTo(cx - s * 0.30f, cy + hSpan);
            path.close();

            path.moveTo(cx - s * 0.04f, cy - hSpan);
            path.lineTo(cx + s * 0.22f, cy);
            path.lineTo(cx - s * 0.04f, cy + hSpan);
            path.close();
        } else if (iconType == ICON_VOL_LOW || iconType == ICON_VOL_HIGH || iconType == ICON_VOL_MUTE) {
            float left = cx - s * 0.32f;
            float coneMid = cx - s * 0.14f;
            float coneRight = cx + s * 0.04f;
            path.moveTo(left, cy - s * 0.12f);
            path.lineTo(coneMid, cy - s * 0.12f);
            path.lineTo(coneRight, cy - s * 0.28f);
            path.lineTo(coneRight, cy + s * 0.28f);
            path.lineTo(coneMid, cy + s * 0.12f);
            path.lineTo(left, cy + s * 0.12f);
            path.close();
        } else if (iconType == ICON_AUDIO_OUTPUT) {
            // Triángulo inferior estilo AirPlay / salida de audio
            float triW = s * 0.24f;
            float baseY = cy + s * 0.34f;
            path.moveTo(cx, cy + s * 0.10f);
            path.lineTo(cx - triW, baseY);
            path.lineTo(cx + triW, baseY);
            path.close();
        } else if (iconType == ICON_BLUETOOTH) {
            path.moveTo(cx - s * 0.18f, cy - s * 0.16f);
            path.lineTo(cx + s * 0.20f, cy + s * 0.16f);
            path.lineTo(cx, cy + s * 0.34f);
            path.lineTo(cx, cy - s * 0.34f);
            path.lineTo(cx + s * 0.20f, cy - s * 0.16f);
            path.lineTo(cx - s * 0.18f, cy + s * 0.16f);
        } else if (iconType == ICON_DATA) {
            // Flecha arriba (izquierda)
            float lx = cx - s * 0.16f;
            path.moveTo(lx, cy + s * 0.24f);
            path.lineTo(lx, cy - s * 0.24f);
            path.moveTo(lx - s * 0.14f, cy - s * 0.10f);
            path.lineTo(lx, cy - s * 0.24f);
            path.lineTo(lx + s * 0.14f, cy - s * 0.10f);
            // Flecha abajo (derecha)
            float rx = cx + s * 0.16f;
            path.moveTo(rx, cy - s * 0.24f);
            path.lineTo(rx, cy + s * 0.24f);
            path.moveTo(rx - s * 0.14f, cy + s * 0.10f);
            path.lineTo(rx, cy + s * 0.24f);
            path.lineTo(rx + s * 0.14f, cy + s * 0.10f);
        } else if (iconType == ICON_AIRPLANE) {
            // Silueta limpia de avión (estilo SF Symbol)
            path.moveTo(cx, cy - s * 0.36f);
            path.lineTo(cx + s * 0.06f, cy - s * 0.10f);
            path.lineTo(cx + s * 0.34f, cy + s * 0.06f);
            path.lineTo(cx + s * 0.34f, cy + s * 0.16f);
            path.lineTo(cx + s * 0.06f, cy + s * 0.06f);
            path.lineTo(cx + s * 0.06f, cy + s * 0.24f);
            path.lineTo(cx + s * 0.16f, cy + s * 0.32f);
            path.lineTo(cx + s * 0.16f, cy + s * 0.38f);
            path.lineTo(cx, cy + s * 0.32f);
            path.lineTo(cx - s * 0.16f, cy + s * 0.38f);
            path.lineTo(cx - s * 0.16f, cy + s * 0.32f);
            path.lineTo(cx - s * 0.06f, cy + s * 0.24f);
            path.lineTo(cx - s * 0.06f, cy + s * 0.06f);
            path.lineTo(cx - s * 0.34f, cy + s * 0.16f);
            path.lineTo(cx - s * 0.34f, cy + s * 0.06f);
            path.lineTo(cx - s * 0.06f, cy - s * 0.10f);
            path.close();
        } else if (iconType == ICON_DND) {
            // Luna creciente geométrica
            Path outer = new Path();
            outer.addCircle(cx, cy, s * 0.30f, Path.Direction.CW);
            Path inner = new Path();
            inner.addCircle(cx + s * 0.13f, cy - s * 0.09f, s * 0.25f, Path.Direction.CW);
            path.op(outer, inner, Path.Op.DIFFERENCE);
        } else if (iconType == ICON_RINGER) {
            // Campana minimalista
            path.moveTo(cx - s * 0.24f, cy + s * 0.14f);
            path.quadTo(cx - s * 0.18f, cy + s * 0.02f, cx - s * 0.18f, cy - s * 0.08f);
            path.cubicTo(cx - s * 0.18f, cy - s * 0.28f, cx + s * 0.18f, cy - s * 0.28f, cx + s * 0.18f, cy - s * 0.08f);
            path.quadTo(cx + s * 0.18f, cy + s * 0.02f, cx + s * 0.24f, cy + s * 0.14f);
            path.close();
        } else if (iconType == ICON_TORCH) {
            // Linterna estilizada
            path.moveTo(cx - s * 0.16f, cy - s * 0.32f);
            path.lineTo(cx + s * 0.16f, cy - s * 0.32f);
            path.lineTo(cx + s * 0.16f, cy - s * 0.18f);
            path.lineTo(cx + s * 0.09f, cy - s * 0.06f);
            path.lineTo(cx + s * 0.09f, cy + s * 0.32f);
            path.lineTo(cx - s * 0.09f, cy + s * 0.32f);
            path.lineTo(cx - s * 0.09f, cy - s * 0.06f);
            path.lineTo(cx - s * 0.16f, cy - s * 0.18f);
            path.close();
        }
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int w = b.width();
        int h = b.height();
        if (w <= 0 || h <= 0) return;
        rebuildIfNeeded(w, h);

        int save = canvas.save();
        try {
            canvas.translate(b.left, b.top);
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float s = Math.min(w, h);

            if (iconType == ICON_PAUSE) {
                float bw = s * 0.14f;
                float bh = s * 0.56f;
                float gap = s * 0.12f;
                float r = bw * 0.45f;
                barRect.set(cx - gap - bw, cy - bh * 0.5f, cx - gap, cy + bh * 0.5f);
                canvas.drawRoundRect(barRect, r, r, fillPaint);
                barRect.set(cx + gap, cy - bh * 0.5f, cx + gap + bw, cy + bh * 0.5f);
                canvas.drawRoundRect(barRect, r, r, fillPaint);
            } else if (iconType == ICON_PLAY) {
                canvas.drawPath(path, fillPaint);
            } else if (iconType == ICON_PREV) {
                canvas.drawPath(path, fillPaint);
                float barW = s * 0.08f;
                barRect.set(cx - s * 0.32f, cy - s * 0.24f, cx - s * 0.32f + barW, cy + s * 0.24f);
                canvas.drawRoundRect(barRect, barW * 0.5f, barW * 0.5f, fillPaint);
            } else if (iconType == ICON_NEXT) {
                canvas.drawPath(path, fillPaint);
                float barW = s * 0.08f;
                barRect.set(cx + s * 0.24f, cy - s * 0.24f, cx + s * 0.24f + barW, cy + s * 0.24f);
                canvas.drawRoundRect(barRect, barW * 0.5f, barW * 0.5f, fillPaint);
            } else if (iconType == ICON_VOL_LOW) {
                canvas.drawPath(path, fillPaint);
                float r1 = s * 0.18f;
                arcRect.set(cx + s * 0.02f - r1, cy - r1, cx + s * 0.02f + r1, cy + r1);
                canvas.drawArc(arcRect, -48f, 96f, false, strokePaint);
            } else if (iconType == ICON_VOL_HIGH) {
                canvas.drawPath(path, fillPaint);
                float r1 = s * 0.16f;
                arcRect.set(cx + s * 0.02f - r1, cy - r1, cx + s * 0.02f + r1, cy + r1);
                canvas.drawArc(arcRect, -48f, 96f, false, strokePaint);
                float r2 = s * 0.30f;
                arcRect.set(cx + s * 0.02f - r2, cy - r2, cx + s * 0.02f + r2, cy + r2);
                canvas.drawArc(arcRect, -52f, 104f, false, strokePaint);
            } else if (iconType == ICON_AUDIO_OUTPUT) {
                canvas.drawPath(path, fillPaint);
                float r1 = s * 0.18f;
                arcRect.set(cx - r1, cy - r1, cx + r1, cy + r1);
                canvas.drawArc(arcRect, -210f, 240f, false, strokePaint);
                float r2 = s * 0.34f;
                arcRect.set(cx - r2, cy - r2, cx + r2, cy + r2);
                canvas.drawArc(arcRect, -210f, 240f, false, strokePaint);
            } else if (iconType == ICON_WIFI) {
                float baseY = cy + s * 0.26f;
                canvas.drawCircle(cx, baseY, s * 0.065f, fillPaint);
                float r1 = s * 0.20f;
                arcRect.set(cx - r1, baseY - r1, cx + r1, baseY + r1);
                canvas.drawArc(arcRect, -135f, 90f, false, strokePaint);
                float r2 = s * 0.36f;
                arcRect.set(cx - r2, baseY - r2, cx + r2, baseY + r2);
                canvas.drawArc(arcRect, -135f, 90f, false, strokePaint);
                float r3 = s * 0.52f;
                arcRect.set(cx - r3, baseY - r3, cx + r3, baseY + r3);
                canvas.drawArc(arcRect, -135f, 90f, false, strokePaint);
            } else if (iconType == ICON_DATA || iconType == ICON_BLUETOOTH) {
                canvas.drawPath(path, strokePaint);
            } else if (iconType == ICON_AIRPLANE || iconType == ICON_DND || iconType == ICON_TORCH) {
                canvas.drawPath(path, fillPaint);
            } else if (iconType == ICON_RINGER) {
                canvas.drawPath(path, fillPaint);
                barRect.set(cx - s * 0.28f, cy + s * 0.12f, cx + s * 0.28f, cy + s * 0.20f);
                canvas.drawRoundRect(barRect, s * 0.04f, s * 0.04f, fillPaint);
                canvas.drawCircle(cx, cy + s * 0.28f, s * 0.065f, fillPaint);
            } else if (iconType == ICON_VOL_MUTE) {
                canvas.drawPath(path, fillPaint);
                float x1 = cx + s * 0.14f;
                float x2 = cx + s * 0.34f;
                float y1 = cy - s * 0.10f;
                float y2 = cy + s * 0.10f;
                canvas.drawLine(x1, y1, x2, y2, strokePaint);
                canvas.drawLine(x2, y1, x1, y2, strokePaint);
            } else if (iconType == ICON_SUN) {
                canvas.drawCircle(cx, cy, s * 0.18f, fillPaint);
                float rIn = s * 0.27f;
                float rOut = s * 0.37f;
                for (int i = 0; i < 8; i++) {
                    double ang = i * (Math.PI / 4.0);
                    float dx = (float) Math.cos(ang);
                    float dy = (float) Math.sin(ang);
                    canvas.drawLine(cx + dx * rIn, cy + dy * rIn, cx + dx * rOut, cy + dy * rOut, strokePaint);
                }
            } else if (iconType == ICON_DARK_MODE) {
                float r = s * 0.30f;
                canvas.drawCircle(cx, cy, r, strokePaint);
                arcRect.set(cx - r, cy - r, cx + r, cy + r);
                canvas.drawArc(arcRect, -90f, 180f, true, fillPaint);
            } else if (iconType == ICON_NIGHT_LIGHT) {
                float r = s * 0.29f;
                canvas.drawCircle(cx, cy, r, strokePaint);
                canvas.drawCircle(cx, cy, s * 0.12f, fillPaint);
                canvas.drawLine(cx, cy - s * 0.40f, cx, cy - s * 0.33f, strokePaint);
                canvas.drawLine(cx, cy + s * 0.33f, cx, cy + s * 0.40f, strokePaint);
            } else if (iconType == ICON_AUTO_BRIGHT) {
                float r = s * 0.33f;
                canvas.drawCircle(cx, cy, r, strokePaint);
                canvas.drawLine(cx, cy - s * 0.16f, cx - s * 0.12f, cy + s * 0.14f, strokePaint);
                canvas.drawLine(cx, cy - s * 0.16f, cx + s * 0.12f, cy + s * 0.14f, strokePaint);
                canvas.drawLine(cx - s * 0.08f, cy + s * 0.04f, cx + s * 0.08f, cy + s * 0.04f, strokePaint);
            } else if (iconType == ICON_ALARM) {
                float r = s * 0.28f;
                canvas.drawCircle(cx, cy + s * 0.04f, r, strokePaint);
                canvas.drawLine(cx, cy + s * 0.04f, cx, cy - s * 0.10f, strokePaint);
                canvas.drawLine(cx, cy + s * 0.04f, cx + s * 0.11f, cy + s * 0.10f, strokePaint);
                canvas.drawLine(cx - s * 0.30f, cy - s * 0.24f, cx - s * 0.18f, cy - s * 0.33f, strokePaint);
                canvas.drawLine(cx + s * 0.18f, cy - s * 0.33f, cx + s * 0.30f, cy - s * 0.24f, strokePaint);
            } else if (iconType == ICON_HOTSPOT) {
                canvas.drawCircle(cx, cy, s * 0.07f, fillPaint);
                float r1 = s * 0.19f;
                arcRect.set(cx - r1, cy - r1, cx + r1, cy + r1);
                canvas.drawArc(arcRect, -48f, 96f, false, strokePaint);
                canvas.drawArc(arcRect, 132f, 96f, false, strokePaint);
                float r2 = s * 0.33f;
                arcRect.set(cx - r2, cy - r2, cx + r2, cy + r2);
                canvas.drawArc(arcRect, -52f, 104f, false, strokePaint);
                canvas.drawArc(arcRect, 128f, 104f, false, strokePaint);
            }
        } finally {
            canvas.restoreToCount(save);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        fillPaint.setAlpha(alpha);
        strokePaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        fillPaint.setColorFilter(colorFilter);
        strokePaint.setColorFilter(colorFilter);
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

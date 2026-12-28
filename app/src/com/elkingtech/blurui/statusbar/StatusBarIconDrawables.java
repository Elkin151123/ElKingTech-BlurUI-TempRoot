package com.elkingtech.blurui.statusbar;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import com.elkingtech.blurui.BlurPrefs;

/**
 * Drawables vectoriales puros Java 11 para la barra de estado estilo iOS 26 e iOS 27.
 *
 * - Cero asignaciones (new Paint/Path/Rect/RectF) dentro de draw(Canvas).
 * - Soporta espejo horizontal RTL via getLayoutDirection().
 * - Soporta tinte dinamico claro/oscuro heredado de DarkIconDispatcher.
 * - Estados: Dual SIM / sin servicio / avion (senal), sin internet / desconectado (Wi-Fi),
 *   carga verde, bateria baja <= 20% roja, ahorro de energia amarillo y ajuste de "100".
 */
public final class StatusBarIconDrawables {
    public static final int COLOR_CHARGING_GREEN = 0xFF34C759;
    public static final int COLOR_LOW_RED = 0xFFFF3B30;
    public static final int COLOR_SAVER_YELLOW = 0xFFFFD60A;

    private StatusBarIconDrawables() {}

    public static int clampLevel(int level, int min, int max) {
        if (level < min) return min;
        if (level > max) return max;
        return level;
    }

    private static int applyAlpha(int color, float alphaFactor) {
        int baseA = Color.alpha(color);
        int outA = Math.round(baseA * Math.max(0f, Math.min(1f, alphaFactor)));
        return Color.argb(outA, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static boolean isLightColor(int color) {
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        return (r * 299 + g * 587 + b * 114) >= 140000;
    }

    // -------------------------------------------------------------------------
    // 1. SENAL CELULAR (iOS 26: barras delgadas | iOS 27: capsulas gruesas)
    // -------------------------------------------------------------------------
    public static final class IosSignalDrawable extends Drawable {
        private int style = BlurPrefs.SB_STYLE_IOS_26;
        private int level = 4; // 0..4
        private boolean noService = false;
        private boolean airplane = false;
        private int tintColor = Color.WHITE;
        private int masterAlpha = 255;
        private float density = 3.0f;

        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint slashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF barRect = new RectF();

        public IosSignalDrawable(float density) {
            this.density = density > 0f ? density : 3.0f;
            barPaint.setStyle(Paint.Style.FILL);
            slashPaint.setStyle(Paint.Style.STROKE);
            slashPaint.setStrokeCap(Paint.Cap.ROUND);
        }

        public void updateState(int style, int level, boolean noService, boolean airplane, int tintColor) {
            int safeStyle = (style == BlurPrefs.SB_STYLE_IOS_27) ? BlurPrefs.SB_STYLE_IOS_27 : BlurPrefs.SB_STYLE_IOS_26;
            int safeLevel = clampLevel(level, 0, 4);
            if (this.style == safeStyle
                    && this.level == safeLevel
                    && this.noService == noService
                    && this.airplane == airplane
                    && this.tintColor == tintColor) {
                return;
            }
            this.style = safeStyle;
            this.level = safeLevel;
            this.noService = noService;
            this.airplane = airplane;
            this.tintColor = tintColor;
            invalidateSelf();
        }

        public void setStyle(int style) {
            int safe = (style == BlurPrefs.SB_STYLE_IOS_27) ? BlurPrefs.SB_STYLE_IOS_27 : BlurPrefs.SB_STYLE_IOS_26;
            if (this.style != safe) {
                this.style = safe;
                invalidateSelf();
            }
        }

        public void setTintColor(int tintColor) {
            if (this.tintColor != tintColor) {
                this.tintColor = tintColor;
                invalidateSelf();
            }
        }

        @Override
        public int getIntrinsicWidth() {
            return Math.round(17f * density);
        }

        @Override
        public int getIntrinsicHeight() {
            return Math.round(12f * density);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;

            float w = b.width();
            float h = b.height();
            float padX = w * 0.04f;
            float padY = h * 0.10f;
            float drawW = Math.max(1f, w - padX * 2f);
            float drawH = Math.max(1f, h - padY * 2f);
            float baseY = b.bottom - padY;

            boolean isRtl = (getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
            boolean ios27 = (style == BlurPrefs.SB_STYLE_IOS_27);

            float gapRatio = ios27 ? 0.24f : 0.34f;
            float barW = drawW / (4f + 3f * gapRatio);
            float gap = barW * gapRatio;
            float radius = ios27 ? (barW * 0.50f) : Math.max(1f, barW * 0.24f);

            int activeColor = applyAlpha(tintColor, masterAlpha / 255f);
            int inactiveColor = applyAlpha(tintColor, (masterAlpha / 255f) * 0.32f);

            canvas.save();
            if (isRtl) {
                canvas.scale(-1f, 1f, b.exactCenterX(), b.exactCenterY());
            }

            if (airplane || noService) {
                // Barras atenuadas (sin servicio / avion) con linea diagonal discreta si es avion
                barPaint.setColor(inactiveColor);
                for (int i = 0; i < 4; i++) {
                    float left = b.left + padX + i * (barW + gap);
                    float frac = 0.34f + i * 0.22f;
                    float top = baseY - drawH * frac;
                    barRect.set(left, top, left + barW, baseY);
                    canvas.drawRoundRect(barRect, radius, radius, barPaint);
                }
                if (airplane || (noService && level == 0)) {
                    slashPaint.setColor(activeColor);
                    slashPaint.setStrokeWidth(Math.max(1.2f, drawH * 0.09f));
                    canvas.drawLine(
                            b.left + padX, b.top + padY * 1.1f,
                            b.right - padX, baseY - padY * 0.1f,
                            slashPaint);
                }
                canvas.restore();
                return;
            }

            for (int i = 0; i < 4; i++) {
                float left = b.left + padX + i * (barW + gap);
                float frac = 0.34f + i * 0.22f;
                float top = baseY - drawH * frac;
                barRect.set(left, top, left + barW, baseY);
                barPaint.setColor((i < level) ? activeColor : inactiveColor);
                canvas.drawRoundRect(barRect, radius, radius, barPaint);
            }
            canvas.restore();
        }

        @Override
        public void setAlpha(int alpha) {
            if (masterAlpha != alpha) {
                masterAlpha = alpha;
                invalidateSelf();
            }
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            barPaint.setColorFilter(colorFilter);
            slashPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // -------------------------------------------------------------------------
    // 2. WI-FI (iOS 26: corte recto + cuna puntiaguda | iOS 27: ROUND + gota)
    // -------------------------------------------------------------------------
    public static final class IosWifiDrawable extends Drawable {
        private int style = BlurPrefs.SB_STYLE_IOS_26;
        private int level = 3; // 0..4
        private boolean noInternet = false;
        private boolean connected = true;
        private int tintColor = Color.WHITE;
        private int masterAlpha = 255;
        private float density = 3.0f;

        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arcRect = new RectF();
        private final Path wedgePath = new Path();

        public IosWifiDrawable(float density) {
            this.density = density > 0f ? density : 3.0f;
            arcPaint.setStyle(Paint.Style.STROKE);
            dotPaint.setStyle(Paint.Style.FILL);
            badgePaint.setStyle(Paint.Style.FILL);
        }

        public void updateState(int style, int level, boolean connected, boolean noInternet, int tintColor) {
            int safeStyle = (style == BlurPrefs.SB_STYLE_IOS_27) ? BlurPrefs.SB_STYLE_IOS_27 : BlurPrefs.SB_STYLE_IOS_26;
            int safeLevel = clampLevel(level, 0, 4);
            if (this.style == safeStyle
                    && this.level == safeLevel
                    && this.connected == connected
                    && this.noInternet == noInternet
                    && this.tintColor == tintColor) {
                return;
            }
            this.style = safeStyle;
            this.level = safeLevel;
            this.connected = connected;
            this.noInternet = noInternet;
            this.tintColor = tintColor;
            invalidateSelf();
        }

        public void setStyle(int style) {
            int safe = (style == BlurPrefs.SB_STYLE_IOS_27) ? BlurPrefs.SB_STYLE_IOS_27 : BlurPrefs.SB_STYLE_IOS_26;
            if (this.style != safe) {
                this.style = safe;
                invalidateSelf();
            }
        }

        public void setTintColor(int tintColor) {
            if (this.tintColor != tintColor) {
                this.tintColor = tintColor;
                invalidateSelf();
            }
        }

        @Override
        public int getIntrinsicWidth() {
            return Math.round(16f * density);
        }

        @Override
        public int getIntrinsicHeight() {
            return Math.round(12f * density);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;

            float w = b.width();
            float h = b.height();
            float cx = b.exactCenterX();
            float bottomY = b.bottom - h * 0.14f;
            float maxR = Math.min(w * 0.48f, h * 0.78f);

            boolean ios27 = (style == BlurPrefs.SB_STYLE_IOS_27);
            float stroke = Math.max(1.1f, maxR * (ios27 ? 0.155f : 0.165f));
            arcPaint.setStrokeWidth(stroke);
            arcPaint.setStrokeCap(ios27 ? Paint.Cap.ROUND : Paint.Cap.BUTT);

            int activeColor = applyAlpha(tintColor, masterAlpha / 255f);
            int inactiveColor = applyAlpha(tintColor, (masterAlpha / 255f) * 0.30f);

            // Normalizamos nivel 0..4 en 3 zonas visuales (gota/cuna + arco medio + arco exterior)
            int activeRings = !connected ? 0 : (level >= 3 ? 3 : (level == 2 ? 2 : (level == 1 ? 1 : 0)));

            // Arco exterior (nivel 3+)
            float rOuter = maxR - stroke * 0.5f;
            arcRect.set(cx - rOuter, bottomY - rOuter, cx + rOuter, bottomY + rOuter);
            arcPaint.setColor(activeRings >= 3 ? activeColor : inactiveColor);
            canvas.drawArc(arcRect, -135f, 90f, false, arcPaint);

            // Arco medio (nivel 2+)
            float rMid = rOuter * 0.65f;
            arcRect.set(cx - rMid, bottomY - rMid, cx + rMid, bottomY + rMid);
            arcPaint.setColor(activeRings >= 2 ? activeColor : inactiveColor);
            canvas.drawArc(arcRect, -135f, 90f, false, arcPaint);

            // Base inferior: gota suave en iOS 27, cuna triangular puntiaguda en iOS 26
            dotPaint.setColor(activeRings >= 1 ? activeColor : inactiveColor);
            if (ios27) {
                float dotR = Math.max(1.2f, rOuter * 0.175f);
                canvas.drawCircle(cx, bottomY - dotR * 0.35f, dotR, dotPaint);
            } else {
                float wR = rOuter * 0.31f;
                wedgePath.rewind();
                wedgePath.moveTo(cx, bottomY + wR * 0.12f);
                wedgePath.lineTo(cx - wR * 0.72f, bottomY - wR * 0.72f);
                wedgePath.quadTo(cx, bottomY - wR * 1.05f, cx + wR * 0.72f, bottomY - wR * 0.72f);
                wedgePath.close();
                canvas.drawPath(wedgePath, dotPaint);
            }

            // Indicador discreto de sin internet (signo "!" / barra diagonal)
            if (connected && noInternet) {
                float exX = b.right - w * 0.14f;
                float exTop = b.top + h * 0.42f;
                float exBot = b.bottom - h * 0.18f;
                badgePaint.setColor(COLOR_SAVER_YELLOW);
                badgePaint.setStrokeWidth(Math.max(1.2f, stroke * 0.72f));
                badgePaint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(exX, exTop, exX, exBot - stroke * 0.9f, badgePaint);
                canvas.drawCircle(exX, exBot, Math.max(0.9f, stroke * 0.38f), badgePaint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            if (masterAlpha != alpha) {
                masterAlpha = alpha;
                invalidateSelf();
            }
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            arcPaint.setColorFilter(colorFilter);
            dotPaint.setColorFilter(colorFilter);
            badgePaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // -------------------------------------------------------------------------
    // 3. BATERIA (iOS 26: marco gris separado | iOS 27: capsula solida + % legible)
    // -------------------------------------------------------------------------
    public static final class IosBatteryDrawable extends Drawable {
        private int style = BlurPrefs.SB_STYLE_IOS_26;
        private int level = 100;
        private boolean charging = false;
        private boolean powerSave = false;
        private boolean drawPercentText = false;
        private boolean drawPercentSide = false;
        private int tintColor = Color.WHITE;
        private int masterAlpha = 255;
        private float density = 3.0f;

        private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint nubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint boltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint.FontMetrics fontMetrics = new Paint.FontMetrics();
        private final RectF bodyRect = new RectF();
        private final RectF fillRect = new RectF();
        private final RectF nubRect = new RectF();
        private final Path clipPath = new Path();
        private final Path boltPath = new Path();

        public IosBatteryDrawable(float density) {
            this.density = density > 0f ? density : 3.0f;
            framePaint.setStyle(Paint.Style.STROKE);
            fillPaint.setStyle(Paint.Style.FILL);
            nubPaint.setStyle(Paint.Style.FILL);
            boltPaint.setStyle(Paint.Style.FILL);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        }

        public void updateState(
                int style,
                int level,
                boolean charging,
                boolean powerSave,
                boolean drawPercentText,
                int tintColor) {
            updateState(style, level, charging, powerSave, drawPercentText, false, tintColor);
        }

        public void updateState(
                int style,
                int level,
                boolean charging,
                boolean powerSave,
                boolean drawPercentText,
                boolean drawPercentSide,
                int tintColor) {
            int safeStyle = (style == BlurPrefs.SB_STYLE_IOS_27) ? BlurPrefs.SB_STYLE_IOS_27 : BlurPrefs.SB_STYLE_IOS_26;
            int safeLevel = clampLevel(level, 0, 100);
            boolean safeSide = (safeStyle == BlurPrefs.SB_STYLE_IOS_26) && drawPercentSide;
            if (this.style == safeStyle
                    && this.level == safeLevel
                    && this.charging == charging
                    && this.powerSave == powerSave
                    && this.drawPercentText == drawPercentText
                    && this.drawPercentSide == safeSide
                    && this.tintColor == tintColor) {
                return;
            }
            this.style = safeStyle;
            this.level = safeLevel;
            this.charging = charging;
            this.powerSave = powerSave;
            this.drawPercentText = drawPercentText;
            this.drawPercentSide = safeSide;
            this.tintColor = tintColor;
            invalidateSelf();
        }

        public void setStyle(int style) {
            int safe = (style == BlurPrefs.SB_STYLE_IOS_27) ? BlurPrefs.SB_STYLE_IOS_27 : BlurPrefs.SB_STYLE_IOS_26;
            if (this.style != safe) {
                this.style = safe;
                invalidateSelf();
            }
        }

        public void setTintColor(int tintColor) {
            if (this.tintColor != tintColor) {
                this.tintColor = tintColor;
                invalidateSelf();
            }
        }

        @Override
        public int getIntrinsicWidth() {
            if (style == BlurPrefs.SB_STYLE_IOS_27 && drawPercentText) {
                return Math.round(28f * density);
            }
            if (style == BlurPrefs.SB_STYLE_IOS_26 && drawPercentSide) {
                return Math.round(44f * density);
            }
            return Math.round(25f * density);
        }

        @Override
        public int getIntrinsicHeight() {
            return Math.round(12f * density);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;

            float w = b.width();
            float h = b.height();
            float padY = h * 0.06f;
            float bodyH = Math.max(4f, h - padY * 2f);
            float nubW = Math.max(1.2f, w * 0.070f);
            boolean ios27 = (style == BlurPrefs.SB_STYLE_IOS_27);
            boolean sidePct = (!ios27 && drawPercentSide);
            float sideAreaW = sidePct ? (w * 0.42f) : 0f;
            float iconW = Math.max(8f, w - sideAreaW);
            float nubGap = ios27 ? 0f : Math.max(0.8f, iconW * 0.042f);
            float bodyW = Math.max(6f, iconW - nubW - nubGap - iconW * 0.035f);
            float bodyLeft = b.left + iconW * 0.015f;
            float bodyTop = b.top + padY;

            boolean isRtl = (getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
            float alphaScale = masterAlpha / 255f;

            int activeFill = resolveFillColor(alphaScale);
            int baseTrack = ios27
                    ? applyAlpha(tintColor, alphaScale * (isLightColor(tintColor) ? 0.30f : 0.24f))
                    : applyAlpha(tintColor, alphaScale * 0.42f);

            canvas.save();
            if (isRtl) {
                canvas.scale(-1f, 1f, b.exactCenterX(), b.exactCenterY());
            }

            if (ios27) {
                // iOS 27: capsula solida sin marco gris exterior + polo unido al borde
                float r = bodyH * 0.38f;
                bodyRect.set(bodyLeft, bodyTop, bodyLeft + bodyW, bodyTop + bodyH);
                fillPaint.setColor(baseTrack);
                canvas.drawRoundRect(bodyRect, r, r, fillPaint);

                // Nivel de carga recortado con bordes redondeados de la capsula
                float fillRight = bodyLeft + bodyW * (level / 100f);
                clipPath.rewind();
                clipPath.addRoundRect(bodyRect, r, r, Path.Direction.CW);
                canvas.save();
                canvas.clipPath(clipPath);
                fillRect.set(bodyLeft, bodyTop, fillRight, bodyTop + bodyH);
                fillPaint.setColor(activeFill);
                canvas.drawRect(fillRect, fillPaint);
                canvas.restore();

                // Polo pegado al borde derecho (solido cuando >= 98%)
                float nubH = bodyH * 0.38f;
                float nubTop = bodyTop + (bodyH - nubH) * 0.5f;
                float nubLeft = bodyRect.right - Math.max(0.6f, nubW * 0.25f);
                nubRect.set(nubLeft, nubTop, bodyRect.right + nubW, nubTop + nubH);
                nubPaint.setColor(level >= 98 ? activeFill : baseTrack);
                canvas.drawRoundRect(nubRect, nubW * 0.6f, nubW * 0.6f, nubPaint);

                // Evita apilar rayo y texto dentro de 28dp (especialmente en 100%)
                if (drawPercentText) {
                    drawDualPassPercent(canvas, bodyRect, fillRight, isRtl, activeFill, alphaScale);
                } else if (charging) {
                    drawDualPassBolt(canvas, bodyRect, fillRight, activeFill, alphaScale);
                }
            } else {
                // iOS 26: marco exterior translucido con margen interior reducido (~0.3-0.5dp)
                float stroke = Math.max(1f, bodyH * 0.09f);
                float r = bodyH * 0.29f;
                float halfS = stroke * 0.5f;
                bodyRect.set(bodyLeft + halfS, bodyTop + halfS, bodyLeft + bodyW - halfS, bodyTop + bodyH - halfS);
                framePaint.setStrokeWidth(stroke);
                framePaint.setColor(baseTrack);
                canvas.drawRoundRect(bodyRect, r, r, framePaint);

                float inset = stroke + Math.max(0.45f, bodyH * 0.045f);
                float innerW = Math.max(1f, bodyW - inset * 2f);
                float innerH = Math.max(1f, bodyH - inset * 2f);
                float innerR = Math.max(0.8f, r - inset * 0.6f);
                float fillW = Math.max(level > 0 ? innerR : 0f, innerW * (level / 100f));
                fillRect.set(bodyLeft + inset, bodyTop + inset, bodyLeft + inset + fillW, bodyTop + inset + innerH);
                fillPaint.setColor(activeFill);
                if (fillW > 0f) {
                    canvas.drawRoundRect(fillRect, innerR, innerR, fillPaint);
                }

                // Polo derecho separado
                float nubH = bodyH * 0.38f;
                float nubTop = bodyTop + (bodyH - nubH) * 0.5f;
                float nubLeft = bodyLeft + bodyW + nubGap;
                nubRect.set(nubLeft, nubTop, nubLeft + nubW, nubTop + nubH);
                nubPaint.setColor(baseTrack);
                canvas.drawRoundRect(nubRect, nubW * 0.5f, nubW * 0.5f, nubPaint);

                // Rayo o porcentaje opcional en iOS 26
                if (charging && !drawPercentText) {
                    drawDualPassBolt(canvas, bodyRect, fillRect.right, activeFill, alphaScale);
                } else if (drawPercentText) {
                    drawDualPassPercent(canvas, bodyRect, fillRect.right, isRtl, activeFill, alphaScale);
                }
                if (sidePct) {
                    String sideLabel = level + "%";
                    textPaint.setLetterSpacing(0f);
                    textPaint.setTextSize(bodyH * 0.78f);
                    float sideRight = b.right - Math.max(1f, w * 0.01f);
                    float sideCenterX = (nubRect.right + sideRight) * 0.5f;
                    textPaint.getFontMetrics(fontMetrics);
                    float sideBaseY = bodyRect.centerY() - (fontMetrics.ascent + fontMetrics.descent) * 0.5f;
                    textPaint.setColor(applyAlpha(tintColor, alphaScale));
                    canvas.save();
                    if (isRtl) {
                        canvas.scale(-1f, 1f, sideCenterX, bodyRect.centerY());
                    }
                    canvas.drawText(sideLabel, sideCenterX, sideBaseY, textPaint);
                    canvas.restore();
                }
            }

            canvas.restore();
        }

        private int resolveFillColor(float alphaScale) {
            if (powerSave) return applyAlpha(COLOR_SAVER_YELLOW, alphaScale);
            if (charging) return applyAlpha(COLOR_CHARGING_GREEN, alphaScale);
            if (level <= 20) return applyAlpha(COLOR_LOW_RED, alphaScale);
            return applyAlpha(tintColor, alphaScale);
        }

        private void drawDualPassPercent(
                Canvas canvas,
                RectF capsule,
                float splitX,
                boolean isRtl,
                int fillColor,
                float alphaScale) {
            String label = String.valueOf(level);
            float maxTextH = capsule.height() * (level >= 100 ? 0.66f : 0.71f);
            float maxTextW = capsule.width() * (level >= 100 ? 0.84f : 0.80f);
            float size = maxTextH;
            textPaint.setLetterSpacing(level >= 100 ? -0.025f : 0.015f);
            textPaint.setTextSize(size);
            float measuredW = textPaint.measureText(label);
            if (measuredW > maxTextW && measuredW > 0f) {
                size = size * (maxTextW / measuredW);
                textPaint.setTextSize(size);
            }
            textPaint.getFontMetrics(fontMetrics);
            float baselineY = capsule.centerY() - (fontMetrics.ascent + fontMetrics.descent) * 0.5f;

            // Color inverso sobre relleno activo; color de tinte sobre pista vacia
            int onFill = isLightColor(fillColor) ? 0xFF0A0D12 : 0xFFFFFFFF;
            int onTrack = applyAlpha(tintColor, alphaScale);
            if (onFill == onTrack) {
                onFill = isLightColor(tintColor) ? 0xFF0A0D12 : 0xFFFFFFFF;
            }

            canvas.save();
            if (isRtl) {
                // Des-espejar solo los digitos para que "92" / "100" nunca salgan al reves
                canvas.scale(-1f, 1f, capsule.centerX(), capsule.centerY());
                float mirroredSplit = capsule.left + capsule.right - splitX;
                // Sobre relleno (ahora lado derecho)
                canvas.save();
                canvas.clipRect(mirroredSplit, capsule.top, capsule.right, capsule.bottom);
                textPaint.setColor(onFill);
                canvas.drawText(label, capsule.centerX(), baselineY, textPaint);
                canvas.restore();
                // Sobre pista vacia (ahora lado izquierdo)
                canvas.save();
                canvas.clipRect(capsule.left, capsule.top, mirroredSplit, capsule.bottom);
                textPaint.setColor(onTrack);
                canvas.drawText(label, capsule.centerX(), baselineY, textPaint);
                canvas.restore();
            } else {
                // Parte cubierta por el relleno
                canvas.save();
                canvas.clipRect(capsule.left, capsule.top, splitX, capsule.bottom);
                textPaint.setColor(onFill);
                canvas.drawText(label, capsule.centerX(), baselineY, textPaint);
                canvas.restore();
                // Parte vacia de la capsula
                canvas.save();
                canvas.clipRect(splitX, capsule.top, capsule.right, capsule.bottom);
                textPaint.setColor(onTrack);
                canvas.drawText(label, capsule.centerX(), baselineY, textPaint);
                canvas.restore();
            }
            canvas.restore();
        }

        private void drawDualPassBolt(
                Canvas canvas, RectF capsule, float splitX, int fillColor, float alphaScale) {
            float cx = capsule.centerX();
            float cy = capsule.centerY();
            float bh = capsule.height() * 0.72f;
            float bw = bh * 0.62f;

            boltPath.rewind();
            boltPath.moveTo(cx + bw * 0.10f, cy - bh * 0.50f);
            boltPath.lineTo(cx - bw * 0.42f, cy + bh * 0.04f);
            boltPath.lineTo(cx - bw * 0.02f, cy + bh * 0.04f);
            boltPath.lineTo(cx - bw * 0.14f, cy + bh * 0.50f);
            boltPath.lineTo(cx + bw * 0.42f, cy - bh * 0.06f);
            boltPath.lineTo(cx + bw * 0.02f, cy - bh * 0.06f);
            boltPath.close();

            int onFill = isLightColor(fillColor) ? 0xFF0A0D12 : 0xFFFFFFFF;
            int onTrack = applyAlpha(tintColor, alphaScale);

            canvas.save();
            canvas.clipRect(capsule.left, capsule.top, splitX, capsule.bottom);
            boltPaint.setColor(onFill);
            canvas.drawPath(boltPath, boltPaint);
            canvas.restore();

            canvas.save();
            canvas.clipRect(splitX, capsule.top, capsule.right, capsule.bottom);
            boltPaint.setColor(onTrack);
            canvas.drawPath(boltPath, boltPaint);
            canvas.restore();
        }

        @Override
        public void setAlpha(int alpha) {
            if (masterAlpha != alpha) {
                masterAlpha = alpha;
                invalidateSelf();
            }
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            framePaint.setColorFilter(colorFilter);
            fillPaint.setColorFilter(colorFilter);
            nubPaint.setColorFilter(colorFilter);
            textPaint.setColorFilter(colorFilter);
            boltPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}

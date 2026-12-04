package com.elkingtech.blurui.glass;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import com.elkingtech.blurui.BlurPrefs;
import java.util.Arrays;

/**
 * Motor óptico original de ElKing Tech Solutions para superficies Liquid Glass (iOS 26 style).
 * Cachea los LinearGradient nativos en coordenadas locales por (tamaño cuantizado + config),
 * evitando asignaciones Skia/GC por frame en barras de volumen (60-120fps) y Centro de Control.
 */
public final class LiquidGlassRenderer {
    private static final int SHADER_CACHE_CAP = 24;
    private static final float[] POS_BODY = new float[]{0f, 0.45f, 1f};
    private static final float[] POS_DIAG = new float[]{0f, 0.30f, 0.62f, 1f};
    private static final float[] POS_REFRACT = new float[]{0f, 0.25f, 0.52f, 0.80f, 1f};
    private static final float[] POS_RIM = new float[]{0f, 0.24f, 0.50f, 0.78f, 1f};

    private LiquidGlassRenderer() {}

    public static final class Config {
        public final int style;
        public final int blurRadius;
        public final int refractionPct;
        public final int reflectionPct;
        public final int rimPct;
        public final int shadowPct;
        public final float density;
        private final int cachedSig;

        public Config(int style, int blurRadius, int refractionPct,
                      int reflectionPct, int rimPct, int shadowPct, float density) {
            this.style = style;
            this.blurRadius = clampInt(blurRadius, 8, 64);
            this.refractionPct = clampInt(refractionPct, 0, 100);
            this.reflectionPct = clampInt(reflectionPct, 0, 150);
            this.rimPct = clampInt(rimPct, 0, 150);
            this.shadowPct = clampInt(shadowPct, 0, 150);
            this.density = (density > 0f) ? density : 3.0f;
            int h = this.style;
            h = h * 31 + this.blurRadius;
            h = h * 31 + this.refractionPct;
            h = h * 31 + this.reflectionPct;
            h = h * 31 + this.rimPct;
            h = h * 31 + this.shadowPct;
            h = h * 31 + Math.round(this.density * 100f);
            this.cachedSig = h;
        }

        public int signature() {
            return cachedSig;
        }
    }

    private static final class ShaderSet {
        final LinearGradient bodyGrad;
        final LinearGradient diagGrad;
        final LinearGradient sheenGrad;
        final LinearGradient refractGrad;
        final LinearGradient rimGrad;
        final float sheenH;

        ShaderSet(float w, float h, Config cfg, boolean drawBodyFill) {
            float d = cfg.density;
            float shadowFactor = clampFloat(cfg.shadowPct / 100f, 0f, 1.5f);
            float reflectFactor = clampFloat(cfg.reflectionPct / 100f, 0f, 1.5f);
            float refractFactor = clampFloat(cfg.refractionPct / 100f, 0f, 1.0f);
            float rimFactor = clampFloat(cfg.rimPct / 100f, 0f, 1.5f);

            if (drawBodyFill) {
                int[] bodyColors;
                if (cfg.style == BlurPrefs.STYLE_FROSTED) {
                    int topA = clampInt(Math.round(52f + 22f * shadowFactor), 36, 98);
                    int midA = clampInt(Math.round(30f + 24f * shadowFactor), 20, 78);
                    int botA = clampInt(Math.round(38f + 28f * shadowFactor), 24, 92);
                    bodyColors = new int[]{
                            Color.argb(topA, 242, 248, 255),
                            Color.argb(midA, 200, 218, 236),
                            Color.argb(botA, 150, 178, 208)
                    };
                } else if (cfg.style == BlurPrefs.STYLE_SMOKED) {
                    int topA = clampInt(Math.round(48f + 44f * shadowFactor), 28, 128);
                    int midA = clampInt(Math.round(42f + 48f * shadowFactor), 24, 134);
                    int botA = clampInt(Math.round(58f + 56f * shadowFactor), 36, 156);
                    bodyColors = new int[]{
                            Color.argb(topA, 26, 36, 54),
                            Color.argb(midA, 11, 17, 28),
                            Color.argb(botA, 7, 11, 18)
                    };
                } else {
                    int topA = clampInt(Math.round(28f + 16f * reflectFactor), 18, 56);
                    int midA = clampInt(Math.round(12f + 34f * shadowFactor), 8, 72);
                    int botA = clampInt(Math.round(18f + 44f * shadowFactor), 12, 88);
                    bodyColors = new int[]{
                            Color.argb(topA, 224, 244, 255),
                            Color.argb(midA, 16, 26, 40),
                            Color.argb(botA, 9, 18, 32)
                    };
                }
                this.bodyGrad = new LinearGradient(
                        0f, 0f, 0f, h,
                        bodyColors, POS_BODY, Shader.TileMode.CLAMP);
            } else {
                this.bodyGrad = null;
            }

            if (reflectFactor > 0.01f) {
                int diagTop = clampInt(Math.round(48f * reflectFactor), 0, 86);
                int diagMid = clampInt(Math.round(12f * reflectFactor), 0, 26);
                int diagBot = clampInt(Math.round(22f * reflectFactor), 0, 40);
                int bounceColor = (cfg.style == BlurPrefs.STYLE_FROSTED)
                        ? Color.argb(diagBot, 255, 255, 255)
                        : Color.argb(diagBot, 165, 240, 255);
                this.diagGrad = new LinearGradient(
                        0f, 0f, w, h,
                        new int[]{
                                Color.argb(diagTop, 255, 255, 255),
                                Color.argb(diagMid, 240, 250, 255),
                                Color.TRANSPARENT,
                                bounceColor
                        },
                        POS_DIAG,
                        Shader.TileMode.CLAMP);

                float sh = Math.min(h * 0.28f, 28f * d);
                this.sheenH = sh;
                if (sh >= 6f) {
                    int sheenA = clampInt(Math.round(34f * reflectFactor), 0, 62);
                    this.sheenGrad = new LinearGradient(
                            0f, 0f, 0f, sh,
                            Color.argb(sheenA, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP);
                } else {
                    this.sheenGrad = null;
                }
            } else {
                this.diagGrad = null;
                this.sheenGrad = null;
                this.sheenH = 0f;
            }

            if (refractFactor > 0.01f) {
                int topRef = clampInt(Math.round(98f * refractFactor), 0, 130);
                int iceRef = clampInt(Math.round(38f * refractFactor), 0, 56);
                int cyanRef = clampInt(Math.round(52f * refractFactor), 0, 74);
                int botRef = clampInt(Math.round(88f * refractFactor), 0, 120);
                this.refractGrad = new LinearGradient(
                        0f, 0f, w, h,
                        new int[]{
                                Color.argb(topRef, 255, 255, 255),
                                Color.argb(iceRef, 190, 240, 255),
                                Color.TRANSPARENT,
                                Color.argb(cyanRef, 0, 229, 255),
                                Color.argb(botRef, 145, 244, 255)
                        },
                        POS_REFRACT,
                        Shader.TileMode.CLAMP);
            } else {
                this.refractGrad = null;
            }

            if (rimFactor > 0.01f) {
                int a0 = clampInt(Math.round(178f * rimFactor), 0, 242);
                int a1 = clampInt(Math.round(78f * rimFactor), 0, 128);
                int a2 = clampInt(Math.round(30f * rimFactor), 0, 62);
                int a3 = clampInt(Math.round(84f * rimFactor), 0, 136);
                int a4 = clampInt(Math.round(145f * rimFactor), 0, 212);
                boolean frosted = (cfg.style == BlurPrefs.STYLE_FROSTED);
                this.rimGrad = new LinearGradient(
                        0f, 0f, w, h,
                        new int[]{
                                Color.argb(a0, 255, 255, 255),
                                Color.argb(a1, 240, 250, 255),
                                Color.argb(a2, 255, 255, 255),
                                frosted ? Color.argb(a3, 255, 255, 255) : Color.argb(a3, 130, 238, 255),
                                frosted ? Color.argb(a4, 245, 250, 255) : Color.argb(a4, 175, 246, 255)
                        },
                        POS_RIM,
                        Shader.TileMode.CLAMP);
            } else {
                this.rimGrad = null;
            }
        }
    }

    private static final class Scratch {
        final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path clipPath = new Path();
        final RectF localRect = new RectF();
        final RectF workRect = new RectF();
        final RectF topSheenRect = new RectF();

        int cachedSig = Integer.MIN_VALUE;
        final long[] cacheKeys = new long[SHADER_CACHE_CAP];
        final ShaderSet[] cacheVals = new ShaderSet[SHADER_CACHE_CAP];
        int cacheWriteIdx = 0;

        Scratch() {
            fillPaint.setStyle(Paint.Style.FILL);
            strokePaint.setStyle(Paint.Style.STROKE);
        }

        ShaderSet getOrCreateShaders(int qw, int qh, Config cfg, boolean drawBodyFill) {
            int sig = cfg.signature();
            if (cachedSig != sig) {
                Arrays.fill(cacheVals, null);
                Arrays.fill(cacheKeys, 0L);
                cachedSig = sig;
                cacheWriteIdx = 0;
            }
            long key = (((long) qw) << 17) | (((long) qh) << 1) | (drawBodyFill ? 1L : 0L);
            for (int i = 0; i < SHADER_CACHE_CAP; i++) {
                if (cacheKeys[i] == key && cacheVals[i] != null) {
                    return cacheVals[i];
                }
            }
            ShaderSet created = new ShaderSet((float) qw, (float) qh, cfg, drawBodyFill);
            cacheKeys[cacheWriteIdx] = key;
            cacheVals[cacheWriteIdx] = created;
            cacheWriteIdx = (cacheWriteIdx + 1) % SHADER_CACHE_CAP;
            return created;
        }
    }

    private static final ThreadLocal<Scratch> SCRATCH = new ThreadLocal<Scratch>() {
        @Override
        protected Scratch initialValue() {
            return new Scratch();
        }
    };

    public static float resolveCornerRadius(int w, int h, float density, float overridePx) {
        float maxR = Math.max(0f, Math.min(w, h) * 0.5f);
        if (overridePx > 0f) {
            return Math.min(overridePx, maxR);
        }
        if (w > 0 && h > 0) {
            if (Math.abs(w - h) < Math.round(14f * density)) {
                return maxR;
            }
            if (w > h * 1.45f) {
                return h * 0.5f;
            }
            if (h > w * 1.45f) {
                return w * 0.5f;
            }
        }
        return Math.min(24f * density, maxR);
    }

    public static void drawGlassSurface(Canvas canvas, RectF rect, float cornerRadius,
                                        Config cfg, boolean drawBodyFill) {
        if (canvas == null || rect == null || cfg == null) return;
        float w = rect.width();
        float h = rect.height();
        if (w < 8f || h < 8f) return;

        float r = Math.max(0f, Math.min(cornerRadius, Math.min(w, h) * 0.5f));
        float d = cfg.density;
        Scratch s = SCRATCH.get();
        if (s == null) return;

        int qw = Math.max(8, (Math.round(w) + 1) & ~1);
        int qh = Math.max(8, (Math.round(h) + 1) & ~1);
        ShaderSet shaders = s.getOrCreateShaders(qw, qh, cfg, drawBodyFill);

        float refractFactor = clampFloat(cfg.refractionPct / 100f, 0f, 1.0f);
        float rimFactor = clampFloat(cfg.rimPct / 100f, 0f, 1.5f);

        int outerSave = canvas.save();
        try {
            canvas.translate(rect.left, rect.top);
            s.localRect.set(0f, 0f, w, h);

            int innerSave = canvas.save();
            try {
                s.clipPath.reset();
                s.clipPath.addRoundRect(s.localRect, r, r, Path.Direction.CW);
                canvas.clipPath(s.clipPath);

                // Capa A: Cuerpo translúcido y tinte óptico
                if (shaders.bodyGrad != null) {
                    s.fillPaint.setShader(shaders.bodyGrad);
                    canvas.drawRect(s.localRect, s.fillPaint);
                }

                // Capa B: Reflexión especular diagonal + menisco superior
                if (shaders.diagGrad != null) {
                    s.fillPaint.setShader(shaders.diagGrad);
                    canvas.drawRect(s.localRect, s.fillPaint);

                    if (shaders.sheenGrad != null && shaders.sheenH >= 6f) {
                        s.topSheenRect.set(0f, 0f, w, Math.min(h * 0.28f, shaders.sheenH));
                        s.fillPaint.setShader(shaders.sheenGrad);
                        canvas.drawRect(s.topSheenRect, s.fillPaint);
                    }
                }

                // Capa C: Halo interno de refracción óptica
                if (shaders.refractGrad != null && refractFactor > 0.01f) {
                    float strokeW = (1.3f + 2.3f * refractFactor) * d;
                    float inset = Math.max(1f, strokeW * 0.55f);
                    if (w > inset * 3f && h > inset * 3f) {
                        s.workRect.set(inset, inset, w - inset, h - inset);
                        float innerR = Math.max(0f, r - inset);
                        s.strokePaint.setStrokeWidth(strokeW);
                        s.strokePaint.setShader(shaders.refractGrad);
                        canvas.drawRoundRect(s.workRect, innerR, innerR, s.strokePaint);
                    }
                }
            } finally {
                canvas.restoreToCount(innerSave);
            }

            // Capa D: Borde direccional luminoso (Rim)
            if (shaders.rimGrad != null && rimFactor > 0.01f) {
                float rimW = Math.max(1.25f, (0.80f + 0.72f * rimFactor) * d);
                float half = rimW * 0.5f;
                if (w > rimW * 2f && h > rimW * 2f) {
                    s.workRect.set(half, half, w - half, h - half);
                    float rimR = Math.max(0f, r - half);
                    s.strokePaint.setStrokeWidth(rimW);
                    s.strokePaint.setShader(shaders.rimGrad);
                    canvas.drawRoundRect(s.workRect, rimR, rimR, s.strokePaint);
                }
            }
        } finally {
            canvas.restoreToCount(outerSave);
            s.fillPaint.setShader(null);
            s.strokePaint.setShader(null);
        }
    }

    public static final class LiquidGlassOverlayDrawable extends Drawable {
        private final Config cfg;
        private final float cornerOverridePx;
        private final boolean drawBodyFill;
        private final RectF boundsF = new RectF();

        public LiquidGlassOverlayDrawable(Config cfg, float cornerOverridePx, boolean drawBodyFill) {
            this.cfg = cfg;
            this.cornerOverridePx = cornerOverridePx;
            this.drawBodyFill = drawBodyFill;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b == null || b.width() <= 0 || b.height() <= 0) return;
            boundsF.set(b);
            float corner = resolveCornerRadius(b.width(), b.height(), cfg.density, cornerOverridePx);
            drawGlassSurface(canvas, boundsF, corner, cfg, drawBodyFill);
        }

        @Override
        public void getOutline(Outline outline) {
            if (Build.VERSION.SDK_INT < 21 || outline == null) return;
            Rect b = getBounds();
            if (b == null || b.width() <= 0 || b.height() <= 0) {
                outline.setEmpty();
                return;
            }
            float corner = resolveCornerRadius(b.width(), b.height(), cfg.density, cornerOverridePx);
            outline.setRoundRect(b, corner);
            outline.setAlpha(1f);
        }

        @Override
        public void setAlpha(int alpha) {}

        @Override
        public void setColorFilter(ColorFilter colorFilter) {}

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static float clampFloat(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}

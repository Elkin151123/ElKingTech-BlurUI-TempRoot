package com.elkingtech.blurui.hook;

import android.app.KeyguardManager;
import android.app.WallpaperManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import com.elkingtech.blurui.glass.LiquidGlassRenderer;

/**
 * Proveedor ligero de fondo en caché (backdrop) para el Centro de Control en SystemUI.
 * Inspirado en el patrón Backdrop + CCHost de dev.flexy.controlcenter:
 * - No modifica propiedades del sistema (seguro en Temp-Root).
 * - Funciona aunque SurfaceFlinger tenga mBlurEnabled=false en XOS 16.
 * - Aplica caché a baja resolución, rate-limit y limpieza en SCREEN_OFF / rotación.
 */
public final class CcBackdropProvider {

    private static final long MIN_REFRESH_INTERVAL_MS = 1800L;
    private static final int MAX_BACKDROP_DIM_PX = 320;
    private static final float BLUR_PASS_SCALE = 0.25f;

    private static volatile Bitmap cachedBlurredWallpaper;
    private static volatile long lastCaptureElapsedMs = 0L;
    private static volatile int lastOrientation = Configuration.ORIENTATION_UNDEFINED;
    private static volatile boolean receiverRegistered = false;

    private CcBackdropProvider() {}

    /** Registra una sola vez la limpieza del caché al apagar pantalla o rotar. */
    public static void ensureLifecycleReceiver(Context ctx) {
        if (ctx == null || receiverRegistered) return;
        synchronized (CcBackdropProvider.class) {
            if (receiverRegistered) return;
            try {
                Context appCtx = ctx.getApplicationContext();
                if (appCtx == null) appCtx = ctx;
                IntentFilter filter = new IntentFilter();
                filter.addAction(Intent.ACTION_SCREEN_OFF);
                filter.addAction(Intent.ACTION_CONFIGURATION_CHANGED);
                BroadcastReceiver r = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent) {
                        if (intent == null) return;
                        String act = intent.getAction();
                        if (Intent.ACTION_SCREEN_OFF.equals(act)) {
                            // Colapsa cualquier overlay expandido y libera bitmap temporal.
                            IosExpandedControlOverlay.dismissIfShowing();
                            lastCaptureElapsedMs = 0L;
                        } else if (Intent.ACTION_CONFIGURATION_CHANGED.equals(act)) {
                            int ori = context.getResources().getConfiguration().orientation;
                            if (ori != lastOrientation) {
                                lastOrientation = ori;
                                invalidateCache();
                            }
                        }
                    }
                };
                if (Build.VERSION.SDK_INT >= 33) {
                    appCtx.registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    appCtx.registerReceiver(r, filter);
                }
                lastOrientation = appCtx.getResources().getConfiguration().orientation;
                receiverRegistered = true;
            } catch (Throwable ignored) {}
        }
    }

    /** Indica si el dispositivo está en pantalla de bloqueo segura. */
    public static boolean isDeviceLocked(Context ctx) {
        if (ctx == null) return false;
        try {
            KeyguardManager km = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isKeyguardLocked();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Limpia el caché para forzar recaptura en la siguiente apertura. */
    public static void invalidateCache() {
        synchronized (CcBackdropProvider.class) {
            Bitmap old = cachedBlurredWallpaper;
            cachedBlurredWallpaper = null;
            lastCaptureElapsedMs = 0L;
            if (old != null && !old.isRecycled()) {
                old.recycle();
            }
        }
    }

    /**
     * Obtiene un bitmap suavizado en caché del wallpaper actual como respaldo óptico
     * cuando mBlurEnabled=false en la ROM (cero capturas por frame).
     */
    public static Bitmap getCachedBackdrop(Context ctx) {
        if (ctx == null) return null;
        ensureLifecycleReceiver(ctx);
        long now = SystemClock.elapsedRealtime();
        Bitmap cur = cachedBlurredWallpaper;
        if (cur != null && !cur.isRecycled() && (now - lastCaptureElapsedMs) < MIN_REFRESH_INTERVAL_MS) {
            return cur;
        }
        synchronized (CcBackdropProvider.class) {
            cur = cachedBlurredWallpaper;
            if (cur != null && !cur.isRecycled() && (now - lastCaptureElapsedMs) < MIN_REFRESH_INTERVAL_MS) {
                return cur;
            }
            // Si ya existe uno válido y solo pasó poco tiempo, mantenerlo durante el gesto.
            if (cur != null && !cur.isRecycled() && lastCaptureElapsedMs > 0L
                    && (now - lastCaptureElapsedMs) < 12000L) {
                return cur;
            }
            Bitmap fresh = captureScaledWallpaper(ctx);
            if (fresh != null) {
                Bitmap old = cachedBlurredWallpaper;
                cachedBlurredWallpaper = fresh;
                lastCaptureElapsedMs = now;
                if (old != null && !old.isRecycled() && old != fresh) {
                    old.recycle();
                }
                return fresh;
            }
            return cur;
        }
    }

    private static Bitmap captureScaledWallpaper(Context ctx) {
        try {
            WallpaperManager wm = WallpaperManager.getInstance(ctx);
            if (wm == null) return null;
            Drawable d = wm.getDrawable();
            if (d == null) return null;

            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            int screenW = Math.max(1, dm.widthPixels);
            int screenH = Math.max(1, dm.heightPixels);
            float scale = Math.min(BLUR_PASS_SCALE, MAX_BACKDROP_DIM_PX / (float) Math.max(screenW, screenH));
            int w = Math.max(32, Math.round(screenW * scale));
            int h = Math.max(32, Math.round(screenH * scale));

            Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(small);
            if (d instanceof BitmapDrawable) {
                Bitmap src = ((BitmapDrawable) d).getBitmap();
                if (src != null && !src.isRecycled()) {
                    RectF dst = new RectF(0f, 0f, w, h);
                    c.drawBitmap(src, null, dst, new Paint(Paint.FILTER_BITMAP_FLAG));
                } else {
                    d.setBounds(0, 0, w, h);
                    d.draw(c);
                }
            } else {
                d.setBounds(0, 0, w, h);
                d.draw(c);
            }

            // Suavizado rápido en dos pasadas (cero dependencias nativas ni Risk SkSL API 33-35).
            Bitmap pass = Bitmap.createScaledBitmap(small, Math.max(16, w / 3), Math.max(16, h / 3), true);
            Bitmap smooth = Bitmap.createScaledBitmap(pass, w, h, true);
            if (pass != smooth && !pass.isRecycled()) pass.recycle();
            if (small != smooth && !small.isRecycled()) small.recycle();
            return smooth;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Crea un fondo translúcido Liquid Glass v3.3.0 respaldado por el wallpaper en caché
     * (solo para contenedores del Centro de Control). Mantiene borde especular 30°/210°.
     */
    public static Drawable buildGlassSurfaceDrawable(
            Context ctx, LiquidGlassRenderer.Config cfg, float cornerPx) {
        final Bitmap bg = getCachedBackdrop(ctx);
        final float rim = (cfg != null) ? Math.max(0.25f, Math.min(1.5f, cfg.rimPct / 100f)) : 1.0f;
        final float density = Math.max(2f, ctx.getResources().getDisplayMetrics().density);
        final int tintAlpha = (cfg != null && cfg.style == 4) ? 110 : 158;
        final int baseColor = Color.argb(tintAlpha, 10, 17, 30);

        return new Drawable() {
            private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            private final Paint tintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rect = new RectF();
            private final android.graphics.Path clipPath = new android.graphics.Path();
            private float lastW = -1f;
            private float lastH = -1f;

            @Override
            public void draw(Canvas canvas) {
                android.graphics.Rect b = getBounds();
                if (b.isEmpty()) return;
                rect.set(b);
                clipPath.reset();
                clipPath.addRoundRect(rect, cornerPx, cornerPx, android.graphics.Path.Direction.CW);

                int save = canvas.save();
                canvas.clipPath(clipPath);
                if (bg != null && !bg.isRecycled()) {
                    bmpPaint.setAlpha(155);
                    canvas.drawBitmap(bg, null, rect, bmpPaint);
                }
                tintPaint.setColor(baseColor);
                canvas.drawRect(rect, tintPaint);
                canvas.restoreToCount(save);
                // El bisel especular único lo dibuja LiquidGlassOverlayDrawable (sin doble borde).
            }

            @Override public void setAlpha(int alpha) { bmpPaint.setAlpha(alpha); }
            @Override public void setColorFilter(android.graphics.ColorFilter cf) { bmpPaint.setColorFilter(cf); }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }
}

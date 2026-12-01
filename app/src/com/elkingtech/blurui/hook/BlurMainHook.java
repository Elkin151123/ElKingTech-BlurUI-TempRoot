package com.elkingtech.blurui.hook;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import com.elkingtech.blurui.BlurPrefs;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;

public class BlurMainHook implements IXposedHookLoadPackage {
    private static final String TAG = "ElKingBlurUI";
    private static final long RELOAD_INTERVAL_MS = 2000L;
    private static final int TAG_GLASS_SIZE = 0x7E10B100;

    private XSharedPreferences prefs;
    private long lastReloadAt = 0L;

    private boolean enabled = true;
    private boolean unlockApi = true;
    private boolean dialogBlur = true;
    private boolean windowBgBlur = false;
    private boolean glassTint = true;
    private boolean renderEffectBlur = true;
    private boolean systemUiGlass = true;
    private int blurRadius = 32;
    private float dimAmount = 0.32f;

    private final Object blurLock = new Object();
    private WeakReference<Activity> topActivityRef = new WeakReference<>(null);
    private final WeakHashMap<Dialog, View> dialogDecorMap = new WeakHashMap<>();
    private final WeakHashMap<View, Integer> decorRefCount = new WeakHashMap<>();
    private final Set<String> hookedPackages = new HashSet<>();

    private static final class LiquidGlassDrawable extends GradientDrawable {
        LiquidGlassDrawable(Orientation orientation, int[] colors) {
            super(orientation, colors);
        }
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (lpparam == null || lpparam.packageName == null) return;
        final String pkg = lpparam.packageName;
        if (BlurPrefs.PKG.equals(pkg) || "android".equals(pkg)) {
            return;
        }
        synchronized (hookedPackages) {
            if (!hookedPackages.add(pkg)) {
                return;
            }
        }

        try {
            if (prefs == null) {
                prefs = new XSharedPreferences(BlurPrefs.PKG, BlurPrefs.PREFS_NAME);
            }
        } catch (Throwable ignored) {
            prefs = null;
        }
        reloadPrefs(true);
        String loadMsg = "Loaded v1.0.4 in " + pkg + " (prefsReady=" + (prefs != null) + ")";
        Log.i(TAG, loadMsg);
        XposedBridge.log("[" + TAG + "] " + loadMsg);

        ClassLoader cl = lpparam.classLoader;
        boolean isSystemUi = "com.android.systemui".equals(pkg);
        boolean isTranssionUi = isSystemUi && (XposedHelpers.findClassIfExists(
                "com.transsion.systemui.blur.TranDepthController", cl) != null);

        if (!isTranssionUi) {
            hookWindowManagerBlur(cl);
            hookCrossWindowListeners(cl);
        }

        if (isSystemUi) {
            hookSystemUiBlur(cl, isTranssionUi);
            hookSystemUiVolumeAndQsGlass(cl);
        }

        hookActivityLifecycle();
        hookDialogLifecycle();
    }

    private void reloadPrefs(boolean force) {
        long now = SystemClock.uptimeMillis();
        if (!force && (now - lastReloadAt) < RELOAD_INTERVAL_MS) {
            return;
        }
        lastReloadAt = now;
        if (prefs == null) return;
        try {
            prefs.reload();
            enabled = prefs.getBoolean(BlurPrefs.KEY_ENABLED, true);
            unlockApi = prefs.getBoolean(BlurPrefs.KEY_UNLOCK_API, true);
            dialogBlur = prefs.getBoolean(BlurPrefs.KEY_DIALOG_BLUR, true);
            windowBgBlur = prefs.getBoolean(BlurPrefs.KEY_WINDOW_BG_BLUR, false);
            glassTint = prefs.getBoolean(BlurPrefs.KEY_GLASS_TINT, true);
            renderEffectBlur = prefs.getBoolean(BlurPrefs.KEY_RENDER_EFFECT_BLUR, true);
            systemUiGlass = prefs.getBoolean(BlurPrefs.KEY_SYSTEMUI_GLASS, true);
            blurRadius = Math.max(4, Math.min(80, prefs.getInt(BlurPrefs.KEY_BLUR_RADIUS, 32)));
            dimAmount = Math.max(0.05f, Math.min(0.80f, prefs.getFloat(BlurPrefs.KEY_DIM_AMOUNT, 0.32f)));
        } catch (Throwable ignored) {}
    }

    private void hookWindowManagerBlur(ClassLoader cl) {
        try {
            Class<?> wmImpl = XposedHelpers.findClassIfExists("android.view.WindowManagerImpl", cl);
            if (wmImpl == null) return;
            XposedBridge.hookAllMethods(wmImpl, "isCrossWindowBlurEnabled", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        reloadPrefs(false);
                        if (enabled && unlockApi) {
                            param.setResult(Boolean.TRUE);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    private void hookCrossWindowListeners(ClassLoader cl) {
        try {
            Class<?> listeners = XposedHelpers.findClassIfExists("android.view.CrossWindowBlurListeners", cl);
            if (listeners == null) return;
            XposedBridge.hookAllMethods(listeners, "isCrossWindowBlurEnabled", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        reloadPrefs(false);
                        if (enabled && unlockApi) {
                            param.setResult(Boolean.TRUE);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    private void hookSystemUiBlur(ClassLoader cl, boolean isTranssionUi) {
        if (!isTranssionUi) {
            try {
                Class<?> blurUtils = XposedHelpers.findClassIfExists("com.android.systemui.statusbar.BlurUtils", cl);
                if (blurUtils != null) {
                    try {
                        XposedBridge.hookAllMethods(blurUtils, "supportsBlursOnWindows", new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try {
                                    reloadPrefs(false);
                                    if (enabled && unlockApi) {
                                        param.setResult(Boolean.TRUE);
                                    }
                                } catch (Throwable ignored) {}
                            }
                        });
                    } catch (Throwable ignored) {}

                    try {
                        XposedBridge.hookAllMethods(blurUtils, "blurRadiusOfRatio", new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try {
                                    reloadPrefs(false);
                                    if (!enabled || !unlockApi) return;
                                    if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof Number)) {
                                        return;
                                    }
                                    float ratio = ((Number) param.args[0]).floatValue();
                                    Object res = param.getResult();
                                    float cur = (res instanceof Number) ? ((Number) res).floatValue() : 0f;
                                    if (ratio > 0.01f && cur <= 1.0f) {
                                        param.setResult(Math.min(120f, ratio * blurRadius * 2.0f));
                                    }
                                } catch (Throwable ignored) {}
                            }
                        });
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable ignored) {}

            // Only unlock ActivityManager.isHighEndGfx on non-Transsion SystemUI
            try {
                XposedBridge.hookAllMethods(ActivityManager.class, "isHighEndGfx", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (enabled && unlockApi) {
                                param.setResult(Boolean.TRUE);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            } catch (Throwable ignored) {}
            return;
        }

        // Transsion Android 16 SystemUI depth controller (keep native Control Center blur intact,
        // enhance Volume blur & glass sheen)
        try {
            Class<?> depthCtrl = XposedHelpers.findClassIfExists("com.transsion.systemui.blur.TranDepthController", cl);
            if (depthCtrl != null) {
                try {
                    XposedBridge.hookAllMethods(depthCtrl, "enableVolumeBackgroundEffectBlur", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled || !systemUiGlass || param.args == null) return;
                                if (param.args.length >= 3 && param.args[2] instanceof Number) {
                                    float orig = ((Number) param.args[2]).floatValue();
                                    param.args[2] = Math.min(180f, Math.max(orig, blurRadius * 2.4f));
                                }
                                if (param.args.length >= 2 && param.args[1] instanceof View) {
                                    applyGlassOverlay((View) param.args[1], true, 28f);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    private void hookSystemUiVolumeAndQsGlass(ClassLoader cl) {
        // 1. Volume Dialog Liquid Glass (TrVolumeDialogImpl + fallback VolumeDialogImpl)
        for (String volClsName : new String[]{
                "com.android.systemui.volume.TrVolumeDialogImpl",
                "com.android.systemui.volume.VolumeDialogImpl"}) {
            try {
                Class<?> volCls = XposedHelpers.findClassIfExists(volClsName, cl);
                if (volCls == null) continue;
                XC_MethodHook volHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!enabled || !systemUiGlass || param.thisObject == null) return;
                            styleVolumeDialog(param.thisObject);
                        } catch (Throwable ignored) {}
                    }
                };
                for (String m : new String[]{"initDialog", "showH", "-$$Nest$mshowH"}) {
                    try {
                        XposedBridge.hookAllMethods(volCls, m, volHook);
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable ignored) {}
        }

        // 2. Control Center Brightness & Volume Slider Liquid Glass Sheen
        try {
            Class<?> seekCls = XposedHelpers.findClassIfExists(
                    "com.transsion.systemui.controlcenter.widget.SeekLayout", cl);
            if (seekCls != null) {
                XC_MethodHook qsHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!(param.thisObject instanceof View)) return;
                            View v = (View) param.thisObject;
                            if (!enabled || !systemUiGlass) {
                                clearGlassOverlay(v);
                                return;
                            }
                            if (v.getWidth() > 0 && v.getHeight() > 0) {
                                applyGlassOverlay(v, false, 36f);
                            }
                        } catch (Throwable ignored) {}
                    }
                };
                for (String m : new String[]{"onSizeChanged", "onAttachedToWindow"}) {
                    try {
                        XposedBridge.hookAllMethods(seekCls, m, qsHook);
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
    }

    private void styleVolumeDialog(Object volImpl) {
        try {
            setBooleanFieldIfExists(volImpl, "mUseBackgroundBlur", true);
        } catch (Throwable ignored) {}

        Window w = getFieldTyped(volImpl, "mWindow", Window.class);
        if (w != null && Build.VERSION.SDK_INT >= 31) {
            try {
                w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                WindowManager.LayoutParams lp = w.getAttributes();
                if (lp != null) {
                    lp.setBlurBehindRadius(blurRadius);
                    w.setAttributes(lp);
                }
                w.setBackgroundBlurRadius(blurRadius);
            } catch (Throwable ignored) {}
        }

        View rowsContainer = getFieldTyped(volImpl, "mDialogRowsViewContainer", View.class);
        View rowsView = getFieldTyped(volImpl, "mDialogRowsView", View.class);
        View target = (rowsContainer != null) ? rowsContainer : rowsView;
        if (target != null) {
            float density = target.getResources().getDisplayMetrics().density;
            target.setBackground(buildVolumeGlassBg(density, dimAmount));
            target.setClipToOutline(true);
            applyGlassOverlay(target, true, 28f);
        }
        View ringerBox = getFieldTyped(volImpl, "mRingerAndDrawerContainer", View.class);
        if (ringerBox != null) {
            float density = ringerBox.getResources().getDisplayMetrics().density;
            ringerBox.setBackground(buildVolumeGlassBg(density, dimAmount));
            ringerBox.setClipToOutline(true);
            applyGlassOverlay(ringerBox, true, 24f);
        }
    }

    private static void applyGlassOverlay(View v, boolean strongBorder, float cornerOverrideDp) {
        if (v == null || Build.VERSION.SDK_INT < 23) return;
        int w = v.getWidth();
        int h = v.getHeight();
        float density = v.getResources().getDisplayMetrics().density;
        float cornerPx = (cornerOverrideDp > 0f) ? (cornerOverrideDp * density) : 0f;
        int key = (w * 10007) ^ (h * 31) ^ (strongBorder ? 1 : 0);
        Object oldTag = v.getTag(TAG_GLASS_SIZE);
        if (v.getForeground() instanceof LiquidGlassDrawable && oldTag instanceof Integer && ((Integer) oldTag) == key) {
            return;
        }
        v.setForeground(buildGlassForeground(w, h, density, strongBorder, cornerPx));
        v.setTag(TAG_GLASS_SIZE, key);
    }

    private static void clearGlassOverlay(View v) {
        if (v == null || Build.VERSION.SDK_INT < 23) return;
        if (v.getForeground() instanceof LiquidGlassDrawable) {
            v.setForeground(null);
            v.setTag(TAG_GLASS_SIZE, null);
        }
    }

    private static LiquidGlassDrawable buildGlassForeground(
            int w, int h, float density, boolean strongBorder, float cornerOverridePx) {
        LiquidGlassDrawable gd = new LiquidGlassDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x38FFFFFF, 0x0AFFFFFF, 0x1600E5FF});
        gd.setShape(GradientDrawable.RECTANGLE);

        float corner;
        if (cornerOverridePx > 0f) {
            corner = cornerOverridePx;
        } else if (w > 0 && h > 0 && Math.abs(w - h) < Math.round(14f * density)) {
            corner = Math.min(w, h) * 0.5f;
        } else if (w > 0 && h > 0 && w > h * 1.45f) {
            corner = h * 0.5f;
        } else {
            corner = 24f * density;
        }
        gd.setCornerRadius(corner);

        int strokePx = Math.max(2, Math.round((strongBorder ? 1.4f : 1.0f) * density));
        gd.setStroke(strokePx, strongBorder ? 0x96FFFFFF : 0x6EFFFFFF);
        return gd;
    }

    private static GradientDrawable buildVolumeGlassBg(float density, float dimAmt) {
        int topAlpha = Math.max(95, Math.min(195, Math.round(dimAmt * 220f + 60f)));
        int botAlpha = Math.max(120, Math.min(220, topAlpha + 28));
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(topAlpha, 22, 34, 52), Color.argb(botAlpha, 10, 16, 28)});
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(28f * density);
        gd.setStroke(Math.max(2, Math.round(1.4f * density)), 0x99FFFFFF);
        return gd;
    }

    private static <T> T getFieldTyped(Object host, String name, Class<T> type) {
        Class<?> c = host.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                Object v = f.get(host);
                if (type.isInstance(v)) {
                    return type.cast(v);
                }
                return null;
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    private static void setBooleanFieldIfExists(Object host, String name, boolean val) {
        Class<?> c = host.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.setBoolean(host, val);
                return;
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            } catch (Throwable ignored) {
                return;
            }
        }
    }

    private void hookActivityLifecycle() {
        try {
            XposedBridge.hookAllMethods(Activity.class, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param.thisObject instanceof Activity) {
                            topActivityRef = new WeakReference<>((Activity) param.thisObject);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}

        try {
            XposedBridge.hookAllMethods(Activity.class, "onPause", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (param.thisObject instanceof Activity && topActivityRef.get() == param.thisObject) {
                            topActivityRef = new WeakReference<>(null);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}

        try {
            XposedBridge.hookAllMethods(Activity.class, "onDestroy", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (!(param.thisObject instanceof Activity)) return;
                        Activity act = (Activity) param.thisObject;
                        if (topActivityRef.get() == act) {
                            topActivityRef = new WeakReference<>(null);
                        }
                        Window w = act.getWindow();
                        View decor = (w != null) ? w.getDecorView() : null;
                        if (decor != null) {
                            synchronized (blurLock) {
                                decorRefCount.remove(decor);
                            }
                            clearDecorRenderEffect(decor);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    private void hookDialogLifecycle() {
        if (Build.VERSION.SDK_INT < 31) return;

        try {
            XposedBridge.hookAllMethods(Dialog.class, "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        reloadPrefs(false);
                        if (!enabled || !dialogBlur) return;
                        if (!(param.thisObject instanceof Dialog)) return;
                        Dialog dialog = (Dialog) param.thisObject;
                        Window window = dialog.getWindow();
                        if (window != null) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                            WindowManager.LayoutParams lp = window.getAttributes();
                            if (lp != null) {
                                lp.setBlurBehindRadius(blurRadius);
                                if (glassTint) {
                                    lp.dimAmount = dimAmount;
                                    window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                                }
                                window.setAttributes(lp);
                            }
                            if (windowBgBlur) {
                                window.setBackgroundBlurRadius(blurRadius);
                            }
                        }

                        if (renderEffectBlur) {
                            Activity owner = resolveOwnerActivity(dialog);
                            if (owner != null && owner.getWindow() != null) {
                                View decor = owner.getWindow().getDecorView();
                                if (decor != null) {
                                    applyDecorBlurForDialog(dialog, decor);
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}

        XC_MethodHook releaseHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param.thisObject instanceof Dialog) {
                        releaseDecorBlurForDialog((Dialog) param.thisObject);
                    }
                } catch (Throwable ignored) {}
            }
        };

        for (String m : new String[]{"dismiss", "hide"}) {
            try {
                XposedBridge.hookAllMethods(Dialog.class, m, releaseHook);
            } catch (Throwable ignored) {}
        }
    }

    private Activity resolveOwnerActivity(Dialog d) {
        try {
            Activity owner = d.getOwnerActivity();
            if (isUsableActivity(owner)) return owner;

            Context ctx = d.getContext();
            int depth = 0;
            while (ctx instanceof ContextWrapper && depth < 10) {
                if (ctx instanceof Activity && isUsableActivity((Activity) ctx)) {
                    return (Activity) ctx;
                }
                ctx = ((ContextWrapper) ctx).getBaseContext();
                depth++;
            }

            Activity top = topActivityRef.get();
            if (isUsableActivity(top)) return top;
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean isUsableActivity(Activity a) {
        return a != null && !a.isFinishing() && !a.isDestroyed();
    }

    private void applyDecorBlurForDialog(Dialog dialog, final View decor) {
        synchronized (blurLock) {
            if (!dialogDecorMap.containsKey(dialog)) {
                dialogDecorMap.put(dialog, decor);
                Integer prev = decorRefCount.get(decor);
                decorRefCount.put(decor, prev == null ? 1 : prev + 1);
            }
        }
        final float gpuR = Math.max(4f, blurRadius * 0.55f);
        runOnUiOrView(decor, new Runnable() {
            @Override
            public void run() {
                try {
                    if (Build.VERSION.SDK_INT >= 31) {
                        decor.setRenderEffect(RenderEffect.createBlurEffect(gpuR, gpuR, Shader.TileMode.CLAMP));
                    }
                } catch (Throwable ignored) {}
            }
        });
    }

    private void releaseDecorBlurForDialog(Dialog dialog) {
        View decor;
        boolean shouldClear = false;
        synchronized (blurLock) {
            decor = dialogDecorMap.remove(dialog);
            if (decor != null) {
                Integer prev = decorRefCount.get(decor);
                int next = (prev == null) ? 0 : (prev - 1);
                if (next <= 0) {
                    decorRefCount.remove(decor);
                    shouldClear = true;
                } else {
                    decorRefCount.put(decor, next);
                }
            }
        }
        if (shouldClear && decor != null) {
            clearDecorRenderEffect(decor);
        }
    }

    private static void clearDecorRenderEffect(final View decor) {
        if (decor == null || Build.VERSION.SDK_INT < 31) return;
        runOnUiOrView(decor, new Runnable() {
            @Override
            public void run() {
                try {
                    decor.setRenderEffect(null);
                } catch (Throwable ignored) {}
            }
        });
    }

    private static void runOnUiOrView(View v, Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
        } else {
            v.post(r);
        }
    }
}

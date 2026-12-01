package com.elkingtech.blurui.hook;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.RenderEffect;
import android.graphics.Shader;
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
import java.util.WeakHashMap;

public class BlurMainHook implements IXposedHookLoadPackage {
    private static final String TAG = "ElKingBlurUI";
    private static final long RELOAD_INTERVAL_MS = 2000L;

    private XSharedPreferences prefs;
    private long lastReloadAt = 0L;

    private boolean enabled = true;
    private boolean unlockApi = true;
    private boolean dialogBlur = true;
    private boolean windowBgBlur = false;
    private boolean glassTint = true;
    private boolean renderEffectBlur = true;
    private int blurRadius = 32;
    private float dimAmount = 0.32f;

    private final Object blurLock = new Object();
    private WeakReference<Activity> topActivityRef = new WeakReference<>(null);
    private final WeakHashMap<Dialog, View> dialogDecorMap = new WeakHashMap<>();
    private final WeakHashMap<View, Integer> decorRefCount = new WeakHashMap<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (lpparam == null || lpparam.packageName == null) return;
        String pkg = lpparam.packageName;
        if (BlurPrefs.PKG.equals(pkg) || "android".equals(pkg)) {
            return;
        }

        try {
            prefs = new XSharedPreferences(BlurPrefs.PKG, BlurPrefs.PREFS_NAME);
        } catch (Throwable ignored) {
            prefs = null;
        }
        reloadPrefs(true);
        String loadMsg = "Loaded v1.0.3 in " + pkg;
        Log.i(TAG, loadMsg);
        XposedBridge.log("[" + TAG + "] " + loadMsg);

        ClassLoader cl = lpparam.classLoader;
        hookWindowManagerBlur(cl);
        hookCrossWindowListeners(cl);

        if ("com.android.systemui".equals(pkg)) {
            hookSystemUiBlur(cl);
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

    private void hookSystemUiBlur(ClassLoader cl) {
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

        // Transsion Android 16 SystemUI depth controller
        try {
            Class<?> depthCtrl = XposedHelpers.findClassIfExists("com.transsion.systemui.blur.TranDepthController", cl);
            if (depthCtrl != null) {
                XC_MethodHook trueHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (enabled && unlockApi) {
                                param.setResult(Boolean.TRUE);
                            }
                        } catch (Throwable ignored) {}
                    }
                };
                for (String m : new String[]{"canPanelDepth", "canUnionRenderEffect"}) {
                    try {
                        XposedBridge.hookAllMethods(depthCtrl, m, trueHook);
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}

        // Only unlock ActivityManager.isHighEndGfx inside com.android.systemui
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

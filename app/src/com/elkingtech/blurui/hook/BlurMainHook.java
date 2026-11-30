package com.elkingtech.blurui.hook;

import android.app.Dialog;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.view.Window;
import android.view.WindowManager;
import com.elkingtech.blurui.BlurPrefs;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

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
    private int blurRadius = 32;
    private float dimAmount = 0.32f;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (lpparam == null || lpparam.packageName == null) return;
        if (BlurPrefs.PKG.equals(lpparam.packageName) || "android".equals(lpparam.packageName)) {
            return;
        }

        try {
            prefs = new XSharedPreferences(BlurPrefs.PKG, BlurPrefs.PREFS_NAME);
        } catch (Throwable ignored) {
            prefs = null;
        }
        reloadPrefs(true);
        Log.i(TAG, "Loaded in " + lpparam.packageName);

        ClassLoader cl = lpparam.classLoader;
        hookWindowManagerBlur(cl);
        hookCrossWindowListeners(cl);
        hookDialogShow();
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

    private void hookDialogShow() {
        if (Build.VERSION.SDK_INT < 31) return;
        try {
            XposedBridge.hookAllMethods(Dialog.class, "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        reloadPrefs(false);
                        if (!enabled || !dialogBlur) return;
                        if (!(param.thisObject instanceof Dialog)) return;
                        Window window = ((Dialog) param.thisObject).getWindow();
                        if (window == null) return;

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
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }
}

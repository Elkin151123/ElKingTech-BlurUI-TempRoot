package com.elkingtech.blurui.hook;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;
import com.elkingtech.blurui.BlurPrefs;
import com.elkingtech.blurui.RomDetector;
import com.elkingtech.blurui.compat.ApiCompat;
import com.elkingtech.blurui.diag.ElKingDiagLogger;
import com.elkingtech.blurui.glass.LiquidGlassMasterShader;
import com.elkingtech.blurui.glass.LiquidGlassRenderer;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

public class BlurMainHook implements IXposedHookLoadPackage {
    private static final String TAG = "ElKingBlurUI";
    private static final long RELOAD_INTERVAL_MS = 1500L;
    private static final int TAG_GLASS_KEY = 0x7E10B200;
    private static final int TAG_SEEK_LAYOUT_LISTENER = 0x7E10B201;
    private static final int TAG_EXT_VOL_SIG = 0x7E10B202;
    private static final int TAG_VOL_BG_FADED = 0x7E10B203;
    private static final int TAG_QS_LAYOUT_LISTENER = 0x7E10B204;
    private static final int TAG_QS_BG_FADED = 0x7E10B205;
    private static final String MODULE_VERSION = "2.2.0-beta.24";

    private XSharedPreferences prefs;
    private long lastReloadAt = 0L;

    private volatile boolean enabled = true;
    private volatile boolean unlockApi = true;
    private volatile boolean dialogBlur = true;
    private volatile boolean windowBgBlur = false;
    private volatile boolean glassTint = true;
    private volatile boolean renderEffectBlur = true;

    private volatile boolean qsTilesGlass = true;
    private volatile boolean qsSlidersGlass = true;
    private volatile boolean qsMediaGlass = true;
    private volatile boolean volumeGlass = true;
    private volatile boolean notifGlass = true;
    private volatile int notifOpacityPct = BlurPrefs.DEF_NOTIF_OPACITY_PCT;
    private volatile boolean clearPanelBg = false;
    private volatile int clearPanelBlurPct = BlurPrefs.DEF_CLEAR_PANEL_BLUR_PCT;
    private volatile int clearPanelDimPct = BlurPrefs.DEF_CLEAR_PANEL_DIM_PCT;
    private volatile boolean liveShadeBlurActive = false;
    private volatile int lastShadeLiveBlurPx = -1;
    private static final ThreadLocal<Paint> clearNotifPlatePaint = new ThreadLocal<Paint>() {
        @Override
        protected Paint initialValue() {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.FILL);
            return p;
        }
    };
    private volatile boolean iosMultiPageCc = true;
    private volatile boolean iosExpandedMenus = true;
    private volatile boolean sbEnabled = BlurPrefs.DEF_SB_ENABLED;
    private volatile boolean langEs = true;

    private volatile int glassStyle = BlurPrefs.DEF_GLASS_STYLE;
    private volatile int blurRadius = BlurPrefs.DEF_BLUR_RADIUS;
    private volatile int refractionPct = BlurPrefs.DEF_REFRACTION;
    private volatile int reflectionPct = BlurPrefs.DEF_REFLECTION;
    private volatile int rimPct = BlurPrefs.DEF_RIM;
    private volatile int shadowPct = BlurPrefs.DEF_SHADOW;
    private volatile int renderRoutePref = BlurPrefs.ROUTE_AUTO;

    private final Object blurLock = new Object();
    private WeakReference<Activity> topActivityRef = new WeakReference<>(null);
    private final WeakHashMap<Dialog, View> dialogDecorMap = new WeakHashMap<>();
    private final WeakHashMap<View, Integer> decorRefCount = new WeakHashMap<>();
    private final WeakHashMap<Object, Integer> styledVolumeSig = new WeakHashMap<>();
    private final Set<String> hookedPackages = new HashSet<>();
    private final ConcurrentHashMap<String, Field> fieldCache = new ConcurrentHashMap<>();

    private volatile LiquidGlassRenderer.Config cachedCfg;
    private volatile int cachedCfgSig = Integer.MIN_VALUE;
    private volatile float cachedCfgDensity = -1f;
    private final ThreadLocal<RectF> scratchRect = new ThreadLocal<RectF>() {
        @Override
        protected RectF initialValue() {
            return new RectF();
        }
    };
    private final ThreadLocal<Outline> scratchOutline = new ThreadLocal<Outline>() {
        @Override
        protected Outline initialValue() {
            return (Build.VERSION.SDK_INT >= 21) ? new Outline() : null;
        }
    };

    private final ThreadLocal<Boolean> inNotifDraw = new ThreadLocal<>();
    private final ThreadLocal<int[]> notifDrawState = new ThreadLocal<int[]>() {
        @Override
        protected int[] initialValue() {
            return new int[2]; // [0]=profundidad draw/onDraw, [1]=ya dibujado en este frame (0/1)
        }
    };
    private final ThreadLocal<Boolean> inMediaDraw = new ThreadLocal<>();
    private final ThreadLocal<Boolean> inVolumeSeekbarDraw = new ThreadLocal<>();
    private final IosExpandedControlOverlay.ConfigSupplier expandedConfigSupplier =
            new IosExpandedControlOverlay.ConfigSupplier() {
        @Override public boolean isEnabled() { return enabled && iosExpandedMenus; }
        @Override public boolean isSpanish() { return langEs; }
        @Override public LiquidGlassRenderer.Config getConfig(float density) { return currentConfig(density); }
    };
    private volatile VersionedSignatureCache sigCache;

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
        } catch (Throwable t) {
            prefs = null;
            ElKingDiagLogger.logFailureOnce("xsharedprefs_init", "pkg=" + pkg, t);
        }
        reloadPrefs(true);

        final ClassLoader cl = lpparam.classLoader;
        final long targetVerCode = VersionedSignatureCache.resolveTargetVersionCode(cl, pkg);
        sigCache = new VersionedSignatureCache(pkg, targetVerCode);
        ElKingDiagLogger.logSessionStart(pkg, String.valueOf(targetVerCode), MODULE_VERSION);

        final boolean isSystemUi = "com.android.systemui".equals(pkg);
        final boolean hasTranDepthController = isSystemUi && (XposedHelpers.findClassIfExists(
                "com.transsion.systemui.blur.TranDepthController", cl) != null);
        final boolean hasTranGlassShadow = isSystemUi && (XposedHelpers.findClassIfExists(
                "com.transsion.utils.LiquidGlassShadow", cl) != null);
        final boolean hasTranQcPanel = isSystemUi && (XposedHelpers.findClassIfExists(
                "com.transsion.systemui.controlcenter.QCPanelView", cl) != null);
        final boolean hasTranSeekbar = isSystemUi && (XposedHelpers.findClassIfExists(
                "com.transsion.systemui.widget.TrSeekbar", cl) != null);
        // Solo XOS 15/16 modernos poseen motor nativo TranDepthController/LiquidGlassShadow;
        // en XOS 13-14 / HiOS 13-14 con QCPanelView sin TranDepthController debemos mantener el desbloqueo AOSP.
        final boolean hasTranModernUi = isSystemUi && (hasTranDepthController || hasTranGlassShadow
                || hasTranQcPanel || hasTranSeekbar);
        final boolean hasTranModernBlur = isSystemUi && (hasTranDepthController || hasTranGlassShadow);

        String loadMsg = "Loaded v" + MODULE_VERSION + " (Master Key v3.2.1 AGSL) in " + pkg + " [" + RomDetector.getSummary()
                + ", api=" + Build.VERSION.SDK_INT
                + ", prefsReady=" + (prefs != null)
                + ", tranUi=" + hasTranModernUi
                + ", tranBlur=" + hasTranModernBlur
                + ", depthCtrl=" + hasTranDepthController
                + ", shadow=" + hasTranGlassShadow + "]";
        Log.i(TAG, loadMsg);
        XposedBridge.log("[" + TAG + "] " + loadMsg);
        ElKingDiagLogger.logHookResult("Init_" + pkg, true, loadMsg);
        int startupRoute = BlurPrefs.resolveEffectiveRenderRoute(renderRoutePref);
        ElKingDiagLogger.logRenderRoute(
                "SystemUI_Startup",
                (startupRoute == BlurPrefs.ROUTE_DIRECT_SHADER)
                        ? "RUTA_A_DIRECT_SET_INPUT_SHADER"
                        : "RUTA_B_RENDERNODE_EFFECT",
                true,
                (prefs != null) ? "prefs_loaded" : "prefs_fallback_default");

        if (!hasTranModernBlur) {
            hookWindowManagerBlur(cl);
            hookCrossWindowListeners(cl);
        }

        if (isSystemUi) {
            hookSystemUiBlur(cl, hasTranModernUi, hasTranModernBlur);
            hookSystemUiLiquidGlass(cl, hasTranModernUi, hasTranDepthController, hasTranGlassShadow);
            if (sbEnabled) {
                StatusBarHook.install(cl, prefs, sigCache);
            }
        } else {
            // Nunca enganchar Dialog/Activity dentro de SystemUI para evitar congelamientos
            // o cierres de SystemUI en PiP/Volumen sobre XOS 13-16 y HiOS.
            hookActivityLifecycle();
            hookDialogLifecycle();
        }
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

            boolean legacySysUi = prefs.getBoolean(BlurPrefs.KEY_SYSTEMUI_GLASS, true);
            qsTilesGlass = prefs.getBoolean(BlurPrefs.KEY_QS_TILES_GLASS, legacySysUi);
            qsSlidersGlass = prefs.getBoolean(BlurPrefs.KEY_QS_SLIDERS_GLASS, legacySysUi);
            qsMediaGlass = prefs.getBoolean(BlurPrefs.KEY_QS_MEDIA_GLASS, legacySysUi);
            volumeGlass = prefs.getBoolean(BlurPrefs.KEY_VOLUME_GLASS, legacySysUi);
            notifGlass = prefs.getBoolean(BlurPrefs.KEY_NOTIF_GLASS, legacySysUi);
            notifOpacityPct = clampInt(
                    prefs.getInt(BlurPrefs.KEY_NOTIF_OPACITY_PCT, BlurPrefs.DEF_NOTIF_OPACITY_PCT), 0, 100);
            clearPanelBg = prefs.getBoolean(BlurPrefs.KEY_CLEAR_PANEL_BG, false);
            clearPanelBlurPct = clampInt(
                    prefs.getInt(BlurPrefs.KEY_CLEAR_PANEL_BLUR_PCT, BlurPrefs.DEF_CLEAR_PANEL_BLUR_PCT), 0, 100);
            clearPanelDimPct = clampInt(
                    prefs.getInt(BlurPrefs.KEY_CLEAR_PANEL_DIM_PCT, BlurPrefs.DEF_CLEAR_PANEL_DIM_PCT), 0, 60);
            iosMultiPageCc = prefs.getBoolean(BlurPrefs.KEY_IOS_MULTIPAGE_CC, true);
            iosExpandedMenus = prefs.getBoolean(BlurPrefs.KEY_IOS_EXPANDED_MENUS, true);
            sbEnabled = prefs.getBoolean(BlurPrefs.KEY_SB_ENABLED, BlurPrefs.DEF_SB_ENABLED);
            langEs = prefs.getBoolean(BlurPrefs.KEY_LANG_ES,
                    "es".equalsIgnoreCase(Locale.getDefault().getLanguage()));

            glassStyle = clampInt(prefs.getInt(BlurPrefs.KEY_GLASS_STYLE, BlurPrefs.DEF_GLASS_STYLE), 0, 4);
            blurRadius = clampInt(prefs.getInt(BlurPrefs.KEY_BLUR_RADIUS, BlurPrefs.DEF_BLUR_RADIUS), 8, 64);
            refractionPct = clampInt(prefs.getInt(BlurPrefs.KEY_REFRACTION_PCT, BlurPrefs.DEF_REFRACTION), 0, 150);
            reflectionPct = clampInt(prefs.getInt(BlurPrefs.KEY_REFLECTION_PCT, BlurPrefs.DEF_REFLECTION), 0, 150);
            rimPct = clampInt(prefs.getInt(BlurPrefs.KEY_RIM_PCT, BlurPrefs.DEF_RIM), 0, 150);
            shadowPct = clampInt(prefs.getInt(BlurPrefs.KEY_SHADOW_PCT, BlurPrefs.DEF_SHADOW), 0, 150);
            renderRoutePref = clampInt(
                    prefs.getInt(BlurPrefs.KEY_RENDER_ROUTE, BlurPrefs.ROUTE_AUTO),
                    BlurPrefs.ROUTE_AUTO,
                    BlurPrefs.ROUTE_RENDERNODE_EFFECT);
        } catch (Throwable ignored) {}
    }

    private LiquidGlassRenderer.Config currentConfig(float density) {
        float d = (density > 0f) ? density : 3.0f;
        int rawSig = glassStyle;
        rawSig = rawSig * 31 + blurRadius;
        rawSig = rawSig * 31 + refractionPct;
        rawSig = rawSig * 31 + reflectionPct;
        rawSig = rawSig * 31 + rimPct;
        rawSig = rawSig * 31 + shadowPct;
        rawSig = rawSig * 31 + Math.round(d * 100f);
        rawSig = rawSig * 31 + renderRoutePref;

        LiquidGlassRenderer.Config c = cachedCfg;
        if (c != null && cachedCfgSig == rawSig && Math.abs(cachedCfgDensity - d) < 0.005f) {
            return c;
        }
        c = new LiquidGlassRenderer.Config(
                glassStyle, blurRadius, refractionPct, reflectionPct, rimPct, shadowPct, d, renderRoutePref);
        cachedCfg = c;
        cachedCfgSig = rawSig;
        cachedCfgDensity = d;
        return c;
    }

    private float effectiveDimAmount() {
        return Math.max(0.10f, Math.min(0.68f, 0.14f + (shadowPct / 150f) * 0.48f));
    }

    private void hookWindowManagerBlur(ClassLoader cl) {
        try {
            Class<?> wmImpl = XposedHelpers.findClassIfExists("android.view.WindowManagerImpl", cl);
            if (wmImpl == null) {
                ElKingDiagLogger.logHookResult("WindowManagerBlur", false, "WindowManagerImpl no encontrado");
                return;
            }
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
            ElKingDiagLogger.logHookResult("WindowManagerBlur", true, "isCrossWindowBlurEnabled hooked");
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_wm_blur", "WindowManagerImpl", t);
        }
    }

    private void hookCrossWindowListeners(ClassLoader cl) {
        try {
            Class<?> listeners = XposedHelpers.findClassIfExists("android.view.CrossWindowBlurListeners", cl);
            if (listeners == null) {
                ElKingDiagLogger.logHookResult("CrossWindowListeners", false, "CrossWindowBlurListeners no encontrado");
                return;
            }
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
            ElKingDiagLogger.logHookResult("CrossWindowListeners", true, "isCrossWindowBlurEnabled hooked");
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_cw_listeners", "CrossWindowBlurListeners", t);
        }
    }

    private void hookSystemUiBlur(ClassLoader cl, final boolean isTranssionUi, final boolean hasTranModernBlur) {
        hookClearScrimBackdrop(cl);
        try {
            Class<?> blurUtils = XposedHelpers.findClassIfExists("com.android.systemui.statusbar.BlurUtils", cl);
            if (blurUtils != null) {
                if (!hasTranModernBlur) {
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
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("hook_blurutils_supports", "BlurUtils.supportsBlursOnWindows", t);
                    }
                }

                try {
                    XposedBridge.hookAllMethods(blurUtils, "applyBlur", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled || param.args == null) return;
                                if (param.args.length >= 2 && param.args[1] instanceof Integer) {
                                    if (clearPanelBg) {
                                        if (clearPanelBlurPct == 0) {
                                            param.args[1] = 0;
                                            liveShadeBlurActive = false;
                                        } else {
                                            int orig = (Integer) param.args[1];
                                            int base = (orig > 0) ? Math.max(orig, Math.min(180, blurRadius * 2)) : 0;
                                            int scaled = (base > 0) ? Math.max(4, Math.round(base * (clearPanelBlurPct / 100f))) : 0;
                                            param.args[1] = scaled;
                                            liveShadeBlurActive = (scaled > 0);
                                        }
                                    } else {
                                        int orig = (Integer) param.args[1];
                                        if (orig > 0) {
                                            int target = Math.max(orig, Math.min(180, blurRadius * 2));
                                            param.args[1] = target;
                                            liveShadeBlurActive = true;
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable t) {
                    ElKingDiagLogger.logFailureOnce("hook_blurutils_apply", "BlurUtils.applyBlur", t);
                }

                try {
                    XposedBridge.hookAllMethods(blurUtils, "blurRadiusOfRatio", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled) return;
                                if (clearPanelBg && clearPanelBlurPct == 0) {
                                    param.setResult(0f);
                                    return;
                                }
                                if (!unlockApi) return;
                                if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof Number)) {
                                    return;
                                }
                                float ratio = ((Number) param.args[0]).floatValue();
                                Object res = param.getResult();
                                float cur = (res instanceof Number) ? ((Number) res).floatValue() : 0f;
                                if (ratio > 0.01f && cur <= 1.0f) {
                                    param.setResult(Math.min(140f, ratio * blurRadius * 2.2f));
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                    ElKingDiagLogger.logHookResult("BlurUtils", true, "supports/applyBlur/blurRadiusOfRatio hooked");
                } catch (Throwable t) {
                    ElKingDiagLogger.logFailureOnce("hook_blurutils_ratio", "BlurUtils.blurRadiusOfRatio", t);
                }
            } else {
                ElKingDiagLogger.logHookResult("BlurUtils", false, "Clase no encontrada en SystemUI");
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_blurutils", "BlurUtils", t);
        }

        try {
            Class<?> shadeDepthCls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.NotificationShadeDepthController", cl);
            if (shadeDepthCls != null) {
                XposedBridge.hookAllMethods(shadeDepthCls, "shouldApplyShadeBlur", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!enabled) return;
                            if (clearPanelBg) {
                                if (clearPanelBlurPct == 0) {
                                    param.setResult(Boolean.FALSE);
                                    liveShadeBlurActive = false;
                                } else if (unlockApi) {
                                    param.setResult(Boolean.TRUE);
                                }
                            } else if (unlockApi) {
                                param.setResult(Boolean.TRUE);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable ignored) {}

        try {
            Class<?> trDepthCls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.TrBaseNotificationShadeDepthController", cl);
            if (trDepthCls != null) {
                XposedBridge.hookAllMethods(trDepthCls, "updateBlurExpansion", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!enabled || param.args == null || param.args.length < 1
                                    || !(param.args[0] instanceof Number)) {
                                return;
                            }
                            if (clearPanelBg) {
                                float clearBlurScale = clearPanelBlurPct / 100f;
                                float ratio = Math.max(0f, Math.min(1f, ((Number) param.args[0]).floatValue()));
                                if (clearPanelBlurPct == 0) {
                                    param.args[0] = 0f;
                                    liveShadeBlurActive = false;
                                    applyLiveBlurToShadeRoot(param.thisObject, 0);
                                } else {
                                    // Mantener param.args[0] intacto para que XOS active su pipeline de blur
                                    int liveRadius = (ratio > 0.01f)
                                            ? Math.min(180, Math.round(ratio * clearBlurScale * blurRadius * 2.4f))
                                            : 0;
                                    applyLiveBlurToShadeRoot(param.thisObject, liveRadius);
                                }
                                return;
                            }
                            float ratio = Math.max(0f, Math.min(1f, ((Number) param.args[0]).floatValue()));
                            int liveRadius = (ratio > 0.01f)
                                    ? Math.min(180, Math.round(ratio * blurRadius * 2.4f))
                                    : 0;
                            applyLiveBlurToShadeRoot(param.thisObject, liveRadius);
                        } catch (Throwable ignored) {}
                    }
                });
                ElKingDiagLogger.logHookResult("TrShadeLiveBlur", true, "updateBlurExpansion hooked");
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_tr_shade_live", "TrBaseNotificationShadeDepthController", t);
        }

        if (!hasTranModernBlur) {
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
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("hook_highend_gfx", "ActivityManager.isHighEndGfx", t);
            }
        }
        if (!isTranssionUi) {
            return;
        }

        // En TranSystemUI potenciamos el volumen y permitimos fondo claro sin difuminar en panel/notificaciones
        try {
            Class<?> depthCtrl = XposedHelpers.findClassIfExists("com.transsion.systemui.blur.TranDepthController", cl);
            if (depthCtrl != null) {
                try {
                    XposedBridge.hookAllMethods(depthCtrl, "enableVolumeBackgroundEffectBlur", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled || !volumeGlass || param.args == null) return;
                                if (param.args.length >= 3 && param.args[2] instanceof Number) {
                                    float orig = ((Number) param.args[2]).floatValue();
                                    param.args[2] = Math.min(180f, Math.max(orig, blurRadius * 2.6f));
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}

                try {
                    XposedBridge.hookAllMethods(depthCtrl, "canPanelDepth", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (enabled && clearPanelBg && clearPanelBlurPct == 0) {
                                    param.setResult(Boolean.FALSE);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}

                XC_MethodHook clearPanelZeroOnlyHook = new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!enabled || !clearPanelBg || clearPanelBlurPct > 0 || param.args == null) return;
                            for (int i = 0; i < param.args.length; i++) {
                                if (param.args[i] instanceof Boolean) {
                                    param.args[i] = Boolean.FALSE;
                                } else if (param.args[i] instanceof Integer) {
                                    param.args[i] = 0;
                                } else if (param.args[i] instanceof Number) {
                                    param.args[i] = 0f;
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                };
                for (String m : new String[]{"enableEffectBlur", "updateBlurRadius"}) {
                    try {
                        XposedBridge.hookAllMethods(depthCtrl, m, clearPanelZeroOnlyHook);
                    } catch (Throwable ignored) {}
                }

                // Escalar el radio final UNA SOLA VEZ en updateEffectBlurRadius
                try {
                    XposedBridge.hookAllMethods(depthCtrl, "updateEffectBlurRadius", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled || !clearPanelBg || param.args == null) return;
                                float clearBlurScale = clearPanelBlurPct / 100f;
                                for (int i = 0; i < param.args.length; i++) {
                                    if (param.args[i] instanceof Boolean) {
                                        if (clearPanelBlurPct == 0) {
                                            param.args[i] = Boolean.FALSE;
                                        }
                                    } else if (param.args[i] instanceof Number) {
                                        float orig = ((Number) param.args[i]).floatValue();
                                        if (clearPanelBlurPct == 0) {
                                            param.args[i] = 0f;
                                        } else {
                                            float scaled = (orig > 0.5f) ? Math.max(4f, orig * clearBlurScale) : 0f;
                                            param.args[i] = scaled;
                                            if (orig > 0.5f) {
                                                ElKingDiagLogger.logHookResult("ClearPanelBlur_Path", true,
                                                        "TranDepthController.updateEffectBlurRadius pct=" + clearPanelBlurPct
                                                                + " orig=" + Math.round(orig) + " scaled=" + Math.round(scaled));
                                            }
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}

        hookTranssionStaticPanelBlur(cl);
    }

    private void hookTranssionStaticPanelBlur(ClassLoader cl) {
        try {
            Class<?> sbcCls = XposedHelpers.findClassIfExists("com.transsion.systemui.blur.StaticBlurController", cl);
            if (sbcCls != null) {
                try {
                    XposedBridge.hookAllMethods(sbcCls, "doStaticBlurAlpha", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled) return;
                                if (clearPanelBg) {
                                    float clearBlurScale = clearPanelBlurPct / 100f;
                                    float ratio = (param.args != null && param.args.length >= 1
                                            && param.args[0] instanceof Number)
                                            ? Math.max(0f, Math.min(1f, ((Number) param.args[0]).floatValue()))
                                            : 0f;
                                    if (clearPanelBlurPct == 0) {
                                        if (param.args != null && param.args.length >= 1 && param.args[0] instanceof Number) {
                                            param.args[0] = 0f;
                                        }
                                        liveShadeBlurActive = false;
                                        applyLiveBlurFromStaticCtrl(param.thisObject, 0);
                                        syncStaticBlurViewAlpha(param.thisObject, true);
                                    } else {
                                        // Dejar ratio 0..1 intacto: el radio EGL real ya se escala en EglTextureView.blurBitmapInner
                                        int liveRadius = (ratio > 0.01f)
                                                ? Math.min(180, Math.round(ratio * clearBlurScale * blurRadius * 2.4f))
                                                : 0;
                                        applyLiveBlurFromStaticCtrl(param.thisObject, liveRadius);
                                        syncStaticBlurViewAlpha(param.thisObject, false);
                                        if (ratio > 0.01f) {
                                            ElKingDiagLogger.logHookResult("ClearPanelBlur_StaticPath", true,
                                                    "doStaticBlurAlpha pct=" + clearPanelBlurPct);
                                        }
                                    }
                                } else {
                                    float ratio = (param.args != null && param.args.length >= 1
                                            && param.args[0] instanceof Number)
                                            ? Math.max(0f, Math.min(1f, ((Number) param.args[0]).floatValue()))
                                            : 0f;
                                    int liveRadius = (ratio > 0.01f)
                                            ? Math.min(180, Math.round(ratio * blurRadius * 2.4f))
                                            : 0;
                                    applyLiveBlurFromStaticCtrl(param.thisObject, liveRadius);
                                    syncStaticBlurViewAlpha(param.thisObject, false);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}

                try {
                    XposedBridge.hookAllMethods(sbcCls, "updateBlurBgView", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled) return;
                                if (clearPanelBg) {
                                    if (clearPanelBlurPct == 0) {
                                        if (param.args != null) {
                                            if (param.args.length >= 1 && param.args[0] instanceof Number) {
                                                param.args[0] = 0f;
                                            }
                                            if (param.args.length >= 2 && param.args[1] instanceof Boolean) {
                                                param.args[1] = Boolean.FALSE;
                                            }
                                        }
                                        syncStaticBlurViewAlpha(param.thisObject, true);
                                    } else {
                                        // Evitar doble escalado con doStaticBlurAlpha
                                        syncStaticBlurViewAlpha(param.thisObject, false);
                                    }
                                } else {
                                    syncStaticBlurViewAlpha(param.thisObject, false);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}

                try {
                    XposedBridge.hookAllMethods(sbcCls, "setPanelBlurBackground", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled) return;
                                if (clearPanelBg) {
                                    if (clearPanelBlurPct == 0) {
                                        if (param.args != null && param.args.length >= 1 && param.args[0] instanceof Boolean) {
                                            param.args[0] = Boolean.FALSE;
                                        }
                                        syncStaticBlurViewAlpha(param.thisObject, true);
                                    } else {
                                        syncStaticBlurViewAlpha(param.thisObject, false);
                                    }
                                } else {
                                    syncStaticBlurViewAlpha(param.thisObject, false);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}

                try {
                    XposedBridge.hookAllMethods(sbcCls, "checkBlurAlphaWhenPanelFullyExpanded", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled) return;
                                if (clearPanelBg) {
                                    if (clearPanelBlurPct == 0) {
                                        liveShadeBlurActive = false;
                                        applyLiveBlurFromStaticCtrl(param.thisObject, 0);
                                    } else {
                                        boolean expanded = (param.args != null && param.args.length >= 1
                                                && param.args[0] instanceof Number
                                                && ((Number) param.args[0]).floatValue() > 0.01f);
                                        if (!expanded) {
                                            View bv = getFieldTyped(param.thisObject, "mBlurView", View.class);
                                            expanded = (bv != null && bv.getAlpha() > 0.02f);
                                        }
                                        int liveRadius = expanded
                                                ? Math.min(180, Math.round(blurRadius * 2.4f * (clearPanelBlurPct / 100f)))
                                                : 0;
                                        applyLiveBlurFromStaticCtrl(param.thisObject, liveRadius);
                                    }
                                } else {
                                    boolean expanded = (param.args != null && param.args.length >= 1
                                            && param.args[0] instanceof Number
                                            && ((Number) param.args[0]).floatValue() > 0.01f);
                                    if (!expanded) {
                                        View bv = getFieldTyped(param.thisObject, "mBlurView", View.class);
                                        expanded = (bv != null && bv.getAlpha() > 0.02f);
                                    }
                                    int liveRadius = expanded
                                            ? Math.min(180, Math.round(blurRadius * 2.4f))
                                            : 0;
                                    applyLiveBlurFromStaticCtrl(param.thisObject, liveRadius);
                                }
                                syncStaticBlurViewAlpha(param.thisObject, clearPanelBg && clearPanelBlurPct == 0);
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}

        try {
            Class<?> sbhCls = XposedHelpers.findClassIfExists("com.transsion.systemui.blur.StaticBlurHelper", cl);
            if (sbhCls != null) {
                try {
                    XposedBridge.hookAllMethods(sbhCls, "canTranBlur", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (enabled && clearPanelBg && clearPanelBlurPct == 0) {
                                    param.setResult(Boolean.FALSE);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}

                try {
                    XposedBridge.hookAllMethods(sbhCls, "enableBlur", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (enabled && clearPanelBg && clearPanelBlurPct == 0) {
                                    param.setResult(null);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}

                try {
                    XposedBridge.hookAllMethods(sbhCls, "enableTranssionBlur", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled) return;
                                if (clearPanelBg && clearPanelBlurPct == 0) {
                                    param.setResult(null);
                                    return;
                                }
                                if (param.args != null && param.args.length >= 1 && param.args[0] instanceof View) {
                                    View pbv = (View) param.args[0];
                                    if (pbv.getVisibility() != View.VISIBLE) {
                                        pbv.setVisibility(View.VISIBLE);
                                    }
                                    View tv = getFieldTyped(pbv, "textureView", View.class);
                                    if (tv != null && tv.getVisibility() != View.VISIBLE) {
                                        tv.setVisibility(View.VISIBLE);
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}

        // Hook EGL real de XOS 16.3 (BlurTextureView / EglTextureView): escala el radio 200.0f y asegura visibilidad
        try {
            Class<?> eglTvCls = XposedHelpers.findClassIfExists(
                    "com.transsion.widgetsblur.staticblur.egl.base.EglTextureView", cl);
            if (eglTvCls != null) {
                XposedBridge.hookAllMethods(eglTvCls, "blurBitmapInner", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!enabled || !clearPanelBg || param.args == null) return;
                            if (clearPanelBlurPct == 0) {
                                param.setResult(null);
                                return;
                            }
                            if (param.thisObject instanceof View) {
                                View tv = (View) param.thisObject;
                                if (tv.getVisibility() != View.VISIBLE) {
                                    tv.setVisibility(View.VISIBLE);
                                }
                            }
                            for (int i = 0; i < param.args.length; i++) {
                                if (param.args[i] instanceof Number) {
                                    float orig = ((Number) param.args[i]).floatValue();
                                    float scaled = Math.max(8f, orig * (clearPanelBlurPct / 100f));
                                    param.args[i] = scaled;
                                    try {
                                        Class<?> c = param.thisObject.getClass();
                                        while (c != null) {
                                            try {
                                                Field f = c.getDeclaredField("mMultiDrawRadius");
                                                f.setAccessible(true);
                                                f.setFloat(param.thisObject, scaled);
                                                break;
                                            } catch (NoSuchFieldException nf) {
                                                c = c.getSuperclass();
                                            }
                                        }
                                    } catch (Throwable ignored) {}
                                    ElKingDiagLogger.logHookResult("ClearPanelBlur_EGL", true,
                                            "EglTextureView.blurBitmapInner pct=" + clearPanelBlurPct
                                                    + " orig=" + Math.round(orig) + " scaled=" + Math.round(scaled));
                                    break;
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_egl_blur_tv", "EglTextureView.blurBitmapInner", t);
        }

        try {
            Class<?> pbvCls = XposedHelpers.findClassIfExists("com.transsion.systemui.widget.PanelBlurView", cl);
            if (pbvCls != null) {
                XposedBridge.hookAllMethods(pbvCls, "draw", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!enabled || !(param.thisObject instanceof View)) return;
                            View v = (View) param.thisObject;
                            if (clearPanelBg) {
                                if (clearPanelBlurPct == 0) {
                                    if (v.getAlpha() != 0f) {
                                        v.setAlpha(0f);
                                    }
                                    param.setResult(null);
                                } else {
                                    // Dejar alpha íntegro para blur EGL progresivo; solo restaurar textureView si quedó oculta
                                    View tv = getFieldTyped(v, "textureView", View.class);
                                    if (tv != null && tv.getVisibility() != View.VISIBLE) {
                                        tv.setVisibility(View.VISIBLE);
                                    }
                                }
                            } else if (v.getAlpha() == 0f) {
                                v.setAlpha(1f);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable ignored) {}

        for (String ureClsName : new String[]{
                "com.transsion.hubsdk.api.view.TranUnionRenderEffectProxy",
                "com.transsion.hubsdk.core.view.TranThubUnionRenderEffect"}) {
            try {
                Class<?> ureCls = XposedHelpers.findClassIfExists(ureClsName, cl);
                if (ureCls == null) continue;
                try {
                    XposedBridge.hookAllMethods(ureCls, "enableLocalBlurRadius", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled || !clearPanelBg || param.args == null) return;
                                if (clearPanelBlurPct == 0) {
                                    for (int i = 0; i < param.args.length; i++) {
                                        if (param.args[i] instanceof Boolean) {
                                            param.args[i] = Boolean.FALSE;
                                        } else if (param.args[i] instanceof Number) {
                                            param.args[i] = 0f;
                                        }
                                    }
                                } else {
                                    // Ya escalado en TranDepthController.updateEffectBlurRadius; solo registrar ruta
                                    ElKingDiagLogger.logHookResult("ClearPanelBlur_LocalURE", true,
                                            "enableLocalBlurRadius pct=" + clearPanelBlurPct);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}

                try {
                    XposedBridge.hookAllMethods(ureCls, "enableGlobalBlurRadius", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled || !clearPanelBg || param.args == null) return;
                                if (param.args.length >= 1 && param.args[0] instanceof Number) {
                                    param.args[0] = (clearPanelBlurPct == 0)
                                            ? 0f
                                            : (((Number) param.args[0]).floatValue() * (clearPanelBlurPct / 100f));
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}

                try {
                    XposedBridge.hookAllMethods(ureCls, "enableStaticBlur", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (!enabled || !clearPanelBg || param.args == null) return;
                                float clearBlurScale = clearPanelBlurPct / 100f;
                                for (int i = 0; i < param.args.length; i++) {
                                    if (param.args[i] instanceof Boolean) {
                                        if (clearPanelBlurPct == 0) param.args[i] = Boolean.FALSE;
                                    } else if (param.args[i] instanceof Number) {
                                        param.args[i] = (clearPanelBlurPct == 0)
                                                ? 0f
                                                : (((Number) param.args[i]).floatValue() * clearBlurScale);
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable ignored) {}
            } catch (Throwable ignored) {}
        }

        // Control de desenfoque dinámico en XOS 15 / HiOS 15 (TrDynamicBlurController)
        try {
            Class<?> dynCls = XposedHelpers.findClassIfExists(
                    "com.transsion.systemui.blur.TrDynamicBlurController", cl);
            if (dynCls != null) {
                XposedBridge.hookAllMethods(dynCls, "blurView", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (enabled && clearPanelBg && clearPanelBlurPct == 0 && param.args != null
                                    && param.args.length >= 2 && param.args[1] instanceof Boolean) {
                                param.args[1] = Boolean.FALSE;
                            }
                        } catch (Throwable ignored) {}
                    }
                });
                ElKingDiagLogger.logHookResult("TrDynamicBlurController", true, "blurView");
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_tr_dyn_blur", "TrDynamicBlurController", t);
        }

        // Desenfoque RenderScript/widgetslib heredado en XOS 13-14 / HiOS 13-14 (DynamicBlur)
        try {
            Class<?> legacyDynCls = XposedHelpers.findClassIfExists(
                    "com.transsion.widgetslib.blur.DynamicBlur", cl);
            if (legacyDynCls != null) {
                XposedBridge.hookAllMethods(legacyDynCls, "updateBlurViewBackground", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (enabled && clearPanelBg && clearPanelBlurPct == 0) {
                                View blurTarget = getFieldTyped(param.thisObject, "mBlurView", View.class);
                                if (blurTarget != null && blurTarget.getBackground() != null) {
                                    blurTarget.setBackground(null);
                                }
                                param.setResult(null);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
                ElKingDiagLogger.logHookResult("TranssionDynamicBlur_13_14", true, "updateBlurViewBackground");
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_legacy_dyn_blur", "DynamicBlur", t);
        }
    }

    private void applyLiveBlurToShadeRoot(Object depthCtrl, int liveRadiusPx) {
        if (depthCtrl == null || Build.VERSION.SDK_INT < 31) return;
        try {
            if (Math.abs(lastShadeLiveBlurPx - liveRadiusPx) < 2 && liveRadiusPx > 0) {
                return;
            }
            View root = getFieldTyped(depthCtrl, "mRoot", View.class);
            if (root == null) root = getFieldTyped(depthCtrl, "root", View.class);
            if (root == null) root = getFieldTyped(depthCtrl, "mNotificationShadeWindowView", View.class);
            if (root == null) return;

            WindowManager wm = (WindowManager) root.getContext().getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return;
            if (!ApiCompat.isCrossWindowBlurEnabled(wm)) {
                liveShadeBlurActive = false;
                return;
            }
            boolean active = ApiCompat.applyShadeWindowBlur(wm, root, liveRadiusPx);
            liveShadeBlurActive = active;
            lastShadeLiveBlurPx = liveRadiusPx;
        } catch (Throwable t) {
            liveShadeBlurActive = false;
            ElKingDiagLogger.logFailureOnce("apply_shade_live_blur", "Live blur en NotificationShade", t);
        }
    }

    private void applyLiveBlurFromStaticCtrl(Object staticCtrl, int liveRadiusPx) {
        if (staticCtrl == null || Build.VERSION.SDK_INT < 31) return;
        try {
            View blurView = getFieldTyped(staticCtrl, "mBlurView", View.class);
            if (blurView == null) return;
            View root = blurView.getRootView();
            if (root == null) return;
            if (Math.abs(lastShadeLiveBlurPx - liveRadiusPx) < 2 && liveRadiusPx > 0) {
                return;
            }
            WindowManager wm = (WindowManager) root.getContext().getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return;
            boolean cwEnabled = ApiCompat.isCrossWindowBlurEnabled(wm);
            if (!cwEnabled && liveRadiusPx > 0) {
                liveShadeBlurActive = false;
                ElKingDiagLogger.logHookResult("ShadeLiveBlur_CW", false, "isCrossWindowBlurEnabled=false");
                return;
            }
            boolean active = ApiCompat.applyShadeWindowBlur(wm, root, liveRadiusPx);
            liveShadeBlurActive = active;
            lastShadeLiveBlurPx = liveRadiusPx;
            if (liveRadiusPx > 0) {
                ElKingDiagLogger.logHookResult("ShadeLiveBlur_Active", active, "radius=" + liveRadiusPx + " cw=" + cwEnabled);
            }
        } catch (Throwable t) {
            liveShadeBlurActive = false;
            ElKingDiagLogger.logFailureOnce("apply_static_live_blur", "Live blur desde StaticBlurController", t);
        }
    }

    private void syncStaticBlurViewAlpha(Object staticCtrl, boolean clear) {
        if (staticCtrl == null) return;
        try {
            View blurView = getFieldTyped(staticCtrl, "mBlurView", View.class);
            if (blurView != null) {
                if (clear || liveShadeBlurActive) {
                    if (blurView.getAlpha() != 0f) {
                        blurView.setAlpha(0f);
                    }
                } else if (clearPanelBg && clearPanelBlurPct > 0) {
                    // Restaurar visibilidad de textureView si StaticBlurHelper.disableBlur la ocultó en 0%
                    View tv = getFieldTyped(blurView, "textureView", View.class);
                    if (tv != null && tv.getVisibility() != View.VISIBLE) {
                        tv.setVisibility(View.VISIBLE);
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private void hookClearScrimBackdrop(ClassLoader cl) {
        try {
            Class<?> scrimCls = XposedHelpers.findClassIfExists("com.android.systemui.scrim.ScrimView", cl);
            if (scrimCls == null) return;
            try {
                XposedBridge.hookAllMethods(scrimCls, "setBlurRadius", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!enabled || !clearPanelBg || param.args == null) return;
                            if (param.args.length >= 1 && param.args[0] instanceof Number) {
                                param.args[0] = (clearPanelBlurPct == 0)
                                        ? 0f
                                        : (((Number) param.args[0]).floatValue() * (clearPanelBlurPct / 100f));
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            } catch (Throwable ignored) {}

            XposedBridge.hookAllMethods(scrimCls, "setViewAlpha", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        reloadPrefs(false);
                        if (!enabled || !clearPanelBg || !(param.thisObject instanceof View)) return;
                        if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof Float)) return;
                        View sv = (View) param.thisObject;
                        boolean isBackdrop = false;
                        int id = sv.getId();
                        if (id != View.NO_ID) {
                            try {
                                String name = sv.getResources().getResourceEntryName(id);
                                isBackdrop = "scrim_behind".equals(name) || "scrim_notifications".equals(name);
                            } catch (Throwable ignored) {}
                        }
                        if (!isBackdrop) {
                            String scrimName = getFieldTyped(sv, "mScrimName", String.class);
                            if (scrimName != null) {
                                String low = scrimName.toLowerCase(Locale.US);
                                isBackdrop = low.contains("behind") || low.contains("notif");
                            }
                        }
                        if (isBackdrop) {
                            float alpha = (Float) param.args[0];
                            float maxDim = clearPanelDimPct / 100f;
                            if (alpha > maxDim) {
                                param.args[0] = maxDim;
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    private void hookSystemUiLiquidGlass(ClassLoader cl, boolean isTranssionUi,
                                         final boolean hasTranDepthController, boolean hasTranGlassShadow) {
        // 1. Reproductor multimedia del Centro de Control (QuickCenterMediaView + MediaQuickCenterController)
        // En XOS/HiOS 15 (sin LiquidGlassShadow), QuickCenterMediaView no sobrescribe onDraw(),
        // por lo que debemos estilizar la tarjeta en construcción/configuración y actualización de datos.
        try {
            Class<?> mediaViewCls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.controls.media.QuickCenterMediaView", cl);
            if (mediaViewCls != null) {
                if (hasTranGlassShadow) {
                    XposedBridge.hookAllMethods(mediaViewCls, "onDraw", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            inMediaDraw.set(Boolean.TRUE);
                        }

                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            inMediaDraw.set(Boolean.FALSE);
                        }
                    });
                } else {
                    XC_MethodHook mediaCardHook = new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                reloadPrefs(false);
                                if (param.thisObject instanceof View) {
                                    applyMediaCardGlass((View) param.thisObject);
                                }
                            } catch (Throwable t) {
                                ElKingDiagLogger.logFailureOnce("qs_media_view", "QuickCenterMediaView", t);
                            }
                        }
                    };
                    try {
                        XposedBridge.hookAllConstructors(mediaViewCls, mediaCardHook);
                    } catch (Throwable ignored) {}
                    hookResilientMethods(
                            mediaViewCls,
                            "QuickCenterMediaView",
                            mediaCardHook,
                            "onFinishInflate", "onConfigurationChanged");

                    Class<?> mediaCtrlCls = XposedHelpers.findClassIfExists(
                            "com.android.systemui.controls.media.MediaQuickCenterController", cl);
                    if (mediaCtrlCls != null) {
                        XC_MethodHook ctrlHook = new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try {
                                    reloadPrefs(false);
                                    if (param.thisObject == null) return;
                                    View mv = getFieldTyped(param.thisObject, "mQuickCenterMediaView", View.class);
                                    if (mv != null) {
                                        applyMediaCardGlass(mv);
                                    }
                                } catch (Throwable t) {
                                    ElKingDiagLogger.logFailureOnce("qs_media_ctrl", "MediaQuickCenterController", t);
                                }
                            }
                        };
                        hookResilientMethods(
                                mediaCtrlCls,
                                "MediaQuickCenterController",
                                ctrlHook,
                                "updateQuickCenterData");
                    }
                }
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_qs_media", "QuickCenterMediaView", t);
        }

        // 1b. Slider de Volumen flotante y expandido (TrSeekbar.onDraw: sigue 1:1 a EdgeDragHandler sin deformación)
        try {
            Class<?> trSeekCls = XposedHelpers.findClassIfExists(
                    "com.transsion.systemui.widget.TrSeekbar", cl);
            if (trSeekCls != null) {
                XposedBridge.hookAllMethods(trSeekCls, "onDraw", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        inVolumeSeekbarDraw.set(Boolean.TRUE);
                        try {
                            reloadPrefs(false);
                            if (enabled && volumeGlass && param.thisObject != null) {
                                int tc = getIntField(param.thisObject, "mTrackColor", 0);
                                if ((tc >>> 24) > 0x7A) {
                                    setIntField(param.thisObject, "mTrackColor", (tc & 0x00FFFFFF) | 0x7A000000);
                                }
                            }
                        } catch (Throwable ignored) {}
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (enabled && volumeGlass
                                    && param.thisObject instanceof View
                                    && param.args != null && param.args.length > 0
                                    && param.args[0] instanceof Canvas) {
                                View sb = (View) param.thisObject;
                                if (iosExpandedMenus) {
                                    IosExpandedControlOverlay.markLongPressTarget(sb, IosExpandedControlOverlay.TYPE_VOLUME);
                                } else {
                                    IosExpandedControlOverlay.clearLongPressTarget(sb);
                                }
                                Canvas canvas = (Canvas) param.args[0];
                                int w = sb.getWidth();
                                int h = sb.getHeight();
                                if (w >= 16 && h >= 40) {
                                    float tw = getFloatField(sb, "mCurrentTrackWidth", w);
                                    if (tw < 12f || tw > w) tw = w;
                                    float halfW = tw * 0.5f;
                                    float cx = w * 0.5f;
                                    float pillR = Math.min(tw, h) * 0.5f;
                                    RectF pill = scratchRect.get();
                                    pill.set(cx - halfW, 0f, cx + halfW, h);
                                    LiquidGlassRenderer.drawGlassSurface(
                                            canvas, pill, pillR, currentConfig(safeDensity(sb)), true);
                                }
                            }
                        } catch (Throwable ignored) {
                        } finally {
                            inVolumeSeekbarDraw.set(Boolean.FALSE);
                        }
                    }
                });
            }
        } catch (Throwable ignored) {}

        // 2. Superficies del Centro de Control y TrSeekbar (Tiles, tarjetas, media y slider volumen)
        try {
            Class<?> liquidShadowCls = XposedHelpers.findClassIfExists(
                    "com.transsion.utils.LiquidGlassShadow", cl);
            if (liquidShadowCls != null) {
                XposedBridge.hookAllMethods(liquidShadowCls, "draw", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            if (Boolean.TRUE.equals(inNotifDraw.get()) && enabled && notifGlass) {
                                // Evita que XOS pinte su fondo gris fijo encima de las notificaciones
                                param.setResult(null);
                            }
                        } catch (Throwable ignored) {}
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!enabled) return;
                            if (Boolean.TRUE.equals(inNotifDraw.get())) return;
                            if (Boolean.TRUE.equals(inVolumeSeekbarDraw.get())) {
                                if (!volumeGlass) return;
                            } else {
                                boolean isMedia = Boolean.TRUE.equals(inMediaDraw.get());
                                if (isMedia ? !qsMediaGlass : !qsTilesGlass) return;
                            }
                            if (param.thisObject == null || param.args == null || param.args.length == 0
                                    || !(param.args[0] instanceof Canvas)) {
                                return;
                            }
                            Canvas canvas = (Canvas) param.args[0];
                            drawShadowGlassOverlay(param.thisObject, canvas);
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable ignored) {}

        // 2b. Centro de Control Multi-Página estilo iOS (Controles -> Música -> Modos)
        if (isTranssionUi) {
            hookIosMultiPageControlCenter(cl);
        }
        hookSystemUiControllersAndTiles(cl);

        // 2c. Fallback seguro para HiOS 14 / XOS 13-14 / AOSP (QSTileViewImpl y BrightnessSlider) cuando no existe LiquidGlassShadow
        if (!hasTranGlassShadow) {
            hookAospQsLiquidGlass(cl);
        }

        // 3. Sliders verticales de Brillo y Volumen en Centro de Control (SeekLayout)
        try {
            Class<?> seekCls = XposedHelpers.findClassIfExists(
                    "com.transsion.systemui.controlcenter.widget.SeekLayout", cl);
            if (seekCls != null) {
                XC_MethodHook sliderHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!(param.thisObject instanceof ViewGroup)) return;
                            ViewGroup vg = (ViewGroup) param.thisObject;
                            styleSeekLayoutChildren(vg);
                        } catch (Throwable ignored) {}
                    }
                };
                for (String m : new String[]{"onAttachedToWindow", "onConfigurationChanged", "setCentralSurfaces"}) {
                    try {
                        XposedBridge.hookAllMethods(seekCls, m, sliderHook);
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}

        // 3b. Contenedor fijo de brillo y tiles en XOS 13-14 / HiOS 13-14 (FixedTiles4xLayout)
        // En API 33-34 reemplaza a SeekLayout dentro de content_scroller para adjuntar brillo y Pager iOS.
        try {
            Class<?> fixedCls = XposedHelpers.findClassIfExists(
                    "com.transsion.systemui.controlcenter.FixedTiles4xLayout", cl);
            if (fixedCls != null) {
                XC_MethodHook fixedHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!(param.thisObject instanceof ViewGroup)) return;
                            final ViewGroup vg = (ViewGroup) param.thisObject;
                            bindSigCacheContextIfReady(vg);
                            View bright = getFieldTyped(vg, "mBrightness", View.class);
                            if (bright == null) {
                                bright = getFieldTyped(vg, "mBrightnessSlider", View.class);
                            }
                            if (bright != null) {
                                applyBrightnessSliderGlass(bright);
                            }
                            applyQsTreeFallback(vg, 0);
                            vg.post(new Runnable() {
                                @Override
                                public void run() {
                                    try {
                                        reloadPrefs(false);
                                        IosControlCenterPager.attachFromDescendant(
                                                vg, currentConfig(safeDensity(vg)),
                                                enabled && iosMultiPageCc, langEs);
                                    } catch (Throwable ignored) {}
                                }
                            });
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("fixed_tiles_4x", "FixedTiles4xLayout", t);
                        }
                    }
                };
                hookResilientMethods(
                        fixedCls,
                        "FixedTiles4xLayout",
                        fixedHook,
                        "onAttachedToWindow", "onFinishInflate", "refreshlayout",
                        "onConfigChanged", "setCentralSurfaces");
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_fixed_tiles", "FixedTiles4xLayout", t);
        }

        // 4. Notificaciones translúcidas Liquid Glass + Tarjeta Media multi-versión (API 33-36)
        if (isTranssionUi) {
            hookTranssionNotifications(cl);
        } else {
            hookAospNotifications(cl);
        }
        hookSystemUiMediaCards(cl);

        // 5. Panel de Volumen Flotante (API 33 Transsion usa com.transsion.systemui.volume.TrVolumeDialogImpl)
        int volHooked = 0;
        for (String volClsName : new String[]{
                "com.android.systemui.volume.TrVolumeDialogImpl",
                "com.transsion.systemui.volume.TrVolumeDialogImpl",
                "com.android.systemui.volume.VolumeDialogImpl"}) {
            try {
                Class<?> volCls = XposedHelpers.findClassIfExists(volClsName, cl);
                if (volCls == null) continue;
                XC_MethodHook volHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (param.thisObject == null) return;
                            if (enabled && volumeGlass) {
                                styleVolumeDialog(param.thisObject, isTranssionUi, hasTranDepthController);
                            }
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("style_volume_dialog", volClsName, t);
                        }
                    }
                };
                int methodsMatched = hookResilientMethods(
                        volCls,
                        "Volume_" + volCls.getSimpleName(),
                        volHook,
                        "initDialog", "showH", "-$$Nest$mshowH", "updateRowsH", "initRow", "recheckH");
                methodsMatched += hookSyntheticMethodsContaining(volCls, "showH", volHook);
                if (methodsMatched > 0) volHooked++;
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("hook_volume_cls", volClsName, t);
            }
        }
        ElKingDiagLogger.logHookResult("VolumeDialog", volHooked > 0, "hookedClasses=" + volHooked);
    }

    private int hookResilientMethods(
            Class<?> cls, String tag, XC_MethodHook callback, String... methodNames) {
        int count = 0;
        if (cls == null || methodNames == null) return 0;
        for (String m : methodNames) {
            try {
                java.util.Set<Object> hooked = XposedBridge.hookAllMethods(cls, m, callback);
                if (hooked != null && !hooked.isEmpty()) {
                    count += hooked.size();
                }
            } catch (Throwable ignored) {}
        }
        ElKingDiagLogger.logHookResult(tag, count > 0, cls.getName() + " methods=" + count);
        return count;
    }

    private int hookSyntheticMethodsContaining(Class<?> cls, String needle, XC_MethodHook callback) {
        int count = 0;
        if (cls == null || needle == null) return 0;
        try {
            for (Method m : cls.getDeclaredMethods()) {
                String name = m.getName();
                if (name.startsWith("-$$Nest$") && name.contains(needle)) {
                    try {
                        XposedBridge.hookMethod(m, callback);
                        count++;
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
        return count;
    }

    private void bindSigCacheContextIfReady(View v) {
        VersionedSignatureCache cache = sigCache;
        if (cache != null && v != null && v.getContext() != null) {
            cache.bindContext(v.getContext());
        }
    }

    private void hookAospQsLiquidGlass(final ClassLoader cl) {
        int hookedTargets = 0;
        for (String tileClsName : new String[]{
                "com.transsion.systemui.qs.tileimpl.TsResidentQSTileView",
                "com.transsion.systemui.qs.tileimpl.TsBigResidentQSTileView",
                "com.transsion.systemui.qs.tileimpl.TsQSTileView",
                "com.transsion.systemui.qs.tileimpl.TsQSTileBaseView",
                "com.android.systemui.qs.tileimpl.QSTileViewImpl",
                "com.transsion.systemui.qs.tileimpl.TrQSTileViewImpl"}) {
            try {
                Class<?> tileCls = XposedHelpers.findClassIfExists(tileClsName, cl);
                if (tileCls == null) continue;
                XC_MethodHook tileGlassHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!(param.thisObject instanceof View)) return;
                            final View v = (View) param.thisObject;
                            bindSigCacheContextIfReady(v);
                            if (v.getTag(TAG_QS_LAYOUT_LISTENER) == null) {
                                v.setTag(TAG_QS_LAYOUT_LISTENER, Boolean.TRUE);
                                v.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                                    @Override
                                    public void onLayoutChange(View view, int l, int t, int r, int b,
                                                               int ol, int ot, int or, int ob) {
                                        try {
                                            applyTileGlassWithFade(view);
                                        } catch (Throwable ignored) {}
                                    }
                                });
                            }
                            applyTileGlassWithFade(v);
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("qs_tile_apply", tileClsName, t);
                        }
                    }
                };
                hookedTargets += hookResilientMethods(
                        tileCls,
                        "QSTile_" + tileCls.getSimpleName(),
                        tileGlassHook,
                        "init", "handleStateChanged", "onStateChanged", "reInitColor",
                        "setLayoutBg", "setTileLayoutBg", "refreshView",
                        "onAttachedToWindow", "onLayout", "onSizeChanged", "onConfigurationChanged");
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("qs_tile_hook", tileClsName, t);
            }
        }

        for (String sliderClsName : new String[]{
                "com.transsion.systemui.widget.TrBrightnessSliderView",
                "com.android.systemui.settings.brightness.BrightnessSliderView",
                "com.android.systemui.settings.brightness.ToggleSliderView"}) {
            try {
                Class<?> sCls = XposedHelpers.findClassIfExists(sliderClsName, cl);
                if (sCls == null) continue;
                XC_MethodHook sliderGlassHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!(param.thisObject instanceof View)) return;
                            final View v = (View) param.thisObject;
                            if (v.getTag(TAG_QS_LAYOUT_LISTENER) == null) {
                                v.setTag(TAG_QS_LAYOUT_LISTENER, Boolean.TRUE);
                                v.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                                    @Override
                                    public void onLayoutChange(View view, int l, int t, int r, int b,
                                                               int ol, int ot, int or, int ob) {
                                        try {
                                            applyBrightnessSliderGlass(view);
                                        } catch (Throwable ignored) {}
                                    }
                                });
                            }
                            applyBrightnessSliderGlass(v);
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("qs_slider_apply", sliderClsName, t);
                        }
                    }
                };
                hookedTargets += hookResilientMethods(
                        sCls,
                        "Brightness_" + sCls.getSimpleName(),
                        sliderGlassHook,
                        "onFinishInflate", "onAttachedToWindow", "onUiModeChanged",
                        "updateIcon", "onLayout", "onSizeChanged");
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("qs_slider_hook", sliderClsName, t);
            }
        }

        // Respaldo dinámico por recorrido del árbol de vistas para XOS 13-15 / HiOS 13-15 / AOSP
        // cuando no existe LiquidGlassShadow ni coinciden IDs de recursos en QCPanelView/QSPanel.
        for (String panelClsName : new String[]{
                "com.transsion.systemui.controlcenter.QCPanelView",
                "com.transsion.systemui.controlcenter.FixedTiles4xLayout",
                "com.transsion.systemui.controlcenter.LeftFixedTiles4xLayout",
                "com.transsion.systemui.controlcenter.qscontrol.TrQSPanel",
                "com.transsion.systemui.controlcenter.qscontrol.TrQuickQSPanel",
                "com.transsion.systemui.controlcenter.widget.CustomGridLayout",
                "com.transsion.systemui.controlcenter.widget.VariableFixedTilesLayout",
                "com.android.systemui.qs.QSPanel",
                "com.android.systemui.qs.QuickStatusBarHeader"}) {
            try {
                Class<?> panelCls = XposedHelpers.findClassIfExists(panelClsName, cl);
                if (panelCls == null) continue;
                XC_MethodHook treeFallbackHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!(param.thisObject instanceof ViewGroup)) return;
                            ViewGroup vg = (ViewGroup) param.thisObject;
                            bindSigCacheContextIfReady(vg);
                            applyQsTreeFallback(vg, 0);
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("qs_tree_fallback", panelClsName, t);
                        }
                    }
                };
                hookedTargets += hookResilientMethods(
                        panelCls,
                        "QSTree_" + panelCls.getSimpleName(),
                        treeFallbackHook,
                        "onLayout", "onAttachedToWindow", "onFinishInflate",
                        "onConfigurationChanged", "onConfigChanged", "refreshlayout",
                        "addTile", "createTileView", "initVariableTiles");
            } catch (Throwable ignored) {}
        }

        // Registro informativo si el sistema usa QS Compose (Android 15/16 Pixel/AOSP)
        if (XposedHelpers.findClassIfExists(
                "com.android.systemui.qs.panels.ui.compose.infinitegrid.TileDefaults", cl) != null) {
            ElKingDiagLogger.logHookResult("QS_Compose_Detected", true, "SystemUI usa Jetpack Compose QS");
        }
        ElKingDiagLogger.logHookResult("AospOrLegacyQsFallback", hookedTargets > 0, "targets=" + hookedTargets);
    }

    private void applyBrightnessSliderGlass(View v) {
        if (v == null || v.getWidth() < 40 || v.getHeight() < 24) return;
        if (enabled && qsSlidersGlass) {
            float nativeR = resolveNativeCornerRadius(v, safeDensity(v), true);
            applyGlassForeground(v, currentConfig(safeDensity(v)), nativeR, false);
        } else {
            clearGlassForeground(v);
        }
        if (enabled && iosExpandedMenus) {
            int type = looksLikeVolumeView(v)
                    ? IosExpandedControlOverlay.TYPE_VOLUME
                    : IosExpandedControlOverlay.TYPE_BRIGHTNESS;
            IosExpandedControlOverlay.markLongPressTarget(v, type);
        } else {
            IosExpandedControlOverlay.clearLongPressTarget(v);
        }
    }

    private void applyMediaCardGlass(final View mv) {
        if (mv == null) return;
        if (mv.getTag(TAG_QS_LAYOUT_LISTENER) == null) {
            mv.setTag(TAG_QS_LAYOUT_LISTENER, Boolean.TRUE);
            mv.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View view, int l, int t, int r, int b,
                                           int ol, int ot, int or, int ob) {
                    try {
                        applyMediaCardGlass(view);
                    } catch (Throwable ignored) {}
                }
            });
        }
        if (mv.getWidth() < 48 || mv.getHeight() < 48) return;
        if (enabled && qsMediaGlass) {
            Drawable bg = mv.getBackground();
            if (bg != null && bg.getAlpha() > 165) {
                try { bg.mutate().setAlpha(155); } catch (Throwable ignored) {}
            }
            View topContainer = getFieldTyped(mv, "mTopMediaContainer", View.class);
            if (topContainer != null) {
                Drawable tbg = topContainer.getBackground();
                if (tbg != null && tbg.getAlpha() > 165) {
                    try { tbg.mutate().setAlpha(155); } catch (Throwable ignored) {}
                }
            }
            float density = safeDensity(mv);
            float nativeR = resolveNativeCornerRadius(mv, density, false);
            applyGlassForeground(mv, currentConfig(density), nativeR, true);
        } else {
            clearGlassForeground(mv);
        }
    }

    private void applyTileGlassWithFade(View v) {
        if (v == null) return;
        // Resuelve la superficie visual real del tile según versión Transsion/AOSP:
        // 1) Propias dimensiones/fondo del View (XOS 15 TsResidentQSTileView / AOSP QSTileViewImpl)
        // 2) mTileLayout (XOS/HiOS 13-14 TsResidentQSTileView)
        // 3) mIconFrame con background (XOS/HiOS 15 TsQSTileBaseView)
        // 4) mBg = TrQsTileBgView ImageView con ShapeDrawable (XOS/HiOS 13-14 TsQSTileBaseView/TsQSTileView)
        View target = v;
        if (v.getBackground() == null) {
            View tileLayout = getFieldTyped(v, "mTileLayout", View.class);
            View iconFrame = getFieldTyped(v, "mIconFrame", View.class);
            View bgView = getFieldTyped(v, "mBg", View.class);
            if (tileLayout != null && tileLayout.getWidth() >= 24 && tileLayout.getHeight() >= 24
                    && tileLayout.getBackground() != null) {
                target = tileLayout;
            } else if (iconFrame != null && iconFrame.getWidth() >= 24 && iconFrame.getHeight() >= 24
                    && iconFrame.getBackground() != null) {
                target = iconFrame;
            } else if (bgView != null && bgView.getWidth() >= 24 && bgView.getHeight() >= 24) {
                target = bgView;
            }
        }
        if (target.getWidth() < 24 || target.getHeight() < 24) return;
        if (enabled && qsTilesGlass) {
            Drawable bg = target.getBackground();
            if (bg != null && bg.getAlpha() > 165) {
                try {
                    // Nunca asumir que el fondo sigue atenuado tras TsResidentQSTileView.setLayoutBg()
                    bg.mutate().setAlpha(155);
                    target.setTag(TAG_QS_BG_FADED, Boolean.TRUE);
                } catch (Throwable ignored) {}
            }
            if (target instanceof android.widget.ImageView) {
                Drawable imgD = ((android.widget.ImageView) target).getDrawable();
                if (imgD != null && imgD.getAlpha() > 165) {
                    try {
                        imgD.mutate().setAlpha(155);
                        target.setTag(TAG_QS_BG_FADED, Boolean.TRUE);
                    } catch (Throwable ignored) {}
                }
            }
            float nativeR = resolveNativeCornerRadius(target, safeDensity(target), false);
            applyGlassForeground(target, currentConfig(safeDensity(target)), nativeR, true);
        } else {
            clearGlassForeground(v);
            if (target != v) {
                clearGlassForeground(target);
            }
        }
        if (enabled && iosExpandedMenus && (looksLikeFlashlightTile(v) || looksLikeFlashlightTile(target))) {
            IosExpandedControlOverlay.markLongPressTarget(v, IosExpandedControlOverlay.TYPE_FLASHLIGHT);
        } else {
            IosExpandedControlOverlay.clearLongPressTarget(v);
        }
    }

    private void applyQsTreeFallback(View v, int depth) {
        if (v == null || depth > 7) return;
        if (v.getTag(IosControlCenterPager.TAG_PAGER_STATE) != null) return;
        String clsName = v.getClass().getName();
        CharSequence cd = v.getContentDescription();
        String cdLow = (cd != null) ? cd.toString().toLowerCase(Locale.US) : "";

        boolean looksLikeMedia = clsName.contains("QuickCenterMediaView");
        boolean looksLikeTile = clsName.contains("QSTile")
                || clsName.contains("QsItem")
                || clsName.contains("TileView")
                || clsName.contains("PluginQs");
        boolean looksLikeSlider = (v instanceof android.widget.AbsSeekBar)
                || clsName.contains("BrightnessSlider")
                || clsName.contains("SeekLayout")
                || clsName.contains("TrSeekbar")
                || cdLow.contains("brightness")
                || cdLow.contains("brillo");

        if (looksLikeMedia && v.getWidth() >= 48 && v.getHeight() >= 48) {
            applyMediaCardGlass(v);
            return;
        }
        if (looksLikeSlider && v.getWidth() >= 40 && v.getHeight() >= 24) {
            applyBrightnessSliderGlass(v);
            return;
        }
        if (looksLikeTile && v.getWidth() >= 24 && v.getHeight() >= 24) {
            applyTileGlassWithFade(v);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                applyQsTreeFallback(vg.getChildAt(i), depth + 1);
            }
        }
    }

    private void hookIosMultiPageControlCenter(ClassLoader cl) {
        // 1. Gesto vertical al final del ScrollView del Centro de Control (Página 0 -> Música)
        try {
            XposedBridge.hookAllMethods(ScrollView.class, "dispatchTouchEvent", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (!(param.thisObject instanceof ScrollView)) return;
                        ScrollView sv = (ScrollView) param.thisObject;
                        if (!(sv.getParent() instanceof View)) return;
                        if (((View) sv.getParent()).getTag(IosControlCenterPager.TAG_PAGER_STATE) == null) return;
                        if (param.args != null && param.args.length > 0 && param.args[0] instanceof MotionEvent) {
                            IosControlCenterPager.handleScrollerTouch(sv, (MotionEvent) param.args[0]);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}

        // 1b. Evita que QCPanelView intercepte toques sobre la barra lateral o páginas Música/Modos
        try {
            Class<?> qcCls = XposedHelpers.findClassIfExists(
                    "com.transsion.systemui.controlcenter.QCPanelView", cl);
            if (qcCls != null) {
                XposedBridge.hookAllMethods(qcCls, "dispatchTouchEvent", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            if (!enabled || !iosMultiPageCc || IosExpandedControlOverlay.isShowing()) return;
                            if (param.thisObject instanceof View && param.args != null
                                    && param.args.length > 0 && param.args[0] instanceof MotionEvent) {
                                IosControlCenterPager.handleDispatchTouch(
                                        (View) param.thisObject, (MotionEvent) param.args[0]);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
                XposedBridge.hookAllMethods(qcCls, "onInterceptTouchEvent", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            if (IosExpandedControlOverlay.isShowing()) {
                                param.setResult(Boolean.FALSE);
                                return;
                            }
                            if (!enabled || !iosMultiPageCc) return;
                            if (param.args != null && param.args.length > 0
                                    && param.args[0] instanceof MotionEvent
                                    && IosControlCenterPager.shouldPreventPanelIntercept((MotionEvent) param.args[0])) {
                                param.setResult(Boolean.FALSE);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable ignored) {}

        // 1b-bis. Fracción continua de expansión desde ControlCenterController (patrón TranEntry)
        try {
            Class<?> cccCls = XposedHelpers.findClassIfExists(
                    "com.transsion.systemui.controlcenter.ControlCenterController", cl);
            if (cccCls != null) {
                XposedBridge.hookAllMethods(cccCls, "setExpandedHeightInternal", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (!enabled || !iosMultiPageCc || param.thisObject == null) return;
                            Object fracObj = XposedHelpers.getObjectField(
                                    param.thisObject, "mExpandedFraction");
                            if (fracObj instanceof Float) {
                                IosControlCenterPager.onExpansionFraction((Float) fracObj);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_cc_expansion", "ControlCenterController.setExpandedHeightInternal", t);
        }

        // 1c. Intercepción segura de pulsación larga (>=380ms) para menús expandidos iOS sin romper arrastre.
        // En XOS 16 los contenedores volume_layout/brightness_layout y tiles son ViewGroup, que sobrescriben
        // dispatchTouchEvent sin invocar View.dispatchTouchEvent; por eso hookeamos ambas clases.
        XC_MethodHook expandedTouchHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (!(param.thisObject instanceof View)) return;
                    if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof MotionEvent)) {
                        return;
                    }
                    if (IosExpandedControlOverlay.handleTargetDispatchTouch(
                            (View) param.thisObject, (MotionEvent) param.args[0], expandedConfigSupplier)) {
                        param.setResult(Boolean.TRUE);
                    }
                } catch (Throwable ignored) {}
            }
        };
        try {
            XposedBridge.hookAllMethods(View.class, "dispatchTouchEvent", expandedTouchHook);
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_expanded_touch", "View.dispatchTouchEvent", t);
        }
        try {
            XposedBridge.hookAllMethods(ViewGroup.class, "dispatchTouchEvent", expandedTouchHook);
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_expanded_touch_vg", "ViewGroup.dispatchTouchEvent", t);
        }

        // 2. Panel expandido de 4 sliders de volumen (API 34-36 android.systemui vs API 33 transsion.systemui)
        for (String extVolName : new String[]{
                "com.android.systemui.volume.TrExtensionVolumeView",
                "com.transsion.systemui.volume.TrExtensionVolumeView"}) {
            try {
                Class<?> extVolCls = XposedHelpers.findClassIfExists(extVolName, cl);
                if (extVolCls == null) continue;
                XC_MethodHook extHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (!(param.thisObject instanceof View)) return;
                            View ev = (View) param.thisObject;
                            if (!enabled || !volumeGlass) {
                                ev.setTag(TAG_EXT_VOL_SIG, null);
                                clearGlassForeground(ev);
                                return;
                            }
                            float density = safeDensity(ev);
                            LiquidGlassRenderer.Config cfg = currentConfig(density);
                            int sig = cfg.signature() ^ (ev.getWidth() * 10007) ^ (ev.getHeight() * 31);
                            if (Integer.valueOf(sig).equals(ev.getTag(TAG_EXT_VOL_SIG))) {
                                return;
                            }
                            ev.setTag(TAG_EXT_VOL_SIG, sig);
                            float cornerPx = 28f * density;
                            // Nunca sobrescribir setBackground() en TranSystemUI (evita ClassCastException en XOS 16.3)
                            ev.setClipToOutline(true);
                            applyGlassForeground(ev, cfg, cornerPx, true);
                        } catch (Throwable ignored) {}
                    }
                };
                for (String m : new String[]{"onAttachedToWindow", "onLayout"}) {
                    try {
                        XposedBridge.hookAllMethods(extVolCls, m, extHook);
                    } catch (Throwable ignored) {}
                }
                ElKingDiagLogger.logHookResult("TrExtensionVolume_" + extVolCls.getSimpleName(), true, extVolName);
            } catch (Throwable ignored) {}
        }
    }

    private static boolean looksLikeVolumeView(View v) {
        if (v == null) return false;
        String cls = v.getClass().getName().toLowerCase(Locale.US);
        if (cls.contains("volume") || cls.contains("trseekbar")) return true;
        CharSequence cd = v.getContentDescription();
        if (cd != null) {
            String s = cd.toString().toLowerCase(Locale.US);
            if (s.contains("vol") || s.contains("sound") || s.contains("sonido") || s.contains("audio")) {
                return true;
            }
        }
        return false;
    }

    private static boolean looksLikeFlashlightTile(View v) {
        if (v == null) return false;
        String cls = v.getClass().getName().toLowerCase(Locale.US);
        if (cls.contains("flashlight") || cls.contains("torch")) return true;
        return subtreeContainsText(v, "flashlight", "linterna", "torch");
    }

    private static boolean subtreeContainsText(View v, String... kws) {
        if (v == null) return false;
        CharSequence cd = v.getContentDescription();
        if (cd != null) {
            String low = cd.toString().toLowerCase(Locale.US);
            for (String k : kws) {
                if (low.contains(k)) return true;
            }
        }
        if (v instanceof TextView) {
            CharSequence txt = ((TextView) v).getText();
            if (txt != null) {
                String low = txt.toString().toLowerCase(Locale.US);
                for (String k : kws) {
                    if (low.contains(k)) return true;
                }
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            int n = Math.min(vg.getChildCount(), 8);
            for (int i = 0; i < n; i++) {
                if (subtreeContainsText(vg.getChildAt(i), kws)) return true;
            }
        }
        return false;
    }

    private void hookSystemUiControllersAndTiles(ClassLoader cl) {
        for (String flashClsName : new String[]{
                "com.android.systemui.statusbar.policy.TrFlashlightControllerImpl",
                "com.android.systemui.statusbar.policy.FlashlightControllerImpl",
                "com.transsion.systemui.statusbar.policy.TrFlashlightControllerImpl"}) {
            try {
                Class<?> flashCls = XposedHelpers.findClassIfExists(flashClsName, cl);
                if (flashCls != null) {
                    XC_MethodHook flashHook = new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (param.thisObject != null) {
                                    IosControlCenterPager.registerFlashlightController(param.thisObject);
                                }
                            } catch (Throwable ignored) {}
                        }
                    };
                    try { XposedBridge.hookAllConstructors(flashCls, flashHook); } catch (Throwable ignored) {}
                    try { XposedBridge.hookAllMethods(flashCls, "setFlashlight", flashHook); } catch (Throwable ignored) {}
                    try { XposedBridge.hookAllMethods(flashCls, "isEnabled", flashHook); } catch (Throwable ignored) {}
                    try { XposedBridge.hookAllMethods(flashCls, "getIsBackTorchON", flashHook); } catch (Throwable ignored) {}
                    try { XposedBridge.hookAllMethods(flashCls, "setBrightFlashlight", flashHook); } catch (Throwable ignored) {}
                    ElKingDiagLogger.logHookResult("FlashlightCtrl_" + flashCls.getSimpleName(), true, flashClsName);
                }
            } catch (Throwable ignored) {}
        }

        for (String hotspotClsName : new String[]{
                "com.android.systemui.statusbar.policy.HotspotControllerImpl",
                "com.transsion.systemui.statusbar.policy.TrHotspotControllerImpl"}) {
            try {
                Class<?> hotspotCls = XposedHelpers.findClassIfExists(hotspotClsName, cl);
                if (hotspotCls != null) {
                    XC_MethodHook hotspotHook = new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (param.thisObject != null) {
                                    IosControlCenterPager.registerHotspotController(param.thisObject);
                                }
                            } catch (Throwable ignored) {}
                        }
                    };
                    try { XposedBridge.hookAllConstructors(hotspotCls, hotspotHook); } catch (Throwable ignored) {}
                    try { XposedBridge.hookAllMethods(hotspotCls, "setHotspotEnabled", hotspotHook); } catch (Throwable ignored) {}
                    try { XposedBridge.hookAllMethods(hotspotCls, "isHotspotEnabled", hotspotHook); } catch (Throwable ignored) {}
                }
            } catch (Throwable ignored) {}
        }

        try {
            Class<?> tileCls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.qs.tileimpl.QSTileImpl", cl);
            if (tileCls != null) {
                XC_MethodHook tileHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            Object tile = param.thisObject;
                            if (tile == null) return;
                            String spec = null;
                            try {
                                Object s = XposedHelpers.callMethod(tile, "getTileSpec");
                                if (s instanceof String) spec = (String) s;
                            } catch (Throwable ignored) {}
                            if (spec == null || spec.isEmpty()) {
                                Object f = getFieldTyped(tile, "mTileSpec", String.class);
                                if (f instanceof String) spec = (String) f;
                            }
                            if (spec != null && !spec.isEmpty()) {
                                IosControlCenterPager.registerQsTile(spec, tile);
                            }
                        } catch (Throwable ignored) {}
                    }
                };
                for (String m : new String[]{"setTileSpec", "refreshState", "handleRefreshState"}) {
                    try {
                        XposedBridge.hookAllMethods(tileCls, m, tileHook);
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
    }

    private void drawShadowGlassOverlay(Object shadowObj, Canvas canvas) {
        RectF rectClip = getFieldTyped(shadowObj, "rectClip", RectF.class);
        RectF targetRect = scratchRect.get();
        if (rectClip != null && rectClip.width() >= 8f && rectClip.height() >= 8f) {
            targetRect.set(rectClip);
        } else {
            int aw = getIntField(shadowObj, "actualWidth", 0);
            int ah = getIntField(shadowObj, "actualHeight", 0);
            if (aw < 8 || ah < 8) return;
            targetRect.set(0f, 0f, aw, ah);
        }

        float density = safeDensity(null);
        boolean isCircle = getBoolField(shadowObj, "shouldDrawCircle", false);
        float cRadius = getFloatField(shadowObj, "cornerRadius", 0f);
        float minDim = Math.min(targetRect.width(), targetRect.height());
        float maxDim = Math.max(targetRect.width(), targetRect.height());
        float maxR = minDim * 0.5f;
        float radius;
        if (isCircle) {
            radius = maxR;
        } else if (cRadius >= minDim * 0.40f) {
            radius = maxR;
        } else if (cRadius > 1f) {
            radius = Math.min(cRadius, maxR);
        } else if (maxDim > minDim * 1.30f && minDim <= 96f * density) {
            radius = maxR;
        } else {
            radius = LiquidGlassRenderer.resolveCornerRadius(
                    Math.round(targetRect.width()), Math.round(targetRect.height()), density, -1f);
        }

        LiquidGlassRenderer.drawGlassSurface(canvas, targetRect, radius, currentConfig(density), true);
    }

    private void styleSeekLayoutChildren(final ViewGroup seekLayout) {
        if (seekLayout.getTag(TAG_SEEK_LAYOUT_LISTENER) == null) {
            seekLayout.setTag(TAG_SEEK_LAYOUT_LISTENER, Boolean.TRUE);
            seekLayout.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int l, int t, int r, int b,
                                           int ol, int ot, int or, int ob) {
                    try {
                        reloadPrefs(false);
                        styleSeekLayoutChildren((ViewGroup) v);
                    } catch (Throwable ignored) {}
                }
            });
        }
        int count = seekLayout.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = seekLayout.getChildAt(i);
            if (child == null || child instanceof Space) continue;
            int w = child.getWidth();
            int h = child.getHeight();
            if (w <= 40 || h <= 40) continue;

            if (!enabled || !qsSlidersGlass) {
                clearGlassForeground(child);
            } else {
                float density = safeDensity(child);
                LiquidGlassRenderer.Config cfg = currentConfig(density);
                float sliderCornerPx = resolveNativeCornerRadius(child, density, true);
                applyGlassForeground(child, cfg, sliderCornerPx, false);
            }
            if (enabled && iosExpandedMenus) {
                int expType = looksLikeVolumeView(child)
                        ? IosExpandedControlOverlay.TYPE_VOLUME
                        : IosExpandedControlOverlay.TYPE_BRIGHTNESS;
                IosExpandedControlOverlay.markLongPressTarget(child, expType);
            } else {
                IosExpandedControlOverlay.clearLongPressTarget(child);
            }
        }

        // Adjunta/actualiza el pager multi-página iOS sobre el FrameLayout raíz de content_scroller
        seekLayout.post(new Runnable() {
            @Override
            public void run() {
                try {
                    reloadPrefs(false);
                    IosControlCenterPager.attachFromDescendant(
                            seekLayout, currentConfig(safeDensity(seekLayout)),
                            enabled && iosMultiPageCc, langEs);
                } catch (Throwable t) {
                    XposedBridge.log("[ElKingBlurUI] SeekLayout pager err: " + Log.getStackTraceString(t));
                }
            }
        });
    }

    private void hookTranssionNotifications(ClassLoader cl) {
        try {
            Class<?> trNotifBg = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.notification.row.TrNotificationBackgroundView", cl);
            if (trNotifBg == null) {
                hookAospNotifications(cl);
                return;
            }
            XposedBridge.hookAllMethods(trNotifBg, "onDraw", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    inNotifDraw.set(Boolean.TRUE);
                    try {
                        reloadPrefs(false);
                        if (!(param.thisObject instanceof View)) return;
                        int targetAlpha = (enabled && notifGlass) ? computeNotificationAlpha() : 255;
                        setIntField(param.thisObject, "mDrawableAlpha", targetAlpha);
                        Drawable bg = getFieldTyped(param.thisObject, "mBackground", Drawable.class);
                        if (bg != null) {
                            bg.mutate().setAlpha(targetAlpha);
                        }
                    } catch (Throwable ignored) {}
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (!enabled || !notifGlass) return;
                        if (!(param.thisObject instanceof View) || param.args == null
                                || param.args.length == 0 || !(param.args[0] instanceof Canvas)) {
                            return;
                        }
                        View v = (View) param.thisObject;
                        Canvas canvas = (Canvas) param.args[0];
                        drawNotificationGlass(v, canvas);
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("tr_notif_ondraw", "TrNotificationBackgroundView", t);
                    } finally {
                        inNotifDraw.set(Boolean.FALSE);
                    }
                }
            });
            ElKingDiagLogger.logHookResult("TrNotifications", true, trNotifBg.getName());
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_tr_notif", "TrNotificationBackgroundView", t);
        }
    }

    private void hookSystemUiMediaCards(ClassLoader cl) {
        VersionedSignatureCache cache = sigCache;
        try {
            // IlluminationDrawable: API 35-36 -> API 34 -> API 33
            Class<?> illumCls = (cache != null)
                    ? cache.resolveFirstClass("media_illum", cl,
                            "com.android.systemui.media.controls.ui.drawable.IlluminationDrawable",
                            "com.android.systemui.media.controls.ui.IlluminationDrawable",
                            "com.android.systemui.media.IlluminationDrawable")
                    : XposedHelpers.findClassIfExists(
                            "com.android.systemui.media.controls.ui.drawable.IlluminationDrawable", cl);
            if (illumCls != null) {
                XposedBridge.hookAllMethods(illumCls, "draw", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (param.thisObject == null) return;
                            Paint p = getFieldTyped(param.thisObject, "paint", Paint.class);
                            if (p != null) {
                                int a = (enabled && (notifGlass || qsMediaGlass))
                                        ? clampInt(computeNotificationAlpha() + 28, 64, 150)
                                        : 255;
                                p.setAlpha(a);
                            }
                        } catch (Throwable ignored) {}
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (!enabled || !(notifGlass || qsMediaGlass)) return;
                            if (!(param.thisObject instanceof Drawable) || param.args == null
                                    || param.args.length == 0 || !(param.args[0] instanceof Canvas)) {
                                return;
                            }
                            Drawable dr = (Drawable) param.thisObject;
                            Canvas canvas = (Canvas) param.args[0];
                            Rect b = dr.getBounds();
                            if (b == null || b.width() < 48 || b.height() < 48) return;
                            float density = safeDensity(null);
                            float cr = getFloatField(dr, "cornerRadius", 28f * density);
                            if (cr <= 1f) cr = 28f * density;
                            cr = Math.min(cr, Math.min(b.width(), b.height()) * 0.5f);
                            RectF rect = scratchRect.get();
                            rect.set(b.left, b.top, b.right, b.bottom);
                            LiquidGlassRenderer.drawNotificationGlassSurface(
                                    canvas, rect, cr, currentConfig(density));
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("illum_draw", "IlluminationDrawable", t);
                        }
                    }
                });
                ElKingDiagLogger.logHookResult("IlluminationDrawable", true, illumCls.getName());
            } else {
                ElKingDiagLogger.logHookResult("IlluminationDrawable", false, "No encontrado en API 33-36");
            }

            // MediaViewHolder: API 35-36 -> API 33-34 -> API 33
            Class<?> mediaHolderCls = (cache != null)
                    ? cache.resolveFirstClass("media_holder", cl,
                            "com.android.systemui.media.controls.ui.view.MediaViewHolder",
                            "com.android.systemui.media.controls.models.player.MediaViewHolder",
                            "com.android.systemui.media.MediaViewHolder")
                    : XposedHelpers.findClassIfExists(
                            "com.android.systemui.media.controls.ui.view.MediaViewHolder", cl);
            if (mediaHolderCls != null) {
                XposedBridge.hookAllConstructors(mediaHolderCls, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            styleNotificationMediaHolder(param.thisObject);
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("media_holder_ctor", mediaHolderCls.getName(), t);
                        }
                    }
                });
                ElKingDiagLogger.logHookResult("MediaViewHolder", true, mediaHolderCls.getName());
            } else {
                ElKingDiagLogger.logHookResult("MediaViewHolder", false, "No encontrado en API 33-36");
            }

            // MediaControlPanel: API 35-36 -> API 34 -> API 33
            Class<?> mediaPanelCls = (cache != null)
                    ? cache.resolveFirstClass("media_panel", cl,
                            "com.android.systemui.media.controls.ui.controller.MediaControlPanel",
                            "com.android.systemui.media.controls.ui.MediaControlPanel",
                            "com.android.systemui.media.MediaControlPanel")
                    : XposedHelpers.findClassIfExists(
                            "com.android.systemui.media.controls.ui.controller.MediaControlPanel", cl);
            if (mediaPanelCls != null) {
                XC_MethodHook bindHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (param.thisObject == null) return;
                            Object holder = getFieldTyped(param.thisObject, "mMediaViewHolder", Object.class);
                            if (holder == null) {
                                holder = getFieldTyped(param.thisObject, "mediaViewHolder", Object.class);
                            }
                            if (holder != null) {
                                styleNotificationMediaHolder(holder);
                            }
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("media_panel_bind", mediaPanelCls.getName(), t);
                        }
                    }
                };
                hookResilientMethods(mediaPanelCls, "MediaControlPanel", bindHook, "bindPlayer", "bind");
            } else {
                ElKingDiagLogger.logHookResult("MediaControlPanel", false, "No encontrado en API 33-36");
            }

            Class<?> trMediaPanelCls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.media.controls.ui.controller.TrBaseMediaControlPanel", cl);
            if (trMediaPanelCls != null) {
                XposedBridge.hookAllMethods(trMediaPanelCls, "trBindArtworkAndColors", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (param.thisObject == null) return;
                            Object holder = getFieldTyped(param.thisObject, "mMediaViewHolder", Object.class);
                            if (holder != null) {
                                styleNotificationMediaHolder(holder);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_media_cards", "SystemUI Media", t);
        }
    }

    private void applyMediaPlayerGlassPass(View player, View playerBg) {
        try {
            if (!enabled || !(notifGlass || qsMediaGlass)) {
                clearGlassForeground(player);
                if (playerBg != null) {
                    setIntField(playerBg, "mDrawableAlpha", 255);
                    Drawable bg = getFieldTyped(playerBg, "mBackground", Drawable.class);
                    if (bg != null) bg.mutate().setAlpha(255);
                }
                return;
            }
            int mediaAlpha = clampInt(computeNotificationAlpha(), 20, 128);
            Drawable bg = player.getBackground();
            if (bg != null) {
                bg.mutate().setAlpha(mediaAlpha);
            }
            if (playerBg != null) {
                setIntField(playerBg, "mDrawableAlpha", mediaAlpha);
                Drawable pBg = getFieldTyped(playerBg, "mBackground", Drawable.class);
                if (pBg != null) pBg.mutate().setAlpha(mediaAlpha);
            }
            float density = safeDensity(player);
            applyGlassForeground(player, currentConfig(density), 26f * density, false);
        } catch (Throwable ignored) {}
    }

    private void styleNotificationMediaHolder(Object holder) {
        if (holder == null) return;
        View pView = getFieldTyped(holder, "player", View.class);
        if (pView == null) pView = getFieldTyped(holder, "playerView", View.class);
        if (pView == null) pView = getFieldTyped(holder, "itemView", View.class);
        if (pView == null) return;
        final View player = pView;
        View bgView = getFieldTyped(holder, "playerBg", View.class);
        if (bgView == null) bgView = getFieldTyped(holder, "background", View.class);
        final View playerBg = bgView;
        player.post(new Runnable() {
            @Override
            public void run() {
                applyMediaPlayerGlassPass(player, playerBg);
            }
        });
        player.postDelayed(new Runnable() {
            @Override
            public void run() {
                applyMediaPlayerGlassPass(player, playerBg);
            }
        }, 140L);
    }

    private void hookAospNotifications(ClassLoader cl) {
        try {
            Class<?> notifBg = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.notification.row.NotificationBackgroundView", cl);
            if (notifBg == null) {
                ElKingDiagLogger.logHookResult("AospNotifications", false, "NotificationBackgroundView no encontrada");
                return;
            }
            XC_MethodHook notifHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    int[] st = notifDrawState.get();
                    if (st == null) return;
                    if (st[0] == 0) {
                        st[1] = 0;
                        try {
                            reloadPrefs(false);
                            if (param.thisObject instanceof View) {
                                int targetAlpha = (enabled && notifGlass) ? computeNotificationAlpha() : 255;
                                setIntField(param.thisObject, "mDrawableAlpha", targetAlpha);
                                Drawable bg = getFieldTyped(param.thisObject, "mBackground", Drawable.class);
                                if (bg != null) {
                                    bg.mutate().setAlpha(targetAlpha);
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                    st[0]++;
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    int[] st = notifDrawState.get();
                    if (st == null) return;
                    try {
                        // Si draw(Canvas) llama internamente a onDraw(Canvas), solo dibuja una vez por fotograma.
                        if (st[1] == 0 && enabled && notifGlass
                                && param.thisObject instanceof View
                                && param.args != null && param.args.length > 0
                                && param.args[0] instanceof Canvas) {
                            st[1] = 1;
                            drawNotificationGlass((View) param.thisObject, (Canvas) param.args[0]);
                        }
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("aosp_notif_draw", "NotificationBackgroundView", t);
                    } finally {
                        st[0] = Math.max(0, st[0] - 1);
                        if (st[0] == 0) {
                            st[1] = 0;
                        }
                    }
                }
            };
            // API 33-35 AOSP usa onDraw(Canvas) -> draw(Canvas, Drawable); hookeamos onDraw y draw(Canvas) con guarda
            int hooked = 0;
            try {
                XposedBridge.hookAllMethods(notifBg, "onDraw", notifHook);
                hooked++;
            } catch (Throwable ignored) {}
            try {
                for (Method m : notifBg.getDeclaredMethods()) {
                    if ("draw".equals(m.getName()) && m.getParameterTypes().length == 1
                            && Canvas.class.isAssignableFrom(m.getParameterTypes()[0])) {
                        XposedBridge.hookMethod(m, notifHook);
                        hooked++;
                    }
                }
            } catch (Throwable ignored) {}
            ElKingDiagLogger.logHookResult("AospNotifications", hooked > 0, notifBg.getName() + " hooks=" + hooked);
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("hook_aosp_notif", "NotificationBackgroundView", t);
        }
    }

    private int computeNotificationAlpha() {
        return clampInt(Math.round((notifOpacityPct / 100f) * 140f), 0, 140);
    }

    private void drawNotificationGlass(View v, Canvas canvas) {
        float density = safeDensity(v);
        if (v.getParent() instanceof View) {
            View parent = (View) v.getParent();
            int ph = parent.getHeight();
            if (ph > 0 && ph < Math.round(46f * density)) {
                return;
            }
        }
        int w = v.getWidth();
        int actualH = getIntField(v, "mActualHeight", v.getHeight());
        int clipTop = getIntField(v, "mClipTopAmount", 0);
        int clipBot = getIntField(v, "mClipBottomAmount", 0);
        if (actualH <= 0) actualH = v.getHeight();
        float bottom = Math.max(clipTop, actualH - clipBot);
        float cardH = bottom - clipTop;
        if (w < 48 || cardH < 36f * density) return;

        float nativeR = 0f;
        float[] radii = getFieldTyped(v, "mCornerRadii", float[].class);
        if (radii != null) {
            for (int i = 0; i < radii.length; i++) {
                if (radii[i] > nativeR) {
                    nativeR = radii[i];
                }
            }
        }
        if (nativeR <= 1f) {
            nativeR = resolveNativeCornerRadius(v, density, false);
        }
        float minCurvature = 26f * density;
        float radius = (nativeR > 1f) ? Math.max(nativeR, minCurvature) : 28f * density;
        radius = Math.min(radius, Math.min(w, cardH) * 0.5f);

        RectF rect = scratchRect.get();
        rect.set(0f, clipTop, w, bottom);
        // Placa de opacidad controlada por notif_opacity_pct (funciona con y sin Fondo claro)
        Paint plate = clearNotifPlatePaint.get();
        if (plate != null) {
            float opFrac = notifOpacityPct / 100f;
            int alpha;
            if (clearPanelBg) {
                float blurFrac = clearPanelBlurPct / 100f;
                float dimFrac = clearPanelDimPct / 60f;
                float soften = Math.min(1f, blurFrac * 0.65f + dimFrac * 0.35f);
                alpha = clampInt(Math.round(opFrac * 238f * (1f - soften * 0.18f)), 0, 238);
            } else {
                alpha = clampInt(Math.round(opFrac * 232f), 0, 232);
            }
            if (alpha > 0) {
                int plateColor = (glassStyle == BlurPrefs.STYLE_FROSTED)
                        ? Color.argb(alpha, 236, 244, 252)
                        : Color.argb(alpha, 8, 13, 24);
                plate.setColor(plateColor);
                canvas.drawRoundRect(rect, radius, radius, plate);
            }
        }
        LiquidGlassRenderer.drawNotificationGlassSurface(canvas, rect, radius, currentConfig(density));
    }

    private void styleVolumeDialog(Object volImpl, boolean isTranssionUi, boolean hasTranDepthController) {
        int volSig = blurRadius * 31 + currentConfig(3.0f).signature() ^ (isTranssionUi ? 1 : 0);
        boolean windowAlreadyStyled;
        synchronized (styledVolumeSig) {
            Integer prev = styledVolumeSig.get(volImpl);
            windowAlreadyStyled = (prev != null && prev == volSig);
            if (!windowAlreadyStyled) {
                styledVolumeSig.put(volImpl, volSig);
            }
        }

        // Aplicar flags de Window SOLO una vez por diálogo/configuración (nunca en cada pulsación de volumen)
        // y evitar sobrescribir Window blur si TranDepthController ya gestiona el desenfoque nativo.
        if (!windowAlreadyStyled && !(isTranssionUi && hasTranDepthController)) {
            try {
                setBoolField(volImpl, "mUseBackgroundBlur", true);
            } catch (Throwable ignored) {}

            Window w = getFieldTyped(volImpl, "mWindow", Window.class);
            if (w != null && Build.VERSION.SDK_INT >= 31) {
                try {
                    ApiCompat.applyWindowBlur(w, blurRadius, 0f, true, false);
                } catch (Throwable t) {
                    ElKingDiagLogger.logFailureOnce("vol_window_blur", "VolumeDialog Window blur", t);
                }
            }
        }

        if (isTranssionUi) {
            // En TranSystemUI el slider único usa TrSeekbar; estilizamos el panel extendido
            // y también los botones circulares/píldoras del panel flotante (timbre, ajustes, subtítulos).
            View extendView = getFieldTyped(volImpl, "mExtendView", View.class);
            if (extendView != null) {
                float density = safeDensity(extendView);
                LiquidGlassRenderer.Config cfg = currentConfig(density);
                float cornerPx = 28f * density;
                extendView.setClipToOutline(true);
                applyGlassForeground(extendView, cfg, cornerPx, true);
            }
            for (String btnField : new String[]{
                    "mRinger", "mRingerAndDrawerContainer", "mSettingsView", "mODICaptionsView"}) {
                View bv = getFieldTyped(volImpl, btnField, View.class);
                if (bv != null && bv.isShown() && bv.getWidth() >= 16 && bv.getHeight() >= 16) {
                    float density = safeDensity(bv);
                    if (!Boolean.TRUE.equals(bv.getTag(TAG_VOL_BG_FADED))) {
                        bv.setTag(TAG_VOL_BG_FADED, Boolean.TRUE);
                        try {
                            Drawable bg = bv.getBackground();
                            if (bg != null) {
                                bg.mutate().setAlpha(128);
                            }
                        } catch (Throwable ignored) {}
                    }
                    LiquidGlassRenderer.Config cfg = currentConfig(density);
                    float br = resolveNativeCornerRadius(bv, density, true);
                    applyGlassForeground(bv, cfg, br, true);
                }
            }
            return;
        }

        View rowsContainer = getFieldTyped(volImpl, "mDialogRowsViewContainer", View.class);
        View rowsView = getFieldTyped(volImpl, "mDialogRowsView", View.class);
        View dialogView = getFieldTyped(volImpl, "mDialogView", View.class);
        View target = (rowsContainer != null) ? rowsContainer : (rowsView != null ? rowsView : dialogView);
        if (target != null) {
            if (!Boolean.TRUE.equals(target.getTag(TAG_VOL_BG_FADED))) {
                target.setTag(TAG_VOL_BG_FADED, Boolean.TRUE);
                try {
                    Drawable bg = target.getBackground();
                    if (bg != null) {
                        bg.mutate().setAlpha(140);
                    }
                } catch (Throwable ignored) {}
            }
            float density = safeDensity(target);
            LiquidGlassRenderer.Config cfg = currentConfig(density);
            target.setClipToOutline(true);
            applyGlassForeground(target, cfg, -1f, true);
        } else {
            Window w = getFieldTyped(volImpl, "mWindow", Window.class);
            if (w != null && w.getDecorView() instanceof ViewGroup) {
                applyVolumeTreeFallback((ViewGroup) w.getDecorView(), 0);
            }
        }
    }

    private void applyVolumeTreeFallback(View v, int depth) {
        if (v == null || depth > 5) return;
        String clsName = v.getClass().getName();
        CharSequence cd = v.getContentDescription();
        String cdLow = (cd != null) ? cd.toString().toLowerCase(Locale.US) : "";
        boolean isVolTarget = clsName.contains("VolumeDialog")
                || clsName.contains("DialogRows")
                || cdLow.contains("volume")
                || cdLow.contains("volumen")
                || cdLow.contains("ringer")
                || cdLow.contains("timbre");
        if (isVolTarget && v.getWidth() >= 24 && v.getHeight() >= 24) {
            float density = safeDensity(v);
            v.setClipToOutline(true);
            applyGlassForeground(v, currentConfig(density), -1f, true);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                applyVolumeTreeFallback(vg.getChildAt(i), depth + 1);
            }
        }
    }

    private float resolveNativeCornerRadius(View v, float density, boolean forcePillFallback) {
        if (v == null) return 24f * density;
        int w = v.getWidth();
        int h = v.getHeight();
        float minDim = Math.max(1f, Math.min(w, h));
        float maxR = minDim * 0.5f;

        float detected = extractDrawableCornerRadius(v.getBackground(), w, h, 0);
        if (detected <= 1f && Build.VERSION.SDK_INT >= 24) {
            try {
                ViewOutlineProvider op = v.getOutlineProvider();
                Outline out = scratchOutline.get();
                if (op != null && out != null && w > 0 && h > 0) {
                    out.setEmpty();
                    op.getOutline(v, out);
                    float or = out.getRadius();
                    if (or > 1f) {
                        detected = or;
                    }
                }
            } catch (Throwable ignored) {}
        }

        if (detected > 1f) {
            if (detected >= minDim * 0.40f) return maxR;
            return Math.min(detected, maxR);
        }
        if (forcePillFallback && w > 0 && h > 0) {
            return maxR;
        }
        return LiquidGlassRenderer.resolveCornerRadius(w, h, density, -1f);
    }

    private static float extractDrawableCornerRadius(Drawable d, int w, int h, int depth) {
        if (d == null || depth > 5) return -1f;
        try {
            if (d instanceof GradientDrawable) {
                GradientDrawable gd = (GradientDrawable) d;
                if (Build.VERSION.SDK_INT >= 24) {
                    float[] radii = gd.getCornerRadii();
                    if (radii != null) {
                        float max = 0f;
                        for (float f : radii) {
                            if (f > max) max = f;
                        }
                        if (max > 1f) return max;
                    }
                    float r = gd.getCornerRadius();
                    if (r > 1f) return r;
                }
                int minDim = Math.min(w, h);
                if (minDim > 0 && gd.getShape() == GradientDrawable.OVAL) {
                    return minDim * 0.5f;
                }
                return -1f;
            }
            if (Build.VERSION.SDK_INT >= 23 && d instanceof DrawableWrapper) {
                return extractDrawableCornerRadius(((DrawableWrapper) d).getDrawable(), w, h, depth + 1);
            }
            if (d instanceof InsetDrawable && Build.VERSION.SDK_INT >= 19) {
                return extractDrawableCornerRadius(((InsetDrawable) d).getDrawable(), w, h, depth + 1);
            }
            if (d instanceof LayerDrawable) {
                LayerDrawable ld = (LayerDrawable) d;
                int n = ld.getNumberOfLayers();
                float best = -1f;
                for (int i = 0; i < n; i++) {
                    float r = extractDrawableCornerRadius(ld.getDrawable(i), w, h, depth + 1);
                    if (r > best) best = r;
                }
                return best;
            }
        } catch (Throwable ignored) {}
        return -1f;
    }

    private static void applyGlassForeground(View v, LiquidGlassRenderer.Config cfg,
                                             float cornerOverridePx, boolean drawBodyFill) {
        if (v == null || Build.VERSION.SDK_INT < 23 || cfg == null) return;
        int w = v.getWidth();
        int h = v.getHeight();
        int key = (w * 10007) ^ (h * 31) ^ cfg.signature() ^ (drawBodyFill ? 1 : 0)
                ^ Float.floatToIntBits(cornerOverridePx);
        Object oldKey = v.getTag(TAG_GLASS_KEY);
        if (v.getForeground() instanceof LiquidGlassRenderer.LiquidGlassOverlayDrawable
                && oldKey instanceof Integer && ((Integer) oldKey) == key) {
            return;
        }
        v.setForeground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(cfg, cornerOverridePx, drawBodyFill));
        v.setTag(TAG_GLASS_KEY, key);
    }

    private static void clearGlassForeground(View v) {
        if (v == null || Build.VERSION.SDK_INT < 23) return;
        if (v.getForeground() instanceof LiquidGlassRenderer.LiquidGlassOverlayDrawable) {
            v.setForeground(null);
            v.setTag(TAG_GLASS_KEY, null);
        }
    }

    private static float safeDensity(View v) {
        try {
            if (v != null && v.getResources() != null) {
                return v.getResources().getDisplayMetrics().density;
            }
            return Resources.getSystem().getDisplayMetrics().density;
        } catch (Throwable ignored) {
            return 3.0f;
        }
    }

    private Field findField(Class<?> cls, String name) {
        String key = cls.getName() + "#" + name;
        Field cached = fieldCache.get(key);
        if (cached != null) return cached;
        Class<?> c = cls;
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                fieldCache.put(key, f);
                return f;
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    private <T> T getFieldTyped(Object host, String name, Class<T> type) {
        try {
            Field f = findField(host.getClass(), name);
            if (f == null) return null;
            Object v = f.get(host);
            return type.isInstance(v) ? type.cast(v) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private int getIntField(Object host, String name, int defVal) {
        try {
            Field f = findField(host.getClass(), name);
            return (f != null) ? f.getInt(host) : defVal;
        } catch (Throwable ignored) {
            return defVal;
        }
    }

    private float getFloatField(Object host, String name, float defVal) {
        try {
            Field f = findField(host.getClass(), name);
            return (f != null) ? f.getFloat(host) : defVal;
        } catch (Throwable ignored) {
            return defVal;
        }
    }

    private boolean getBoolField(Object host, String name, boolean defVal) {
        try {
            Field f = findField(host.getClass(), name);
            return (f != null) ? f.getBoolean(host) : defVal;
        } catch (Throwable ignored) {
            return defVal;
        }
    }

    private void setIntField(Object host, String name, int val) {
        try {
            Field f = findField(host.getClass(), name);
            if (f != null) f.setInt(host, val);
        } catch (Throwable ignored) {}
    }

    private void setBoolField(Object host, String name, boolean val) {
        try {
            Field f = findField(host.getClass(), name);
            if (f != null) f.setBoolean(host, val);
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
                        Activity owner = resolveOwnerActivity(dialog);
                        if (isMediaOrEditorDialog(owner, dialog)) return;
                        Window window = dialog.getWindow();
                        if (window != null) {
                            ApiCompat.applyWindowBlur(
                                    window,
                                    blurRadius,
                                    effectiveDimAmount(),
                                    windowBgBlur,
                                    glassTint);
                        }

                        if (renderEffectBlur) {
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

    private boolean isMediaOrEditorDialog(Activity owner, Dialog dialog) {
        if (matchesMediaEditorName(owner != null ? owner.getClass().getName() : null)) return true;
        Activity top = topActivityRef.get();
        if (matchesMediaEditorName(top != null ? top.getClass().getName() : null)) return true;
        if (dialog != null) {
            if (matchesMediaEditorName(dialog.getClass().getName())) return true;
            Window w = dialog.getWindow();
            if (w != null && w.getAttributes() != null) {
                WindowManager.LayoutParams lp = w.getAttributes();
                boolean fullscreenBox = (lp.width == ViewGroup.LayoutParams.MATCH_PARENT
                        && lp.height == ViewGroup.LayoutParams.MATCH_PARENT);
                boolean flagFullscreen = (lp.flags & WindowManager.LayoutParams.FLAG_FULLSCREEN) != 0;
                boolean noDimOverlay = ((lp.flags & WindowManager.LayoutParams.FLAG_DIM_BEHIND) == 0)
                        && lp.dimAmount <= 0.01f;
                if (fullscreenBox || flagFullscreen || noDimOverlay) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesMediaEditorName(String clsName) {
        if (clsName == null || clsName.isEmpty()) return false;
        String low = clsName.toLowerCase(Locale.US);
        return low.contains("mediacomposer")
                || low.contains("mediaeditor")
                || low.contains("doodle")
                || low.contains("crop")
                || low.contains("gallery")
                || low.contains("camera")
                || low.contains("photo")
                || low.contains("image")
                || low.contains("video")
                || low.contains("mediaview")
                || low.contains("status")
                || low.contains("sticker")
                || low.contains("draw")
                || low.contains("pen")
                || low.contains("filter")
                || low.contains("preview")
                || low.contains("capture")
                || low.contains("recorder")
                || low.contains("avatar")
                || low.contains("gif")
                || low.contains("picker")
                || low.contains("trim")
                || low.contains("edit");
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
        final float density = safeDensity(decor);
        final float blurDp = Math.max(4f, (blurRadius / Math.max(0.5f, density)) * 0.65f);
        runOnUiOrView(decor, new Runnable() {
            @Override
            public void run() {
                try {
                    if (Build.VERSION.SDK_INT >= 31) {
                        RenderEffect cappedBlur = LiquidGlassMasterShader.buildCappedBlurChain(blurDp, density);
                        if (cappedBlur != null) {
                            ApiCompat.setViewRenderEffect(decor, cappedBlur);
                        }
                    }
                } catch (Throwable t) {
                    ElKingDiagLogger.logFailureOnce("decor_blur_apply", "Decor RenderEffect", t);
                }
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
                    ApiCompat.setViewRenderEffect(decor, null);
                } catch (Throwable t) {
                    ElKingDiagLogger.logFailureOnce("decor_blur_clear", "Decor RenderEffect clear", t);
                }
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

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}

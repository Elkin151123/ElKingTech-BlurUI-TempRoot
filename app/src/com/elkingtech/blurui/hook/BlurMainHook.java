package com.elkingtech.blurui.hook;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.Space;
import com.elkingtech.blurui.BlurPrefs;
import com.elkingtech.blurui.RomDetector;
import com.elkingtech.blurui.glass.LiquidGlassRenderer;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

public class BlurMainHook implements IXposedHookLoadPackage {
    private static final String TAG = "ElKingBlurUI";
    private static final long RELOAD_INTERVAL_MS = 1500L;
    private static final int TAG_GLASS_KEY = 0x7E10B200;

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
    private volatile boolean iosMultiPageCc = true;
    private volatile boolean langEs = true;

    private volatile int glassStyle = BlurPrefs.DEF_GLASS_STYLE;
    private volatile int blurRadius = BlurPrefs.DEF_BLUR_RADIUS;
    private volatile int refractionPct = BlurPrefs.DEF_REFRACTION;
    private volatile int reflectionPct = BlurPrefs.DEF_REFLECTION;
    private volatile int rimPct = BlurPrefs.DEF_RIM;
    private volatile int shadowPct = BlurPrefs.DEF_SHADOW;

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

    private final ThreadLocal<Boolean> inNotifDraw = new ThreadLocal<>();
    private final ThreadLocal<Boolean> inMediaDraw = new ThreadLocal<>();
    private final ThreadLocal<Boolean> inVolumeSeekbarDraw = new ThreadLocal<>();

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

        final ClassLoader cl = lpparam.classLoader;
        final boolean isSystemUi = "com.android.systemui".equals(pkg);
        final boolean hasTranDepthController = isSystemUi && (XposedHelpers.findClassIfExists(
                "com.transsion.systemui.blur.TranDepthController", cl) != null);
        final boolean isTranssionUi = isSystemUi && (hasTranDepthController
                || RomDetector.isTranssionRom()
                || XposedHelpers.findClassIfExists("com.transsion.utils.LiquidGlassShadow", cl) != null
                || XposedHelpers.findClassIfExists("com.transsion.systemui.controlcenter.QCPanelView", cl) != null
                || XposedHelpers.findClassIfExists("com.transsion.systemui.widget.TrSeekbar", cl) != null);

        String loadMsg = "Loaded v2.2.0-beta.2 in " + pkg + " [" + RomDetector.getSummary()
                + ", prefsReady=" + (prefs != null)
                + ", transsion=" + isTranssionUi
                + ", depthCtrl=" + hasTranDepthController + "]";
        Log.i(TAG, loadMsg);
        XposedBridge.log("[" + TAG + "] " + loadMsg);

        // En TranSystemUI nunca sobrescribir BlurUtils / WindowManagerImpl / isHighEndGfx,
        // para preservar intacto el desenfoque nativo de PanelBlurView en Centro de Control.
        if (!isTranssionUi) {
            hookWindowManagerBlur(cl);
            hookCrossWindowListeners(cl);
        }

        if (isSystemUi) {
            hookSystemUiBlur(cl, isTranssionUi);
            hookSystemUiLiquidGlass(cl, isTranssionUi, hasTranDepthController);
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
            iosMultiPageCc = prefs.getBoolean(BlurPrefs.KEY_IOS_MULTIPAGE_CC, true);
            langEs = prefs.getBoolean(BlurPrefs.KEY_LANG_ES,
                    "es".equalsIgnoreCase(Locale.getDefault().getLanguage()));

            glassStyle = clampInt(prefs.getInt(BlurPrefs.KEY_GLASS_STYLE, BlurPrefs.DEF_GLASS_STYLE), 0, 2);
            blurRadius = clampInt(prefs.getInt(BlurPrefs.KEY_BLUR_RADIUS, BlurPrefs.DEF_BLUR_RADIUS), 8, 64);
            refractionPct = clampInt(prefs.getInt(BlurPrefs.KEY_REFRACTION_PCT, BlurPrefs.DEF_REFRACTION), 0, 100);
            reflectionPct = clampInt(prefs.getInt(BlurPrefs.KEY_REFLECTION_PCT, BlurPrefs.DEF_REFLECTION), 0, 150);
            rimPct = clampInt(prefs.getInt(BlurPrefs.KEY_RIM_PCT, BlurPrefs.DEF_RIM), 0, 150);
            shadowPct = clampInt(prefs.getInt(BlurPrefs.KEY_SHADOW_PCT, BlurPrefs.DEF_SHADOW), 0, 150);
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

        LiquidGlassRenderer.Config c = cachedCfg;
        if (c != null && cachedCfgSig == rawSig && Math.abs(cachedCfgDensity - d) < 0.005f) {
            return c;
        }
        c = new LiquidGlassRenderer.Config(
                glassStyle, blurRadius, refractionPct, reflectionPct, rimPct, shadowPct, d);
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

        // En TranSystemUI potenciamos exclusivamente el radio del panel de volumen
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
            }
        } catch (Throwable ignored) {}
    }

    private void hookSystemUiLiquidGlass(ClassLoader cl, boolean isTranssionUi, final boolean hasTranDepthController) {
        // 1. Etiqueta de hilo para distinguir el reproductor multimedia de los tiles
        try {
            Class<?> mediaViewCls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.controls.media.QuickCenterMediaView", cl);
            if (mediaViewCls != null) {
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
            }
        } catch (Throwable ignored) {}

        // 1b. Slider de Volumen flotante y expandido (TrSeekbar.onDraw: sigue 1:1 a EdgeDragHandler sin deformación)
        try {
            Class<?> trSeekCls = XposedHelpers.findClassIfExists(
                    "com.transsion.systemui.widget.TrSeekbar", cl);
            if (trSeekCls != null) {
                XposedBridge.hookAllMethods(trSeekCls, "onDraw", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        inVolumeSeekbarDraw.set(Boolean.TRUE);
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
                                Canvas canvas = (Canvas) param.args[0];
                                int w = sb.getWidth();
                                int h = sb.getHeight();
                                if (w >= 16 && h >= 40) {
                                    float tw = getFloatField(sb, "mCurrentTrackWidth", w);
                                    if (tw < 12f || tw > w) tw = w;
                                    float halfW = tw * 0.5f;
                                    float cx = w * 0.5f;
                                    RectF pill = scratchRect.get();
                                    pill.set(cx - halfW, 0f, cx + halfW, h);
                                    LiquidGlassRenderer.drawGlassSurface(
                                            canvas, pill, halfW, currentConfig(safeDensity(sb)), false);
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
                for (String m : new String[]{"onAttachedToWindow", "onConfigurationChanged"}) {
                    try {
                        XposedBridge.hookAllMethods(seekCls, m, sliderHook);
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}

        // 4. Notificaciones translúcidas Liquid Glass
        if (isTranssionUi) {
            hookTranssionNotifications(cl);
        } else {
            hookAospNotifications(cl);
        }

        // 5. Panel de Volumen Flotante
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
                            if (param.thisObject == null) return;
                            if (enabled && volumeGlass) {
                                styleVolumeDialog(param.thisObject, isTranssionUi, hasTranDepthController);
                            }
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
                XposedBridge.hookAllMethods(qcCls, "onInterceptTouchEvent", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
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

        // 2. Panel expandido de 4 sliders de volumen (TrExtensionVolumeView)
        final int TAG_EXT_VOL_SIG = 0x7E10B202;
        try {
            Class<?> extVolCls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.volume.TrExtensionVolumeView", cl);
            if (extVolCls != null) {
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
            }
        } catch (Throwable ignored) {}
    }

    private void hookSystemUiControllersAndTiles(ClassLoader cl) {
        for (String flashClsName : new String[]{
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
        float radius;
        if (isCircle) {
            radius = Math.min(targetRect.width(), targetRect.height()) * 0.5f;
        } else if (cRadius > 1f) {
            radius = cRadius;
        } else {
            radius = LiquidGlassRenderer.resolveCornerRadius(
                    Math.round(targetRect.width()), Math.round(targetRect.height()), density, -1f);
        }

        LiquidGlassRenderer.drawGlassSurface(canvas, targetRect, radius, currentConfig(density), true);
    }

    private static final int TAG_SEEK_LAYOUT_LISTENER = 0x7E10B201;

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
                continue;
            }
            float density = safeDensity(child);
            LiquidGlassRenderer.Config cfg = currentConfig(density);
            applyGlassForeground(child, cfg, -1f, false);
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
                        if (enabled && notifGlass) {
                            setIntField(param.thisObject, "mDrawableAlpha", computeNotificationAlpha());
                        } else {
                            setIntField(param.thisObject, "mDrawableAlpha", 255);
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
                    } catch (Throwable ignored) {
                    } finally {
                        inNotifDraw.set(Boolean.FALSE);
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private void hookAospNotifications(ClassLoader cl) {
        try {
            Class<?> notifBg = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.notification.row.NotificationBackgroundView", cl);
            if (notifBg == null) return;
            XposedBridge.hookAllMethods(notifBg, "draw", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        reloadPrefs(false);
                        if (!(param.thisObject instanceof View)) return;
                        if (enabled && notifGlass) {
                            setIntField(param.thisObject, "mDrawableAlpha", computeNotificationAlpha());
                        } else {
                            setIntField(param.thisObject, "mDrawableAlpha", 255);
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
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    private int computeNotificationAlpha() {
        int base;
        if (glassStyle == BlurPrefs.STYLE_FROSTED) {
            base = 158;
        } else if (glassStyle == BlurPrefs.STYLE_SMOKED) {
            base = 178;
        } else {
            base = 142;
        }
        int delta = Math.round(((shadowPct - 55) / 100f) * 32f);
        return clampInt(base + delta, 108, 222);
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
        if (w < 48 || (bottom - clipTop) < 36f * density) return;

        float radius = 22f * density;
        float[] radii = getFieldTyped(v, "mCornerRadii", float[].class);
        if (radii != null && radii.length > 0 && radii[0] > 1f) {
            radius = radii[0];
        }
        RectF rect = scratchRect.get();
        rect.set(0f, clipTop, w, bottom);
        LiquidGlassRenderer.drawGlassSurface(canvas, rect, radius, currentConfig(density), true);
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
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                    WindowManager.LayoutParams lp = w.getAttributes();
                    if (lp != null) {
                        lp.setBlurBehindRadius(blurRadius);
                        w.setAttributes(lp);
                    }
                    w.setBackgroundBlurRadius(blurRadius);
                } catch (Throwable ignored) {}
            }
        }

        if (isTranssionUi) {
            // En TranSystemUI el slider único usa TrSeekbar.mLiquidGlassShadow;
            // aplicamos Liquid Glass solo como foreground sobre mExtendView sin reemplazar su fondo nativo.
            View extendView = getFieldTyped(volImpl, "mExtendView", View.class);
            if (extendView != null) {
                float density = safeDensity(extendView);
                LiquidGlassRenderer.Config cfg = currentConfig(density);
                float cornerPx = 28f * density;
                extendView.setClipToOutline(true);
                applyGlassForeground(extendView, cfg, cornerPx, true);
            }
            return;
        }

        View rowsContainer = getFieldTyped(volImpl, "mDialogRowsViewContainer", View.class);
        View rowsView = getFieldTyped(volImpl, "mDialogRowsView", View.class);
        View target = (rowsContainer != null) ? rowsContainer : rowsView;
        if (target != null) {
            float density = safeDensity(target);
            LiquidGlassRenderer.Config cfg = currentConfig(density);
            target.setClipToOutline(true);
            applyGlassForeground(target, cfg, -1f, true);
        }
    }

    private static void applyGlassForeground(View v, LiquidGlassRenderer.Config cfg,
                                             float cornerOverridePx, boolean drawBodyFill) {
        if (v == null || Build.VERSION.SDK_INT < 23 || cfg == null) return;
        int w = v.getWidth();
        int h = v.getHeight();
        int key = (w * 10007) ^ (h * 31) ^ cfg.signature() ^ (drawBodyFill ? 1 : 0);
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
                        Window window = dialog.getWindow();
                        if (window != null) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                            WindowManager.LayoutParams lp = window.getAttributes();
                            if (lp != null) {
                                lp.setBlurBehindRadius(blurRadius);
                                if (glassTint) {
                                    lp.dimAmount = effectiveDimAmount();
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

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}

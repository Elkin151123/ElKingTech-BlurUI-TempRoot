package com.elkingtech.blurui.hook;

import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.ConnectivityManager;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import com.elkingtech.blurui.compat.ApiCompat;
import com.elkingtech.blurui.diag.ElKingDiagLogger;
import com.elkingtech.blurui.glass.LiquidGlassRenderer;
import com.elkingtech.blurui.motion.MotionDirector;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Controlador multi-página estilo iOS para QCPanelView (Controles -> Música -> Modos).
 * Vive 100% en memoria dentro de SystemUI vía LSPosed: sin cambios permanentes al sistema.
 */
public final class IosControlCenterPager {
    public static final int TAG_PAGER_STATE = 0x7E10CC01;
    private static final int TAG_FOOTER_HINT = 0x7E10CC02;

    private IosControlCenterPager() {}

    private static boolean loggedNullReason = false;
    private static final Set<Class<?>> hookedScrollerClasses = new HashSet<>();
    private static WeakReference<PagerState> activePagerRef = new WeakReference<>(null);
    private static volatile WeakReference<Object> flashlightCtrlRef = new WeakReference<>(null);
    private static volatile WeakReference<Object> hotspotCtrlRef = new WeakReference<>(null);
    private static final ConcurrentHashMap<String, WeakReference<Object>> qsTileMap = new ConcurrentHashMap<>();
    private static final Interpolator IOS_EASE = (Build.VERSION.SDK_INT >= 21)
            ? new PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
            : new DecelerateInterpolator();

    public static void registerFlashlightController(Object ctrl) {
        if (ctrl != null) {
            flashlightCtrlRef = new WeakReference<>(ctrl);
        }
    }

    public static void registerHotspotController(Object ctrl) {
        if (ctrl != null) {
            hotspotCtrlRef = new WeakReference<>(ctrl);
        }
    }

    public static void registerQsTile(String spec, Object tile) {
        if (spec == null || spec.isEmpty() || tile == null) return;
        qsTileMap.put(spec.toLowerCase(Locale.ROOT), new WeakReference<>(tile));
    }

    private static Object findQsTile(String... specCandidates) {
        if (specCandidates == null) return null;
        for (String cand : specCandidates) {
            if (cand == null) continue;
            WeakReference<Object> ref = qsTileMap.get(cand.toLowerCase(Locale.ROOT));
            if (ref != null && ref.get() != null) return ref.get();
        }
        for (Map.Entry<String, WeakReference<Object>> e : qsTileMap.entrySet()) {
            Object tile = (e.getValue() != null) ? e.getValue().get() : null;
            if (tile == null) continue;
            String key = e.getKey();
            for (String cand : specCandidates) {
                if (cand != null && !cand.isEmpty() && key.contains(cand.toLowerCase(Locale.ROOT))) {
                    return tile;
                }
            }
        }
        return null;
    }

    private static boolean getQsTileStateActive(String... specCandidates) {
        Object tile = findQsTile(specCandidates);
        if (tile == null) return false;
        try {
            Object stateObj = callNoArg(tile, "getState");
            if (stateObj == null) return false;
            Object stVal = readField(stateObj, "state");
            if (stVal instanceof Number) {
                return ((Number) stVal).intValue() == 2; // Tile.STATE_ACTIVE
            }
            Object boolVal = readField(stateObj, "value");
            if (boolVal instanceof Boolean) {
                return (Boolean) boolVal;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static boolean invokeQsTileClick(String... specCandidates) {
        Object tile = findQsTile(specCandidates);
        if (tile == null) return false;
        for (String methodName : new String[]{"click", "handleClick"}) {
            try {
                Method m1 = findMethodByNameAndArity(tile.getClass(), methodName, 1);
                if (m1 != null) {
                    m1.setAccessible(true);
                    m1.invoke(tile, new Object[]{null});
                    return true;
                }
                Method m0 = findMethodByNameAndArity(tile.getClass(), methodName, 0);
                if (m0 != null) {
                    m0.setAccessible(true);
                    m0.invoke(tile);
                    return true;
                }
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static Object callNoArg(Object host, String name) {
        if (host == null) return null;
        try {
            Method m = findMethodByNameAndArity(host.getClass(), name, 0);
            if (m != null) {
                m.setAccessible(true);
                return m.invoke(host);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean callBoolArg(Object host, String name, boolean arg) {
        if (host == null) return false;
        try {
            Method m = findMethodByNameAndArity(host.getClass(), name, 1);
            if (m != null) {
                Class<?> pt = m.getParameterTypes()[0];
                if (pt == boolean.class || pt == Boolean.class) {
                    m.setAccessible(true);
                    m.invoke(host, arg);
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static Method findMethodByNameAndArity(Class<?> cls, String name, int arity) {
        Class<?> c = cls;
        while (c != null && c != Object.class) {
            for (Method m : c.getDeclaredMethods()) {
                if (name.equals(m.getName()) && m.getParameterTypes().length == arity) {
                    return m;
                }
            }
            c = c.getSuperclass();
        }
        return null;
    }

    public static boolean shouldPreventPanelIntercept(MotionEvent ev) {
        PagerState st = activePagerRef.get();
        if (st == null || !st.active || st.qcPanel == null || !st.qcPanel.isShown() || ev == null) {
            return false;
        }
        // Permite cerrar el panel completo deslizando hacia arriba desde la barra inferior (estilo iPhone).
        int screenH = st.qcPanel.getResources().getDisplayMetrics().heightPixels;
        if (ev.getRawY() > screenH - (64f * st.density)) {
            return false;
        }
        if (st.currentPage > 0) {
            return true;
        }
        // En Controles cerca del final, evita que QCPanelView cierre el panel al deslizar hacia arriba.
        if (st.currentPage == 0 && st.contentScroller != null
                && !st.contentScroller.canScrollVertically(1)
                && ev.getActionMasked() == MotionEvent.ACTION_MOVE
                && (ev.getRawY() - st.downY) < -(18f * st.density)) {
            return true;
        }
        if (st.pageRail != null && st.pageRail.getVisibility() == View.VISIBLE
                && st.pageRail.getWidth() > 0 && st.pageRail.getHeight() > 0) {
            int[] loc = new int[2];
            st.pageRail.getLocationOnScreen(loc);
            float pad = 10f * st.density;
            float rx = ev.getRawX();
            float ry = ev.getRawY();
            if (rx >= loc[0] - pad && rx <= loc[0] + st.pageRail.getWidth() + pad
                    && ry >= loc[1] - pad && ry <= loc[1] + st.pageRail.getHeight() + pad) {
                return true;
            }
        }
        return false;
    }

    private static boolean isScrollerView(View v) {
        if (!(v instanceof ViewGroup)) return false;
        if (v instanceof ScrollView) return true;
        String name = v.getClass().getSimpleName();
        return name.contains("ScrollView");
    }

    public static void attachOrUpdate(FrameLayout qcPanel, LiquidGlassRenderer.Config cfg,
                                      boolean active, boolean isEs) {
        if (qcPanel == null || cfg == null) return;
        ViewGroup scroller = findContentScroller(qcPanel);
        if (scroller == null) return;
        PagerState state = getOrCreateState(qcPanel, scroller, cfg, isEs);
        if (state != null) state.update(cfg, active, isEs);
    }

    public static void attachFromDescendant(View descendant, LiquidGlassRenderer.Config cfg,
                                            boolean active, boolean isEs) {
        if (descendant == null || cfg == null) return;
        try {
            ViewGroup scroller = null;
            ViewParent cur = descendant.getParent();
            int guard = 0;
            StringBuilder chain = (!loggedNullReason) ? new StringBuilder() : null;
            while (cur instanceof View && guard < 16) {
                View cv = (View) cur;
                if (chain != null) {
                    chain.append(cv.getClass().getSimpleName()).append("->");
                }
                if (isScrollerView(cv)) {
                    scroller = (ViewGroup) cv;
                    break;
                }
                cur = cur.getParent();
                guard++;
            }
            if (scroller == null) {
                if (!loggedNullReason) {
                    loggedNullReason = true;
                    XposedBridge.log("[ElKingBlurUI] Pager skip: no ScrollView parent. chain=" + chain);
                }
                return;
            }
            ViewParent p = scroller.getParent();
            FrameLayout panelRoot = null;
            ViewParent walk = p;
            int pGuard = 0;
            while (walk instanceof View && pGuard < 4) {
                if (walk instanceof FrameLayout) {
                    panelRoot = (FrameLayout) walk;
                    if (walk.getClass().getName().contains("QCPanelView")) {
                        break;
                    }
                }
                walk = walk.getParent();
                pGuard++;
            }
            if (panelRoot == null) {
                if (!loggedNullReason) {
                    loggedNullReason = true;
                    String msg = "Pager skip: scroller ancestor not FrameLayout: "
                            + (p != null ? p.getClass().getName() : "null");
                    XposedBridge.log("[ElKingBlurUI] " + msg);
                    ElKingDiagLogger.logHookResult("IosControlCenterPager", false, msg);
                }
                return;
            }
            hookScrollerClassOnce(scroller.getClass());
            PagerState state = getOrCreateState(panelRoot, scroller, cfg, isEs);
            if (state != null) state.update(cfg, active, isEs);
        } catch (Throwable t) {
            XposedBridge.log("[ElKingBlurUI] Pager error: " + Log.getStackTraceString(t));
            ElKingDiagLogger.logFailureOnce("ios_pager_attach", "attachFromDescendant", t);
        }
    }

    private static void hookScrollerClassOnce(Class<?> scrollerCls) {
        if (scrollerCls == null) return;
        synchronized (hookedScrollerClasses) {
            if (!hookedScrollerClasses.add(scrollerCls)) return;
        }
        try {
            XposedBridge.hookAllMethods(scrollerCls, "dispatchTouchEvent", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (!(param.thisObject instanceof ViewGroup)) return;
                        ViewGroup sv = (ViewGroup) param.thisObject;
                        if (!(sv.getParent() instanceof View)) return;
                        if (((View) sv.getParent()).getTag(TAG_PAGER_STATE) == null) return;
                        if (param.args != null && param.args.length > 0 && param.args[0] instanceof MotionEvent) {
                            handleScrollerTouch(sv, (MotionEvent) param.args[0]);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    public static void handleScrollerTouch(ViewGroup scroller, MotionEvent ev) {
        if (scroller == null || ev == null) return;
        ViewParent p = scroller.getParent();
        if (!(p instanceof View)) return;
        Object tag = ((View) p).getTag(TAG_PAGER_STATE);
        if (tag instanceof PagerState) {
            ((PagerState) tag).onDispatchTouch(ev);
        }
    }

    public static void onVisibilityChanged(View qcPanel, int visibility) {
        if (qcPanel == null) return;
        Object tag = qcPanel.getTag(TAG_PAGER_STATE);
        if (!(tag instanceof PagerState)) return;
        PagerState state = (PagerState) tag;
        if (visibility == View.VISIBLE) {
            state.refreshCurrentPage();
        } else {
            state.switchToPage(0, false);
            if (state.contentScroller != null) {
                state.contentScroller.scrollTo(0, 0);
            }
        }
    }

    public static void handleDispatchTouch(View qcPanel, MotionEvent ev) {
        if (qcPanel == null || ev == null) return;
        Object tag = qcPanel.getTag(TAG_PAGER_STATE);
        PagerState st = (tag instanceof PagerState) ? (PagerState) tag : activePagerRef.get();
        if (st != null && st.qcPanel != null && st.qcPanel.isShown()) {
            st.onDispatchTouch(ev);
        }
    }

    /**
     * Sincroniza la opacidad/escala del paginador con la fracción real de apertura
     * de ControlCenterController (0f cerrado -> 1f abierto), sin bloquear el gesto.
     */
    public static void onExpansionFraction(float fraction) {
        PagerState state = activePagerRef.get();
        if (state == null) return;
        float f = Math.max(0f, Math.min(1f, fraction));
        if (f <= 0.01f) {
            CcBackdropProvider.invalidateCache();
            if (state.pageRail != null) {
                state.pageRail.setAlpha(0f);
                state.pageRail.setTranslationX(state.dp(10));
            }
            if (state.currentPage != 0) {
                state.switchToPage(0, false);
            }
            return;
        }
        if (state.pageRail != null && state.active) {
            float eased = Math.max(0f, Math.min(1f, (f - 0.15f) / 0.85f));
            state.pageRail.setAlpha(eased);
            state.pageRail.setTranslationX((1f - eased) * state.dp(10));
        }
        // Si el usuario está en páginas Música/Modos, acoplar su escala suavemente al cierre.
        if (state.currentPage == 1 && state.musicPage != null) {
            float s = 0.94f + 0.06f * f;
            state.musicPage.setAlpha(f);
            state.musicPage.setScaleX(s);
            state.musicPage.setScaleY(s);
        } else if (state.currentPage == 2 && state.modesPage != null) {
            float s = 0.94f + 0.06f * f;
            state.modesPage.setAlpha(f);
            state.modesPage.setScaleX(s);
            state.modesPage.setScaleY(s);
        }
    }

    private static PagerState getOrCreateState(FrameLayout panelRoot, ViewGroup scroller,
                                             LiquidGlassRenderer.Config cfg, boolean isEs) {
        Object tag = panelRoot.getTag(TAG_PAGER_STATE);
        if (tag instanceof PagerState) {
            PagerState existing = (PagerState) tag;
            activePagerRef = new WeakReference<>(existing);
            return existing;
        }
        PagerState st = new PagerState(panelRoot, scroller, cfg, isEs);
        panelRoot.setTag(TAG_PAGER_STATE, st);
        activePagerRef = new WeakReference<>(st);
        String msg = "Attached IosControlCenterPager to " + panelRoot.getClass().getName()
                + " (scroller=" + scroller.getClass().getSimpleName() + ")";
        Log.i("ElKingBlurUI", msg);
        XposedBridge.log("[ElKingBlurUI] " + msg);
        return st;
    }

    private static ViewGroup findContentScroller(ViewGroup root) {
        Context ctx = root.getContext();
        int id = ctx.getResources().getIdentifier("content_scroller", "id", ctx.getPackageName());
        if (id != 0) {
            View v = root.findViewById(id);
            if (v instanceof ViewGroup) return (ViewGroup) v;
        }
        return findFirstScrollView(root);
    }

    private static ViewGroup findFirstScrollView(ViewGroup vg) {
        for (int i = 0; i < vg.getChildCount(); i++) {
            View c = vg.getChildAt(i);
            if (isScrollerView(c)) return (ViewGroup) c;
            if (c instanceof ViewGroup) {
                ViewGroup nested = findFirstScrollView((ViewGroup) c);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static final class PagerState {
        final FrameLayout qcPanel;
        final ViewGroup contentScroller;
        final Context ctx;
        final float density;

        LiquidGlassRenderer.Config cfg;
        boolean active = true;
        boolean isEs = true;
        int currentPage = 0;
        int lastSig = Integer.MIN_VALUE;
        boolean lastActive = false;
        boolean lastEs = false;
        boolean initializedState = false;

        // UI páginas 1 y 2 + barra lateral
        LinearLayout musicPage;
        LinearLayout modesPage;
        LinearLayout pageRail;
        final TextView[] railIcons = new TextView[3];

        // Elementos página Música (iOS 26 Liquid Glass)
        LinearLayout musicCard;
        ImageView albumArtView;
        TextView trackTitleTv;
        TextView trackArtistTv;
        CleanTrackBar progressBarView;
        TextView trackElapsedTv;
        TextView trackRemainingTv;
        ImageView prevBtn;
        ImageView playPauseBtn;
        ImageView nextBtn;
        CleanTrackBar mediaVolBar;
        TextView audioOutputPill;
        TextView musicExternalPill;
        String activeMediaPkg = null;

        // Elementos página Modos
        TextView connTitleTv;
        TextView focusTitleTv;
        TextView modesNavHint;
        final List<ModeTileHolder> modeTiles = new ArrayList<>();
        volatile boolean realTorchOn = false;
        boolean torchCallbackRegistered = false;
        String rearFlashCamId = null;

        // Animación y gestos
        int animSeq = 0;
        float downX;
        float downY;
        boolean trackingSwipe;
        boolean startedInSeek;

        PagerState(FrameLayout qcPanel, ViewGroup scroller, LiquidGlassRenderer.Config cfg, boolean isEs) {
            this.qcPanel = qcPanel;
            this.contentScroller = scroller;
            this.ctx = qcPanel.getContext();
            this.density = Math.max(2.0f, ctx.getResources().getDisplayMetrics().density);
            this.cfg = cfg;
            this.isEs = isEs;
            CcBackdropProvider.ensureLifecycleReceiver(ctx);
            initTorchMonitor();
            buildOverlayViews();
            installVisibilityWatcher();
        }

        private void initTorchMonitor() {
            try {
                final CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
                if (cm == null) return;
                String fallbackId = null;
                for (String id : cm.getCameraIdList()) {
                    CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                    Boolean hasFlash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (!Boolean.TRUE.equals(hasFlash)) continue;
                    if (fallbackId == null) fallbackId = id;
                    Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                    if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                        rearFlashCamId = id;
                        break;
                    }
                }
                if (rearFlashCamId == null) rearFlashCamId = fallbackId;
                if (Build.VERSION.SDK_INT >= 23 && rearFlashCamId != null) {
                    cm.registerTorchCallback(new CameraManager.TorchCallback() {
                        @Override
                        public void onTorchModeChanged(String cameraId, boolean enabled) {
                            if (rearFlashCamId.equals(cameraId)) {
                                realTorchOn = enabled;
                                torchCallbackRegistered = true;
                                qcPanel.post(new Runnable() {
                                    @Override public void run() {
                                        if (currentPage == 2) refreshModesState();
                                    }
                                });
                            }
                        }

                        @Override
                        public void onTorchModeUnavailable(String cameraId) {
                            if (rearFlashCamId.equals(cameraId)) {
                                realTorchOn = false;
                            }
                        }
                    }, new Handler(Looper.getMainLooper()));
                    torchCallbackRegistered = true;
                }
            } catch (Throwable ignored) {}
        }

        private boolean wasShown = false;

        private void installVisibilityWatcher() {
            try {
                qcPanel.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        boolean shown = qcPanel.isShown();
                        if (shown && !wasShown) {
                            wasShown = true;
                            refreshCurrentPage();
                        } else if (!shown && wasShown) {
                            wasShown = false;
                            if (currentPage != 0) {
                                switchToPage(0, false);
                            }
                            if (contentScroller != null) {
                                contentScroller.scrollTo(0, 0);
                            }
                        }
                    }
                });
            } catch (Throwable ignored) {}
        }

        private final class SwipeablePageLayout extends LinearLayout {
            private float pageDownY;
            private float pageDownX;
            private boolean dragging;

            SwipeablePageLayout(Context context) {
                super(context);
            }

            private void disallowParentIntercept(boolean disallow) {
                ViewParent p = getParent();
                while (p != null) {
                    try {
                        p.requestDisallowInterceptTouchEvent(disallow);
                    } catch (Throwable ignored) {}
                    if (p == qcPanel.getParent()) break;
                    p = p.getParent();
                }
            }

            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                if (active && currentPage > 0 && ev != null) {
                    int a = ev.getActionMasked();
                    int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
                    boolean inBottomHomeBar = (ev.getRawY() > screenH - dp(64));
                    if (a == MotionEvent.ACTION_DOWN) {
                        disallowParentIntercept(!inBottomHomeBar);
                    } else if (a == MotionEvent.ACTION_MOVE && !inBottomHomeBar) {
                        disallowParentIntercept(true);
                    } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                        disallowParentIntercept(false);
                    }
                }
                return super.dispatchTouchEvent(ev);
            }

            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (!active || IosExpandedControlOverlay.isShowing()) return false;
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    pageDownX = ev.getRawX();
                    pageDownY = ev.getRawY();
                    dragging = false;
                    if (isPointInsideSlider(this, pageDownX, pageDownY)) {
                        return false;
                    }
                } else if (a == MotionEvent.ACTION_MOVE) {
                    if (!isPointInsideSlider(this, pageDownX, pageDownY)) {
                        float dy = ev.getRawY() - pageDownY;
                        float dx = ev.getRawX() - pageDownX;
                        if (Math.abs(dy) > dp(18) && Math.abs(dy) > Math.abs(dx) * 1.15f) {
                            dragging = true;
                            disallowParentIntercept(true);
                            return true;
                        }
                    }
                }
                return super.onInterceptTouchEvent(ev);
            }

            @Override
            public boolean onTouchEvent(MotionEvent ev) {
                if (!active) return super.onTouchEvent(ev);
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    pageDownX = ev.getRawX();
                    pageDownY = ev.getRawY();
                    dragging = false;
                    return true;
                } else if (a == MotionEvent.ACTION_MOVE) {
                    float dy = ev.getRawY() - pageDownY;
                    float dx = ev.getRawX() - pageDownX;
                    if (!dragging && !isPointInsideSlider(this, pageDownX, pageDownY)
                            && Math.abs(dy) > dp(18) && Math.abs(dy) > Math.abs(dx) * 1.15f) {
                        dragging = true;
                        disallowParentIntercept(true);
                    }
                    if (dragging) {
                        boolean canGoUp = (currentPage == 1 || currentPage == 2) && dy > 0;
                        boolean canGoDown = (currentPage == 1) && dy < 0;
                        float damped = (canGoUp || canGoDown) ? (dy * 0.45f) : (dy * 0.14f);
                        setTranslationY(damped);
                        float sc = 1.0f - Math.min(0.05f, Math.abs(damped) / Math.max(1f, dp(900)));
                        setScaleX(sc);
                        setScaleY(sc);
                    }
                    return true;
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    disallowParentIntercept(false);
                    float dy = ev.getRawY() - pageDownY;
                    float dx = ev.getRawX() - pageDownX;
                    boolean wasDragging = dragging;
                    dragging = false;
                    if (wasDragging && a == MotionEvent.ACTION_UP
                            && Math.abs(dy) >= dp(42) && Math.abs(dy) > Math.abs(dx) * 1.15f) {
                        if (currentPage == 1) {
                            if (dy < 0) {
                                switchToPage(2, true);
                                return true;
                            } else {
                                switchToPage(0, true);
                                return true;
                            }
                        } else if (currentPage == 2 && dy > 0) {
                            switchToPage(1, true);
                            return true;
                        }
                    }
                    animate().translationY(0f).scaleX(1f).scaleY(1f)
                            .setDuration(220L).setInterpolator(IOS_EASE).start();
                    return true;
                }
                return dragging || super.onTouchEvent(ev);
            }
        }

        private int dp(int v) {
            return Math.round(v * density);
        }

        private String t(String es, String en) {
            return isEs ? es : en;
        }

        private void buildOverlayViews() {
            // Página 1: Música en pantalla completa (fondo 100% transparente)
            musicPage = new SwipeablePageLayout(ctx);
            musicPage.setOrientation(LinearLayout.VERTICAL);
            musicPage.setGravity(Gravity.CENTER);
            musicPage.setBackgroundColor(Color.TRANSPARENT);
            musicPage.setVisibility(View.GONE);
            musicPage.setAlpha(0f);

            FrameLayout.LayoutParams mpLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            mpLp.setMargins(dp(18), dp(82), dp(36), dp(26));
            qcPanel.addView(musicPage, mpLp);

            // Tarjeta principal en cristal líquido puro (radio concéntrico 32dp, padding 16dp -> 16dp)
            musicCard = new LinearLayout(ctx);
            musicCard.setOrientation(LinearLayout.VERTICAL);
            musicCard.setGravity(Gravity.CENTER_HORIZONTAL);
            musicCard.setPadding(dp(16), dp(16), dp(16), dp(16));
            musicCard.setClipToOutline(true);
            musicPage.addView(musicCard, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            albumArtView = new ImageView(ctx);
            albumArtView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (Build.VERSION.SDK_INT >= 21) {
                albumArtView.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16));
                    }
                });
                albumArtView.setClipToOutline(true);
            }
            LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(196));
            artLp.bottomMargin = dp(14);
            musicCard.addView(albumArtView, artLp);

            trackTitleTv = new TextView(ctx);
            trackTitleTv.setTextColor(Color.WHITE);
            trackTitleTv.setTextSize(18f);
            trackTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
            trackTitleTv.setGravity(Gravity.START);
            trackTitleTv.setSingleLine(true);
            trackTitleTv.setEllipsize(TextUtils.TruncateAt.END);
            musicCard.addView(trackTitleTv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            trackArtistTv = new TextView(ctx);
            trackArtistTv.setTextColor(0xB3FFFFFF);
            trackArtistTv.setTextSize(14f);
            trackArtistTv.setGravity(Gravity.START);
            trackArtistTv.setSingleLine(true);
            trackArtistTv.setEllipsize(TextUtils.TruncateAt.END);
            trackArtistTv.setPadding(0, dp(2), 0, dp(12));
            musicCard.addView(trackArtistTv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // Barra de progreso nativa limpia (4dp) + tiempos 11sp blanco 65%
            progressBarView = new CleanTrackBar(ctx, false, null);
            musicCard.addView(progressBarView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(12)));

            LinearLayout timeRow = new LinearLayout(ctx);
            timeRow.setOrientation(LinearLayout.HORIZONTAL);
            timeRow.setPadding(0, dp(2), 0, dp(10));
            musicCard.addView(timeRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            trackElapsedTv = new TextView(ctx);
            trackElapsedTv.setTextColor(0xA6FFFFFF);
            trackElapsedTv.setTextSize(11f);
            trackElapsedTv.setText("0:00");
            timeRow.addView(trackElapsedTv, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            trackRemainingTv = new TextView(ctx);
            trackRemainingTv.setTextColor(0xA6FFFFFF);
            trackRemainingTv.setTextSize(11f);
            trackRemainingTv.setGravity(Gravity.END);
            trackRemainingTv.setText("-0:00");
            timeRow.addView(trackRemainingTv, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            // Controles de reproducción limpios sin marco circular (escala resorte 0.88 -> 1.0)
            LinearLayout ctrlRow = new LinearLayout(ctx);
            ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
            ctrlRow.setGravity(Gravity.CENTER);
            musicCard.addView(ctrlRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            prevBtn = makeTransportButton(VectorIconDrawable.ICON_PREV, new View.OnClickListener() {
                @Override public void onClick(View v) { sendMediaCommand(0); }
            });
            playPauseBtn = makeTransportButton(VectorIconDrawable.ICON_PLAY, new View.OnClickListener() {
                @Override public void onClick(View v) { sendMediaCommand(1); }
            });
            nextBtn = makeTransportButton(VectorIconDrawable.ICON_NEXT, new View.OnClickListener() {
                @Override public void onClick(View v) { sendMediaCommand(2); }
            });

            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(44), dp(44));
            pLp.rightMargin = dp(24);
            ctrlRow.addView(prevBtn, pLp);

            LinearLayout.LayoutParams ppLp = new LinearLayout.LayoutParams(dp(56), dp(56));
            ppLp.rightMargin = dp(24);
            ctrlRow.addView(playPauseBtn, ppLp);

            ctrlRow.addView(nextBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));

            // Slider de volumen integrado minimalista con iconos vectoriales blancos puros
            LinearLayout volRow = new LinearLayout(ctx);
            volRow.setOrientation(LinearLayout.HORIZONTAL);
            volRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams vrLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vrLp.topMargin = dp(12);
            musicCard.addView(volRow, vrLp);

            ImageView spkMin = new ImageView(ctx);
            spkMin.setImageDrawable(new VectorIconDrawable(VectorIconDrawable.ICON_VOL_LOW, 0xB3FFFFFF));
            volRow.addView(spkMin, new LinearLayout.LayoutParams(dp(18), dp(18)));

            mediaVolBar = new CleanTrackBar(ctx, true, new CleanTrackBar.OnFractionChangeListener() {
                @Override
                public void onFractionChanged(float fraction, boolean fromUser) {
                    if (!fromUser) return;
                    try {
                        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                        if (am != null) {
                            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                            int target = Math.max(0, Math.min(max, Math.round(fraction * max)));
                            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
                        }
                    } catch (Throwable ignored) {}
                }
            });
            LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(0, dp(22), 1f);
            sbLp.leftMargin = dp(10);
            sbLp.rightMargin = dp(10);
            volRow.addView(mediaVolBar, sbLp);

            ImageView spkMax = new ImageView(ctx);
            spkMax.setImageDrawable(new VectorIconDrawable(VectorIconDrawable.ICON_VOL_HIGH, 0xB3FFFFFF));
            volRow.addView(spkMax, new LinearLayout.LayoutParams(dp(20), dp(20)));

            // Píldora de salida de audio interna con icono vectorial limpio (sin emoji)
            audioOutputPill = new TextView(ctx);
            audioOutputPill.setTextColor(0xE6FFFFFF);
            audioOutputPill.setTextSize(12f);
            audioOutputPill.setTypeface(Typeface.DEFAULT_BOLD);
            audioOutputPill.setGravity(Gravity.CENTER_VERTICAL);
            audioOutputPill.setSingleLine(true);
            audioOutputPill.setEllipsize(TextUtils.TruncateAt.END);
            audioOutputPill.setPadding(dp(14), dp(7), dp(14), dp(7));
            VectorIconDrawable outIcon = new VectorIconDrawable(VectorIconDrawable.ICON_AUDIO_OUTPUT, 0xE6FFFFFF);
            outIcon.setBounds(0, 0, dp(15), dp(15));
            audioOutputPill.setCompoundDrawables(outIcon, null, null, null);
            audioOutputPill.setCompoundDrawablePadding(dp(7));
            GradientDrawable outBg = new GradientDrawable();
            outBg.setColor(0x1EFFFFFF);
            outBg.setCornerRadius(dp(16));
            outBg.setStroke(dp(1), 0x26FFFFFF);
            audioOutputPill.setBackground(outBg);
            MotionDirector.attachMicroTap(audioOutputPill, 0.94f);
            audioOutputPill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openAudioOutputPicker(); }
            });
            LinearLayout.LayoutParams aoLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            aoLp.topMargin = dp(10);
            musicCard.addView(audioOutputPill, aoLp);

            // Cápsula flotante externa inferior (acceso rápido a app de música / dispositivos)
            musicExternalPill = new TextView(ctx);
            musicExternalPill.setTextColor(Color.WHITE);
            musicExternalPill.setTextSize(12.5f);
            musicExternalPill.setTypeface(Typeface.DEFAULT_BOLD);
            musicExternalPill.setGravity(Gravity.CENTER);
            musicExternalPill.setSingleLine(true);
            musicExternalPill.setEllipsize(TextUtils.TruncateAt.END);
            musicExternalPill.setPadding(dp(18), dp(10), dp(18), dp(10));
            musicExternalPill.setClipToOutline(true);
            MotionDirector.attachMicroTap(musicExternalPill, 0.94f);
            musicExternalPill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openActiveMediaAppOrDevices(); }
            });
            LinearLayout.LayoutParams mnhLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mnhLp.topMargin = dp(12);
            musicPage.addView(musicExternalPill, mnhLp);

            // Página 2: Modos y Conectividad iOS (fondo 100% transparente)
            modesPage = new SwipeablePageLayout(ctx);
            modesPage.setOrientation(LinearLayout.VERTICAL);
            modesPage.setGravity(Gravity.CENTER_VERTICAL);
            modesPage.setBackgroundColor(Color.TRANSPARENT);
            modesPage.setVisibility(View.GONE);
            modesPage.setAlpha(0f);

            FrameLayout.LayoutParams modLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            modLp.setMargins(dp(18), dp(98), dp(42), dp(34));
            qcPanel.addView(modesPage, modLp);

            connTitleTv = new TextView(ctx);
            connTitleTv.setTextColor(0xFF00E5FF);
            connTitleTv.setTextSize(11.5f);
            connTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
            connTitleTv.setPadding(dp(4), 0, 0, dp(8));
            modesPage.addView(connTitleTv);

            LinearLayout grid1 = new LinearLayout(ctx);
            grid1.setOrientation(LinearLayout.HORIZONTAL);
            modesPage.addView(grid1, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addModeTile(grid1, "wifi", VectorIconDrawable.ICON_WIFI, false);
            addModeTile(grid1, "data", VectorIconDrawable.ICON_DATA, true);

            LinearLayout grid2 = new LinearLayout(ctx);
            grid2.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams g2Lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            g2Lp.topMargin = dp(12);
            modesPage.addView(grid2, g2Lp);
            addModeTile(grid2, "bt", VectorIconDrawable.ICON_BLUETOOTH, false);
            addModeTile(grid2, "airplane", VectorIconDrawable.ICON_AIRPLANE, true);

            focusTitleTv = new TextView(ctx);
            focusTitleTv.setTextColor(0xFFD4AF37);
            focusTitleTv.setTextSize(11.5f);
            focusTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
            focusTitleTv.setPadding(dp(4), dp(18), 0, dp(8));
            modesPage.addView(focusTitleTv);

            LinearLayout grid3 = new LinearLayout(ctx);
            grid3.setOrientation(LinearLayout.HORIZONTAL);
            modesPage.addView(grid3, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addModeTile(grid3, "dnd", VectorIconDrawable.ICON_DND, false);
            addModeTile(grid3, "ringer", VectorIconDrawable.ICON_RINGER, true);

            LinearLayout grid4 = new LinearLayout(ctx);
            grid4.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams g4Lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            g4Lp.topMargin = dp(12);
            modesPage.addView(grid4, g4Lp);
            addModeTile(grid4, "torch", VectorIconDrawable.ICON_TORCH, false);
            addModeTile(grid4, "hotspot", VectorIconDrawable.ICON_HOTSPOT, true);

            modesNavHint = new TextView(ctx);
            modesNavHint.setTextColor(0xCCFFFFFF);
            modesNavHint.setTextSize(12f);
            modesNavHint.setGravity(Gravity.CENTER);
            modesNavHint.setPadding(dp(14), dp(8), dp(14), dp(8));
            modesNavHint.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { switchToPage(0, true); }
            });
            LinearLayout.LayoutParams mdnhLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mdnhLp.gravity = Gravity.CENTER_HORIZONTAL;
            mdnhLp.topMargin = dp(16);
            modesPage.addView(modesNavHint, mdnhLp);

            // Indicador lateral derecho minimalista (sin caja/borde oscuro, solo iconos flotantes)
            pageRail = new LinearLayout(ctx);
            pageRail.setOrientation(LinearLayout.VERTICAL);
            pageRail.setGravity(Gravity.CENTER);
            pageRail.setBackgroundColor(Color.TRANSPARENT);
            pageRail.setPadding(dp(2), dp(8), dp(2), dp(8));
            pageRail.setClickable(true);
            FrameLayout.LayoutParams prLp = new FrameLayout.LayoutParams(dp(26), dp(116));
            prLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            prLp.rightMargin = dp(4);
            qcPanel.addView(pageRail, prLp);

            String[] symbols = new String[]{"⊞", "♫", "◎"};
            for (int i = 0; i < 3; i++) {
                final int targetPage = i;
                TextView btn = new TextView(ctx);
                btn.setText(symbols[i]);
                btn.setTextSize(14f);
                btn.setGravity(Gravity.CENTER);
                btn.setTypeface(Typeface.DEFAULT_BOLD);
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { switchToPage(targetPage, true); }
                });
                pageRail.addView(btn, new LinearLayout.LayoutParams(dp(24), dp(34)));
                railIcons[i] = btn;
            }
        }

        private ImageView makeTransportButton(int iconType, View.OnClickListener listener) {
            ImageView b = new ImageView(ctx);
            b.setScaleType(ImageView.ScaleType.FIT_CENTER);
            b.setPadding(dp(6), dp(6), dp(6), dp(6));
            b.setImageDrawable(new VectorIconDrawable(iconType, Color.WHITE));
            b.setBackground(null);
            MotionDirector.attachMicroTap(b, 0.88f);
            b.setOnClickListener(listener);
            return b;
        }

        private void attachElasticSpringPress(final View v, final float pressedScale) {
            final Interpolator springUp = new OvershootInterpolator(1.8f);
            v.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View view, MotionEvent ev) {
                    int a = ev.getActionMasked();
                    if (a == MotionEvent.ACTION_DOWN) {
                        view.animate().cancel();
                        view.animate().scaleX(pressedScale).scaleY(pressedScale).setDuration(85L)
                                .setInterpolator(IOS_EASE).start();
                    } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                        view.animate().cancel();
                        view.animate().scaleX(1f).scaleY(1f).setDuration(230L)
                                .setInterpolator(springUp).start();
                    }
                    return false;
                }
            });
        }

        private void attachTactilePress(final View v) {
            v.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View view, MotionEvent ev) {
                    int a = ev.getActionMasked();
                    if (a == MotionEvent.ACTION_DOWN) {
                        view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90L)
                                .setInterpolator(IOS_EASE).start();
                    } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                        view.animate().scaleX(1f).scaleY(1f).setDuration(160L)
                                .setInterpolator(IOS_EASE).start();
                    }
                    return false;
                }
            });
        }

        private void addModeTile(LinearLayout row, final String key, int vectorIconType, boolean rightSpacing) {
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(15), dp(15), dp(15), dp(15));
            card.setClipToOutline(true);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (rightSpacing) cLp.leftMargin = dp(12);
            row.addView(card, cLp);

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(top);

            ImageView badge = new ImageView(ctx);
            badge.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            int pad = dp(9);
            badge.setPadding(pad, pad, pad, pad);
            badge.setImageDrawable(new VectorIconDrawable(vectorIconType, Color.WHITE));
            top.addView(badge, new LinearLayout.LayoutParams(dp(40), dp(40)));

            TextView statePill = new TextView(ctx);
            statePill.setTextSize(11f);
            statePill.setTypeface(Typeface.DEFAULT_BOLD);
            statePill.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            top.addView(statePill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView titleTv = new TextView(ctx);
            titleTv.setTextColor(Color.WHITE);
            titleTv.setTextSize(14f);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setSingleLine(true);
            titleTv.setEllipsize(TextUtils.TruncateAt.END);
            titleTv.setPadding(0, dp(10), 0, dp(2));
            card.addView(titleTv);

            TextView subTv = new TextView(ctx);
            subTv.setTextColor(0xFFA9C0D8);
            subTv.setTextSize(11.5f);
            subTv.setSingleLine(true);
            subTv.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(subTv);

            final ModeTileHolder holder = new ModeTileHolder(key, card, badge, statePill, titleTv, subTv);
            modeTiles.add(holder);
            attachTactilePress(card);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { handleModeClick(holder.key); }
            });
        }

        void update(LiquidGlassRenderer.Config newCfg, boolean activeNow, boolean es) {
            this.cfg = newCfg;
            this.active = activeNow;
            this.isEs = es;

            int sig = (newCfg != null) ? newCfg.signature() : 0;
            if (initializedState && sig == lastSig && activeNow == lastActive && es == lastEs) {
                return;
            }
            initializedState = true;
            lastSig = sig;
            lastActive = activeNow;
            lastEs = es;

            ensureFooterHint(activeNow);
            if (!activeNow) {
                switchToPage(0, false);
                pageRail.setVisibility(View.GONE);
                musicPage.setVisibility(View.GONE);
                modesPage.setVisibility(View.GONE);
                contentScroller.setVisibility(View.VISIBLE);
                contentScroller.setAlpha(1f);
                contentScroller.setTranslationY(0f);
                contentScroller.setScaleX(1f);
                contentScroller.setScaleY(1f);
                return;
            }

            pageRail.setVisibility(View.VISIBLE);
            pageRail.setBackground(null);
            LiquidGlassRenderer.Config mediaRimCfg = buildMediaHighlightConfig(newCfg);
            Drawable musicGlass = new LiquidGlassRenderer.LiquidGlassOverlayDrawable(mediaRimCfg, dp(32), true);
            Drawable musicBg = CcBackdropProvider.buildGlassSurfaceDrawable(ctx, mediaRimCfg, dp(32));
            musicCard.setBackground((musicBg != null)
                    ? new android.graphics.drawable.LayerDrawable(new Drawable[]{musicBg, musicGlass})
                    : musicGlass);
            prevBtn.setBackground(null);
            playPauseBtn.setBackground(null);
            nextBtn.setBackground(null);

            musicExternalPill.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(mediaRimCfg, dp(20), true));

            connTitleTv.setText(t("CONECTIVIDAD", "CONNECTIVITY"));
            focusTitleTv.setText(t("MODOS DE ENFOQUE Y RÁPIDOS", "FOCUS & QUICK MODES"));
            modesNavHint.setText(t("↑ Música   •   Toca para volver a Controles", "↑ Music   •   Tap for Controls"));
            modesNavHint.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, dp(16), true));

            for (ModeTileHolder h : modeTiles) {
                Drawable tileBg = CcBackdropProvider.buildGlassSurfaceDrawable(ctx, newCfg, dp(26));
                Drawable tileGlass = new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, dp(26), true);
                h.card.setBackground((tileBg != null)
                        ? new android.graphics.drawable.LayerDrawable(new Drawable[]{tileBg, tileGlass})
                        : tileGlass);
            }
            refreshRailHighlight();
            refreshCurrentPage();
        }

        private void ensureFooterHint(boolean visible) {
            try {
                if (contentScroller.getChildCount() == 0) return;
                View child0 = contentScroller.getChildAt(0);
                if (!(child0 instanceof ViewGroup)) return;
                ViewGroup inner = (ViewGroup) child0;
                TextView existing = null;
                for (int i = 0; i < inner.getChildCount(); i++) {
                    View c = inner.getChildAt(i);
                    if (Integer.valueOf(TAG_FOOTER_HINT).equals(c.getTag()) && c instanceof TextView) {
                        existing = (TextView) c;
                        break;
                    }
                }
                if (!visible) {
                    if (existing != null) existing.setVisibility(View.GONE);
                    return;
                }
                if (existing == null) {
                    existing = new TextView(ctx);
                    existing.setTag(TAG_FOOTER_HINT);
                    existing.setTextColor(0xEEFFFFFF);
                    existing.setTextSize(12.5f);
                    existing.setTypeface(Typeface.DEFAULT_BOLD);
                    existing.setGravity(Gravity.CENTER);
                    existing.setPadding(dp(16), dp(10), dp(16), dp(10));
                    existing.setClipToOutline(true);
                    existing.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { switchToPage(1, true); }
                    });
                    LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    flp.gravity = Gravity.CENTER_HORIZONTAL;
                    flp.topMargin = dp(10);
                    flp.bottomMargin = dp(24);
                    inner.addView(existing, flp);
                }
                existing.setVisibility(View.VISIBLE);
                existing.setText(t("♫  Música   •   ◎  Modos   ›", "♫  Music   •   ◎  Modes   ›"));
                existing.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(cfg, dp(18), true));
            } catch (Throwable ignored) {}
        }

        void switchToPage(int targetPage, boolean animate) {
            if (targetPage < 0 || targetPage > 2) return;
            if (!active && targetPage != 0) return;
            int prevPage = currentPage;
            currentPage = targetPage;

            if (targetPage == 0 && contentScroller != null) {
                contentScroller.scrollTo(0, 0);
            }
            if (targetPage == 1) refreshMusicState();
            if (targetPage == 2) refreshModesState();
            refreshRailHighlight();

            if (prevPage == targetPage) {
                applyInstantPageVisibility(targetPage);
                return;
            }

            View outV = pageView(prevPage);
            View inV = pageView(targetPage);
            if (!animate || outV == null || inV == null) {
                applyInstantPageVisibility(targetPage);
                return;
            }

            final int seq = ++animSeq;
            boolean forward = targetPage > prevPage;
            float shift = dp(96);
            inV.animate().cancel();
            outV.animate().cancel();

            inV.setVisibility(View.VISIBLE);
            inV.setAlpha(0f);
            inV.setScaleX(0.93f);
            inV.setScaleY(0.93f);
            inV.setTranslationY(forward ? shift : -shift);
            inV.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(300L)
                    .setInterpolator(IOS_EASE)
                    .withLayer()
                    .start();

            final View outRef = outV;
            outRef.animate()
                    .alpha(0f)
                    .scaleX(0.94f)
                    .scaleY(0.94f)
                    .translationY(forward ? -dp(68) : dp(68))
                    .setDuration(260L)
                    .setInterpolator(IOS_EASE)
                    .withLayer()
                    .withEndAction(new Runnable() {
                        @Override public void run() {
                            if (seq != animSeq && pageView(currentPage) == outRef) {
                                return;
                            }
                            if (pageView(currentPage) != outRef) {
                                outRef.setVisibility(View.GONE);
                                outRef.setTranslationY(0f);
                                outRef.setScaleX(1f);
                                outRef.setScaleY(1f);
                            }
                        }
                    })
                    .start();
        }

        private void applyInstantPageVisibility(int page) {
            animSeq++;
            for (int i = 0; i < 3; i++) {
                View v = pageView(i);
                if (v == null) continue;
                v.animate().cancel();
                v.setTranslationY(0f);
                v.setScaleX(1f);
                v.setScaleY(1f);
                if (i == page) {
                    v.setVisibility(View.VISIBLE);
                    v.setAlpha(1f);
                } else {
                    v.setVisibility(View.GONE);
                    v.setAlpha(0f);
                }
            }
        }

        private View pageView(int page) {
            if (page == 0) return contentScroller;
            if (page == 1) return musicPage;
            if (page == 2) return modesPage;
            return null;
        }

        private void refreshRailHighlight() {
            for (int i = 0; i < railIcons.length; i++) {
                TextView tv = railIcons[i];
                if (tv == null) continue;
                boolean sel = (i == currentPage);
                tv.setTextColor(sel ? Color.WHITE : 0x66FFFFFF);
                tv.setBackground(null);
                tv.animate().scaleX(sel ? 1.1f : 0.9f).scaleY(sel ? 1.1f : 0.9f)
                        .setDuration(180L).setInterpolator(IOS_EASE).start();
            }
        }

        void refreshCurrentPage() {
            if (currentPage == 1) refreshMusicState();
            if (currentPage == 2) refreshModesState();
        }

        private static LiquidGlassRenderer.Config buildMediaHighlightConfig(LiquidGlassRenderer.Config base) {
            if (base == null) return null;
            return new LiquidGlassRenderer.Config(
                    base.style,
                    base.blurRadius,
                    base.refractionPct,
                    Math.max(base.reflectionPct, 118),
                    Math.max(base.rimPct, 130),
                    Math.min(base.shadowPct, 45),
                    base.density,
                    base.renderRoutePref);
        }

        void onDispatchTouch(MotionEvent ev) {
            if (!active || IosExpandedControlOverlay.isShowing()) {
                trackingSwipe = false;
                return;
            }
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = ev.getRawX();
                downY = ev.getRawY();
                int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
                startedInSeek = isPointInsideSlider(qcPanel, downX, downY)
                        || (downY > screenH - dp(64));
                trackingSwipe = !startedInSeek;
            } else if (action == MotionEvent.ACTION_MOVE && trackingSwipe && currentPage == 0) {
                // Dispara Música DURANTE ACTION_MOVE antes de que QCPanelView cierre el panel y mande ACTION_CANCEL.
                float dx = ev.getRawX() - downX;
                float dy = ev.getRawY() - downY;
                boolean nearBottom = !contentScroller.canScrollVertically(1);
                if (!nearBottom && contentScroller.getChildCount() > 0) {
                    int childH = contentScroller.getChildAt(0).getHeight();
                    int maxScroll = Math.max(0, childH - contentScroller.getHeight());
                    nearBottom = contentScroller.getScrollY() >= (maxScroll - dp(48));
                }
                if (nearBottom && dy < -dp(36) && Math.abs(dy) > Math.abs(dx) * 1.2f) {
                    trackingSwipe = false;
                    ViewParent p = contentScroller.getParent();
                    while (p != null) {
                        try { p.requestDisallowInterceptTouchEvent(true); } catch (Throwable ignored) {}
                        if (p == qcPanel.getParent()) break;
                        p = p.getParent();
                    }
                    switchToPage(1, true);
                }
            } else if (action == MotionEvent.ACTION_UP && trackingSwipe) {
                trackingSwipe = false;
                float dx = ev.getRawX() - downX;
                float dy = ev.getRawY() - downY;
                float minDist = dp(46);
                if (Math.abs(dy) < minDist || Math.abs(dy) < Math.abs(dx) * 1.2f) {
                    return;
                }
                if (currentPage == 0) {
                    boolean nearBottom = !contentScroller.canScrollVertically(1);
                    if (!nearBottom && contentScroller.getChildCount() > 0) {
                        int childH = contentScroller.getChildAt(0).getHeight();
                        int maxScroll = Math.max(0, childH - contentScroller.getHeight());
                        nearBottom = contentScroller.getScrollY() >= (maxScroll - dp(48));
                    }
                    // Paginador continuo estilo iOS: cerca del final o gesto firme hacia arriba abre Música.
                    if (dy < -minDist && (nearBottom || dy < -dp(120))) {
                        switchToPage(1, true);
                    }
                } else if (currentPage == 1) {
                    if (dy < -minDist) switchToPage(2, true);
                    else if (dy > minDist) switchToPage(0, true);
                } else if (currentPage == 2) {
                    if (dy > minDist) switchToPage(1, true);
                }
            } else if (action == MotionEvent.ACTION_CANCEL) {
                trackingSwipe = false;
            }
        }

        private static boolean isPointInsideSlider(View root, float rawX, float rawY) {
            if (!(root instanceof ViewGroup)) return false;
            String name = root.getClass().getName();
            if (root instanceof SeekBar || name.contains("SeekLayout") || name.contains("TrSeekbar")) {
                int[] loc = new int[2];
                root.getLocationOnScreen(loc);
                return rawX >= loc[0] && rawX <= (loc[0] + root.getWidth())
                        && rawY >= loc[1] && rawY <= (loc[1] + root.getHeight());
            }
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View c = vg.getChildAt(i);
                if (c.getVisibility() == View.VISIBLE && isPointInsideSlider(c, rawX, rawY)) {
                    return true;
                }
            }
            return false;
        }

        private MediaController findActiveMediaController() {
            try {
                MediaSessionManager msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
                if (msm == null) return null;
                List<MediaController> list = msm.getActiveSessions(null);
                if (list == null || list.isEmpty()) return null;
                for (MediaController mc : list) {
                    PlaybackState ps = mc.getPlaybackState();
                    if (ps != null && ps.getState() == PlaybackState.STATE_PLAYING) return mc;
                }
                return list.get(0);
            } catch (Throwable ignored) {
                return null;
            }
        }

        void refreshMusicState() {
            String title = t("Sin reproducción activa", "Not Playing");
            String artist = t("Toca ▶ para reanudar", "Tap ▶ to resume");
            String appLabel = t("Dispositivos de audio", "Audio Devices");
            boolean playing = false;
            Bitmap art = null;
            long durationMs = 0L;
            long posMs = 0L;
            activeMediaPkg = null;

            MediaController mc = findActiveMediaController();
            if (mc != null) {
                try {
                    if (mc.getPackageName() != null) {
                        activeMediaPkg = mc.getPackageName();
                        appLabel = resolveAppDisplayName(activeMediaPkg);
                    }
                    PlaybackState ps = mc.getPlaybackState();
                    if (ps != null) {
                        playing = (ps.getState() == PlaybackState.STATE_PLAYING);
                        posMs = Math.max(0L, ps.getPosition());
                    }
                    MediaMetadata md = mc.getMetadata();
                    if (md != null) {
                        CharSequence tt = md.getText(MediaMetadata.METADATA_KEY_TITLE);
                        CharSequence aa = md.getText(MediaMetadata.METADATA_KEY_ARTIST);
                        if (tt != null && tt.length() > 0) title = tt.toString();
                        if (aa != null && aa.length() > 0) artist = aa.toString();
                        durationMs = Math.max(0L, md.getLong(MediaMetadata.METADATA_KEY_DURATION));
                        art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                        if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
                        if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                    }
                } catch (Throwable ignored) {}
            } else {
                QuickMediaMirror mirror = readQuickMediaMirror(qcPanel);
                if (mirror != null) {
                    if (mirror.title != null) title = mirror.title;
                    if (mirror.artist != null) artist = mirror.artist;
                    if (mirror.art != null) art = mirror.art;
                    playing = mirror.playing;
                }
            }

            trackTitleTv.setText(title);
            trackArtistTv.setText(artist);
            playPauseBtn.setImageDrawable(new VectorIconDrawable(
                    playing ? VectorIconDrawable.ICON_PAUSE : VectorIconDrawable.ICON_PLAY, Color.WHITE));
            ApiCompat.setViewRenderEffect(albumArtView, null);
            if (art != null && !art.isRecycled()) {
                albumArtView.setImageBitmap(art);
            } else {
                albumArtView.setImageDrawable(buildDefaultAlbumDrawable());
            }

            float progressFrac = (durationMs > 0L)
                    ? Math.max(0f, Math.min(1f, posMs / (float) durationMs))
                    : 0f;
            progressBarView.setFraction(progressFrac);
            trackElapsedTv.setText(formatDurationMs(posMs));
            trackRemainingTv.setText(durationMs > 0L
                    ? ("-" + formatDurationMs(Math.max(0L, durationMs - posMs)))
                    : "-0:00");

            try {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                    mediaVolBar.setFraction(cur / (float) Math.max(1, max));
                }
            } catch (Throwable ignored) {}

            audioOutputPill.setText(resolveActiveAudioOutputName());
            musicExternalPill.setText(appLabel + "  ›");
        }

        private String resolveAppDisplayName(String pkg) {
            try {
                CharSequence lbl = ctx.getPackageManager().getApplicationLabel(
                        ctx.getPackageManager().getApplicationInfo(pkg, 0));
                if (lbl != null && lbl.length() > 0) return lbl.toString();
            } catch (Throwable ignored) {}
            int lastDot = pkg.lastIndexOf('.');
            return (lastDot >= 0 && lastDot + 1 < pkg.length()) ? pkg.substring(lastDot + 1) : pkg;
        }

        private String resolveActiveAudioOutputName() {
            String fallback = t("Este teléfono", "This Phone");
            try {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                if (am == null || Build.VERSION.SDK_INT < 23) return fallback;
                AudioDeviceInfo[] devs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
                if (devs == null) return fallback;
                for (AudioDeviceInfo d : devs) {
                    int type = d.getType();
                    if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                            || type == AudioDeviceInfo.TYPE_BLE_HEADSET
                            || type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                            || type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                            || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                            || type == AudioDeviceInfo.TYPE_USB_HEADSET) {
                        CharSequence pname = d.getProductName();
                        if (pname != null && pname.length() > 0) return pname.toString();
                        return t("Auriculares / BT", "Headphones / BT");
                    }
                }
            } catch (Throwable ignored) {}
            return fallback;
        }

        private void openAudioOutputPicker() {
            try {
                Intent i = new Intent("com.android.settings.panel.action.VOLUME");
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return;
            } catch (Throwable ignored) {}
            openSettingsPanel(Settings.ACTION_BLUETOOTH_SETTINGS);
        }

        private void openActiveMediaAppOrDevices() {
            if (activeMediaPkg != null) {
                try {
                    Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(activeMediaPkg);
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(launch);
                        return;
                    }
                } catch (Throwable ignored) {}
            }
            openAudioOutputPicker();
        }

        private String formatDurationMs(long ms) {
            long totalSec = Math.max(0L, ms / 1000L);
            long min = totalSec / 60L;
            long sec = totalSec % 60L;
            return min + ":" + (sec < 10 ? "0" : "") + sec;
        }

        private Drawable buildDefaultAlbumDrawable() {
            Bitmap bmp = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0x24FFFFFF);
            c.drawRect(0f, 0f, 240f, 240f, p);
            p.setColor(0x88FFFFFF);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(84f);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText("♫", 120f, 148f, p);
            return new BitmapDrawable(ctx.getResources(), bmp);
        }

        private void sendMediaCommand(int cmd) {
            try {
                MediaController mc = findActiveMediaController();
                if (mc != null) {
                    MediaController.TransportControls tc = mc.getTransportControls();
                    if (cmd == 0) tc.skipToPrevious();
                    else if (cmd == 2) tc.skipToNext();
                    else {
                        PlaybackState ps = mc.getPlaybackState();
                        if (ps != null && ps.getState() == PlaybackState.STATE_PLAYING) tc.pause();
                        else tc.play();
                    }
                } else {
                    AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                    if (am != null) {
                        int keyCode = (cmd == 0) ? KeyEvent.KEYCODE_MEDIA_PREVIOUS
                                : (cmd == 2) ? KeyEvent.KEYCODE_MEDIA_NEXT
                                : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
                        long now = SystemClock.uptimeMillis();
                        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
                        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
                    }
                }
            } catch (Throwable ignored) {}
            qcPanel.postDelayed(new Runnable() {
                @Override public void run() { refreshMusicState(); }
            }, 260L);
        }

        void refreshModesState() {
            boolean wifiOn = isWifiEnabled();
            boolean dataOn = isMobileDataEnabled();
            boolean btOn = isBluetoothEnabled();
            boolean airOn = isAirplaneEnabled();
            boolean dndOn = isDndEnabled();
            int ringer = getRingerModeSafe();
            boolean torchOn = isTorchEnabled();
            boolean hotspotOn = isHotspotEnabled();

            for (ModeTileHolder h : modeTiles) {
                switch (h.key) {
                    case "wifi":
                        bindTile(h, t("Wi-Fi", "Wi-Fi"),
                                wifiOn ? t("Conectado / ON", "Enabled") : t("Desactivado", "Off"), wifiOn);
                        break;
                    case "data":
                        bindTile(h, t("Datos móviles", "Mobile Data"),
                                dataOn ? t("Activos", "Active") : t("Pausados", "Off"), dataOn);
                        break;
                    case "bt":
                        bindTile(h, "Bluetooth",
                                btOn ? t("Activado", "Enabled") : t("Desactivado", "Off"), btOn);
                        break;
                    case "airplane":
                        bindTile(h, t("Modo avión", "Airplane Mode"),
                                airOn ? t("Activado", "On") : t("Desactivado", "Off"), airOn);
                        break;
                    case "dnd":
                        bindTile(h, t("No molestar", "Do Not Disturb"),
                                dndOn ? t("Enfoque activo", "Focus On") : t("Desactivado", "Off"), dndOn);
                        break;
                    case "ringer":
                        String rLbl = (ringer == AudioManager.RINGER_MODE_SILENT)
                                ? t("Silencio", "Silent")
                                : (ringer == AudioManager.RINGER_MODE_VIBRATE)
                                ? t("Vibración", "Vibrate")
                                : t("Sonido", "Sound");
                        bindTile(h, t("Modo timbre", "Ringer Mode"), rLbl, ringer == AudioManager.RINGER_MODE_NORMAL);
                        break;
                    case "torch":
                        bindTile(h, t("Linterna", "Flashlight"),
                                torchOn ? t("Encendida", "On") : t("Apagada", "Off"), torchOn);
                        break;
                    case "hotspot":
                        bindTile(h, t("Punto acceso", "Hotspot"),
                                hotspotOn ? t("Compartiendo", "Active") : t("Desactivado", "Off"), hotspotOn);
                        break;
                }
            }
        }

        private void bindTile(ModeTileHolder h, String title, String sub, boolean activeState) {
            h.titleTv.setText(title);
            h.subTv.setText(sub);
            h.statePill.setText(activeState ? "ON" : "OFF");

            // Acento óptico ElKing Liquid Glass: Cian (conectividad), Dorado (enfoque/linterna), Ámbar (avión).
            boolean isFocusGold = "dnd".equals(h.key) || "ringer".equals(h.key) || "torch".equals(h.key);
            boolean isAirplane = "airplane".equals(h.key);
            int accentFill = isAirplane ? 0xCCF59E0B : (isFocusGold ? 0xCCD4AF37 : 0xCC00B8D4);
            int accentStroke = isAirplane ? 0xFFFDE68A : (isFocusGold ? 0xFFF5C767 : 0xFF00E5FF);
            int pillColor = isAirplane ? 0xFFFDE68A : (isFocusGold ? 0xFFF5C767 : 0xFF00E5FF);

            h.statePill.setTextColor(activeState ? pillColor : 0x70FFFFFF);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setShape(GradientDrawable.OVAL);
            badgeBg.setColor(activeState ? accentFill : 0x22FFFFFF);
            badgeBg.setStroke(dp(1), activeState ? accentStroke : 0x40FFFFFF);
            h.badge.setBackground(badgeBg);
            h.badge.setAlpha(activeState ? 1.0f : 0.85f);
        }

        private void handleModeClick(String key) {
            long delayMs1 = 260L;
            long delayMs2 = 750L;
            switch (key) {
                case "wifi":
                    if (!invokeQsTileClick("wifi", "internet")
                            && !clickNativeQsTile(contentScroller, "wi-fi", "wifi", "internet", "wlan")) {
                        openSettingsPanel(Settings.Panel.ACTION_WIFI);
                    }
                    break;
                case "data":
                    if (!invokeQsTileClick("cell", "mobiledata", "data")
                            && !clickNativeQsTile(contentScroller, "datos", "mobile data", "sim", "red")) {
                        openSettingsPanel(Settings.ACTION_DATA_ROAMING_SETTINGS);
                    }
                    break;
                case "bt":
                    if (!invokeQsTileClick("bt", "bluetooth")
                            && !clickNativeQsTile(contentScroller, "bluetooth")) {
                        openSettingsPanel(Settings.ACTION_BLUETOOTH_SETTINGS);
                    }
                    break;
                case "airplane":
                    if (!invokeQsTileClick("airplane")) {
                        clickNativeQsTile(contentScroller, "avión", "avion", "airplane");
                    }
                    break;
                case "dnd":
                    if (!invokeQsTileClick("dnd")
                            && !clickNativeQsTile(contentScroller, "no molestar", "do not disturb")) {
                        toggleDndFallback();
                    }
                    break;
                case "ringer":
                    cycleRingerMode();
                    break;
                case "torch":
                    toggleTorch();
                    delayMs2 = 650L;
                    break;
                case "hotspot":
                    toggleHotspot();
                    delayMs1 = 350L;
                    delayMs2 = 950L;
                    break;
            }
            qcPanel.postDelayed(new Runnable() {
                @Override public void run() { refreshModesState(); }
            }, delayMs1);
            qcPanel.postDelayed(new Runnable() {
                @Override public void run() { refreshModesState(); }
            }, delayMs2);
        }

        private boolean isWifiEnabled() {
            try {
                WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                return wm != null && wm.isWifiEnabled();
            } catch (Throwable ignored) {
                return false;
            }
        }

        private boolean isMobileDataEnabled() {
            try {
                return Settings.Global.getInt(ctx.getContentResolver(), "mobile_data", 1) == 1;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private boolean isBluetoothEnabled() {
            try {
                BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
                return ba != null && ba.isEnabled();
            } catch (Throwable ignored) {
                return false;
            }
        }

        private boolean isAirplaneEnabled() {
            try {
                return Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 1;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private boolean isDndEnabled() {
            try {
                NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                return nm != null && nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private int getRingerModeSafe() {
            try {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                return (am != null) ? am.getRingerMode() : AudioManager.RINGER_MODE_NORMAL;
            } catch (Throwable ignored) {
                return AudioManager.RINGER_MODE_NORMAL;
            }
        }

        private void toggleDndFallback() {
            try {
                NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    int next = (nm.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALL)
                            ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                            : NotificationManager.INTERRUPTION_FILTER_ALL;
                    nm.setInterruptionFilter(next);
                }
            } catch (Throwable ignored) {}
        }

        private void cycleRingerMode() {
            try {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                if (am == null) return;
                int cur = am.getRingerMode();
                int next = (cur == AudioManager.RINGER_MODE_NORMAL)
                        ? AudioManager.RINGER_MODE_VIBRATE
                        : (cur == AudioManager.RINGER_MODE_VIBRATE)
                        ? AudioManager.RINGER_MODE_SILENT
                        : AudioManager.RINGER_MODE_NORMAL;
                am.setRingerMode(next);
            } catch (Throwable ignored) {}
        }

        private boolean isTorchEnabled() {
            Object fc = flashlightCtrlRef.get();
            if (fc != null) {
                Object res = callNoArg(fc, "getIsBackTorchON");
                if (res instanceof Boolean) return (Boolean) res;
                res = callNoArg(fc, "isEnabled");
                if (res instanceof Boolean) return (Boolean) res;
            }
            if (torchCallbackRegistered) return realTorchOn;
            if (getQsTileStateActive("flashlight", "torch")) return true;
            return isQsTileChecked(contentScroller, "linterna", "flashlight", "torch");
        }

        private void toggleTorch() {
            boolean target = !isTorchEnabled();
            Object fc = flashlightCtrlRef.get();
            if (fc != null) {
                if (callBoolArg(fc, "setFlashlight", target)) {
                    realTorchOn = target;
                    return;
                }
                // XOS/HiOS 15 TrFlashlightControllerImpl expone setFlashlight(String cameraId, boolean on)
                try {
                    String camId = (rearFlashCamId != null) ? rearFlashCamId : "0";
                    fc.getClass().getMethod("setFlashlight", String.class, boolean.class)
                            .invoke(fc, camId, target);
                    realTorchOn = target;
                    return;
                } catch (Throwable ignored) {}
            }
            if (invokeQsTileClick("flashlight", "torch")) {
                realTorchOn = target;
                return;
            }
            if (clickNativeQsTile(contentScroller, "linterna", "flashlight", "torch")) {
                realTorchOn = target;
                return;
            }
            if (Build.VERSION.SDK_INT >= 23 && rearFlashCamId != null) {
                try {
                    CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
                    if (cm != null) {
                        cm.setTorchMode(rearFlashCamId, target);
                        realTorchOn = target;
                        return;
                    }
                } catch (Throwable ignored) {}
            }
            toggleTorchFallback();
        }

        private boolean isHotspotEnabled() {
            Object hc = hotspotCtrlRef.get();
            if (hc != null) {
                Object res = callNoArg(hc, "isHotspotEnabled");
                if (res instanceof Boolean) return (Boolean) res;
            }
            try {
                WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                if (wm != null) {
                    Object apEnabled = callNoArg(wm, "isWifiApEnabled");
                    if (apEnabled instanceof Boolean) return (Boolean) apEnabled;
                    Object apState = callNoArg(wm, "getWifiApState");
                    if (apState instanceof Number) {
                        int st = ((Number) apState).intValue();
                        if (st == 13 || st == 12) return true;
                    }
                }
            } catch (Throwable ignored) {}
            if (getQsTileStateActive("hotspot", "tether", "ap")) return true;
            return isQsTileChecked(contentScroller, "punto de acceso", "hotspot", "zona", "compartir");
        }

        private void toggleHotspot() {
            boolean target = !isHotspotEnabled();
            Object hc = hotspotCtrlRef.get();
            if (hc != null && callBoolArg(hc, "setHotspotEnabled", target)) {
                return;
            }
            if (invokeQsTileClick("hotspot", "tether", "ap")) {
                return;
            }
            if (toggleTetheringReflect(target)) {
                return;
            }
            if (clickNativeQsTile(contentScroller, "punto de acceso", "hotspot", "zona", "compartir")) {
                return;
            }
            openSettingsPanel("android.settings.TETHER_SETTINGS");
        }

        private boolean toggleTetheringReflect(boolean enable) {
            try {
                ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
                if (cm != null) {
                    if (enable) {
                        for (Method m : cm.getClass().getMethods()) {
                            if ("startTethering".equals(m.getName()) && m.getParameterTypes().length >= 3) {
                                Class<?>[] pts = m.getParameterTypes();
                                if (pts[0] == int.class) {
                                    Object[] args = new Object[pts.length];
                                    args[0] = 0; // TETHERING_WIFI
                                    args[1] = false;
                                    m.invoke(cm, args);
                                    return true;
                                }
                            }
                        }
                    } else {
                        Method m = findMethodByNameAndArity(cm.getClass(), "stopTethering", 1);
                        if (m != null) {
                            m.invoke(cm, 0);
                            return true;
                        }
                    }
                }
            } catch (Throwable ignored) {}
            try {
                Object tm = ctx.getSystemService("tethering");
                if (tm != null && !enable) {
                    Method m = findMethodByNameAndArity(tm.getClass(), "stopTethering", 1);
                    if (m != null) {
                        m.invoke(tm, 0);
                        return true;
                    }
                }
            } catch (Throwable ignored) {}
            return false;
        }

        private void toggleTorchFallback() {
            try {
                CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
                if (cm == null) return;
                for (String camId : cm.getCameraIdList()) {
                    Boolean hasFlash = cm.getCameraCharacteristics(camId).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (Boolean.TRUE.equals(hasFlash)) {
                        realTorchOn = !realTorchOn;
                        cm.setTorchMode(camId, realTorchOn);
                        return;
                    }
                }
            } catch (Throwable ignored) {}
        }

        private void openSettingsPanel(String action) {
            try {
                Intent i = new Intent(action);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
            } catch (Throwable ignored) {}
        }
    }

    private static final class ModeTileHolder {
        final String key;
        final LinearLayout card;
        final ImageView badge;
        final TextView statePill;
        final TextView titleTv;
        final TextView subTv;

        ModeTileHolder(String key, LinearLayout card, ImageView badge,
                       TextView statePill, TextView titleTv, TextView subTv) {
            this.key = key;
            this.card = card;
            this.badge = badge;
            this.statePill = statePill;
            this.titleTv = titleTv;
            this.subTv = subTv;
        }
    }

    private static final class QuickMediaMirror {
        String title;
        String artist;
        Bitmap art;
        boolean playing;
    }

    private static QuickMediaMirror readQuickMediaMirror(View root) {
        View mv = findViewByClassName(root, "QuickCenterMediaView");
        if (mv == null) return null;
        QuickMediaMirror res = new QuickMediaMirror();
        try {
            Object titleView = readField(mv, "mSongName");
            if (!(titleView instanceof TextView)) {
                titleView = readField(mv, "mSongTitle");
            }
            if (titleView instanceof TextView) {
                CharSequence cs = ((TextView) titleView).getText();
                if (cs != null && cs.length() > 0) res.title = cs.toString();
            }
            Object authorView = readField(mv, "mSongAuthor");
            if (authorView instanceof TextView) {
                CharSequence cs = ((TextView) authorView).getText();
                if (cs != null && cs.length() > 0) res.artist = cs.toString();
            }
            Object playView = callNoArg(mv, "getPlayView");
            if (playView instanceof android.widget.Checkable) {
                res.playing = ((android.widget.Checkable) playView).isChecked();
            }
            Object cover = readField(mv, "mMediaCover");
            if (cover instanceof ImageView) {
                Drawable d = ((ImageView) cover).getDrawable();
                if (d instanceof BitmapDrawable) {
                    res.art = ((BitmapDrawable) d).getBitmap();
                }
            }
        } catch (Throwable ignored) {}
        return res;
    }

    private static boolean clickNativeQsTile(View root, String... keywords) {
        View tile = findMatchingQsTile(root, keywords);
        if (tile == null) return false;
        try {
            if (tile.isClickable() && tile.performClick()) {
                return true;
            }
            if (tile instanceof ViewGroup) {
                View inner = findFirstClickableChild((ViewGroup) tile);
                if (inner != null && inner.performClick()) {
                    return true;
                }
            }
            tile.performClick();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static View findFirstClickableChild(ViewGroup vg) {
        for (int i = 0; i < vg.getChildCount(); i++) {
            View c = vg.getChildAt(i);
            if (c.getVisibility() == View.VISIBLE && c.isClickable()) return c;
            if (c instanceof ViewGroup) {
                View nested = findFirstClickableChild((ViewGroup) c);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static boolean isQsTileChecked(View root, String... keywords) {
        View tile = findMatchingQsTile(root, keywords);
        if (tile instanceof android.widget.Checkable) {
            return ((android.widget.Checkable) tile).isChecked();
        }
        if (tile != null && tile.isSelected()) return true;
        return false;
    }

    private static View findMatchingQsTile(View v, String... keywords) {
        if (v == null || (v.getTag(TAG_PAGER_STATE) != null && !(v instanceof ViewGroup))) return null;
        if (v instanceof ViewGroup && isTileContainer(v)) {
            if (subtreeContainsKeyword(v, keywords)) {
                return v;
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View c = vg.getChildAt(i);
                if (c instanceof LinearLayout && Integer.valueOf(TAG_FOOTER_HINT).equals(c.getTag())) continue;
                View found = findMatchingQsTile(c, keywords);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean isTileContainer(View v) {
        String name = v.getClass().getName();
        return name.contains("QsItem")
                || name.contains("QSTile")
                || name.contains("PluginQs")
                || name.contains("TileView")
                || (v.isClickable() && v instanceof android.widget.Switch);
    }

    private static boolean subtreeContainsKeyword(View v, String... keywords) {
        if (v instanceof TextView) {
            CharSequence txt = ((TextView) v).getText();
            if (matchesAny(txt, keywords)) return true;
        }
        if (matchesAny(v.getContentDescription(), keywords)) return true;
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (subtreeContainsKeyword(vg.getChildAt(i), keywords)) return true;
            }
        }
        return false;
    }

    private static boolean matchesAny(CharSequence cs, String... keywords) {
        if (cs == null || cs.length() == 0) return false;
        String lower = cs.toString().toLowerCase(java.util.Locale.ROOT);
        for (String k : keywords) {
            if (k != null && !k.isEmpty() && lower.contains(k)) return true;
        }
        return false;
    }

    private static View findViewByClassName(View v, String simplePart) {
        if (v == null) return null;
        if (v.getClass().getName().contains(simplePart)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View f = findViewByClassName(vg.getChildAt(i), simplePart);
                if (f != null) return f;
            }
        }
        return null;
    }

    private static Object readField(Object host, String name) {
        Class<?> c = host.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(host);
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    /** Pista minimalista blanca translúcida (sin estilo Material rosa) para progreso y volumen. */
    private static final class CleanTrackBar extends View {
        interface OnFractionChangeListener {
            void onFractionChanged(float fraction, boolean fromUser);
        }

        private final boolean interactive;
        private final OnFractionChangeListener listener;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF trackRect = new android.graphics.RectF();
        private final android.graphics.RectF fillRect = new android.graphics.RectF();
        private final float density;
        private float fraction = 0f;

        CleanTrackBar(Context ctx, boolean interactive, OnFractionChangeListener listener) {
            super(ctx);
            this.interactive = interactive;
            this.listener = listener;
            this.density = Math.max(2f, ctx.getResources().getDisplayMetrics().density);
            trackPaint.setColor(0x40FFFFFF);
            fillPaint.setColor(0xF2FFFFFF);
        }

        void setFraction(float f) {
            float clamped = Math.max(0f, Math.min(1f, f));
            if (Math.abs(this.fraction - clamped) >= 0.005f) {
                this.fraction = clamped;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 4f || h <= 2f) return;
            float barH = 4f * density;
            float top = (h - barH) * 0.5f;
            float r = barH * 0.5f;
            trackRect.set(0f, top, w, top + barH);
            canvas.drawRoundRect(trackRect, r, r, trackPaint);
            float fillW = Math.max(0f, w * fraction);
            if (fillW > 1f) {
                fillRect.set(0f, top, Math.max(barH, fillW), top + barH);
                canvas.drawRoundRect(fillRect, r, r, fillPaint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (!interactive) return false;
            int a = event.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE || a == MotionEvent.ACTION_UP) {
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                float w = Math.max(1f, getWidth());
                float f = Math.max(0f, Math.min(1f, event.getX() / w));
                this.fraction = f;
                invalidate();
                if (listener != null) {
                    listener.onFractionChanged(f, true);
                }
                return true;
            }
            return super.onTouchEvent(event);
        }
    }
}

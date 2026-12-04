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
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import com.elkingtech.blurui.glass.LiquidGlassRenderer;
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
        if (st.currentPage > 0) {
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
            if (!(p instanceof FrameLayout)) {
                if (!loggedNullReason) {
                    loggedNullReason = true;
                    XposedBridge.log("[ElKingBlurUI] Pager skip: scroller parent not FrameLayout: "
                            + (p != null ? p.getClass().getName() : "null"));
                }
                return;
            }
            hookScrollerClassOnce(scroller.getClass());
            FrameLayout panelRoot = (FrameLayout) p;
            PagerState state = getOrCreateState(panelRoot, scroller, cfg, isEs);
            if (state != null) state.update(cfg, active, isEs);
        } catch (Throwable t) {
            XposedBridge.log("[ElKingBlurUI] Pager error: " + Log.getStackTraceString(t));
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
        if (tag instanceof PagerState) {
            ((PagerState) tag).onDispatchTouch(ev);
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

        // Elementos página Música
        LinearLayout musicCard;
        TextView musicHeaderLabel;
        TextView musicSourceBadge;
        ImageView albumArtView;
        TextView trackTitleTv;
        TextView trackArtistTv;
        TextView prevBtn;
        TextView playPauseBtn;
        TextView nextBtn;
        SeekBar mediaVolSeek;
        TextView musicVolValTv;
        TextView musicNavHint;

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

            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (!active) return super.onInterceptTouchEvent(ev);
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    pageDownX = ev.getRawX();
                    pageDownY = ev.getRawY();
                    dragging = false;
                } else if (a == MotionEvent.ACTION_MOVE) {
                    if (!isPointInsideSlider(this, pageDownX, pageDownY)) {
                        float dy = ev.getRawY() - pageDownY;
                        float dx = ev.getRawX() - pageDownX;
                        if (Math.abs(dy) > dp(20) && Math.abs(dy) > Math.abs(dx) * 1.2f) {
                            dragging = true;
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
                            && Math.abs(dy) > dp(20) && Math.abs(dy) > Math.abs(dx) * 1.2f) {
                        dragging = true;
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
                    float dy = ev.getRawY() - pageDownY;
                    float dx = ev.getRawX() - pageDownX;
                    boolean wasDragging = dragging;
                    dragging = false;
                    if (wasDragging && a == MotionEvent.ACTION_UP
                            && Math.abs(dy) >= dp(56) && Math.abs(dy) > Math.abs(dx) * 1.25f) {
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
            // Página 1: Música en pantalla completa
            musicPage = new SwipeablePageLayout(ctx);
            musicPage.setOrientation(LinearLayout.VERTICAL);
            musicPage.setGravity(Gravity.CENTER);
            musicPage.setVisibility(View.GONE);
            musicPage.setAlpha(0f);

            FrameLayout.LayoutParams mpLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            mpLp.setMargins(dp(18), dp(98), dp(42), dp(34));
            qcPanel.addView(musicPage, mpLp);

            musicCard = new LinearLayout(ctx);
            musicCard.setOrientation(LinearLayout.VERTICAL);
            musicCard.setGravity(Gravity.CENTER_HORIZONTAL);
            musicCard.setPadding(dp(20), dp(20), dp(20), dp(18));
            musicCard.setClipToOutline(true);
            musicPage.addView(musicCard, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout headerRow = new LinearLayout(ctx);
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);
            musicCard.addView(headerRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            musicHeaderLabel = new TextView(ctx);
            musicHeaderLabel.setTextColor(0xFFD4AF37);
            musicHeaderLabel.setTextSize(11.5f);
            musicHeaderLabel.setTypeface(Typeface.DEFAULT_BOLD);
            headerRow.addView(musicHeaderLabel, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            musicSourceBadge = new TextView(ctx);
            musicSourceBadge.setTextColor(0xFF00E5FF);
            musicSourceBadge.setTextSize(11f);
            musicSourceBadge.setTypeface(Typeface.DEFAULT_BOLD);
            musicSourceBadge.setPadding(dp(8), dp(3), dp(8), dp(3));
            headerRow.addView(musicSourceBadge);

            albumArtView = new ImageView(ctx);
            albumArtView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (Build.VERSION.SDK_INT >= 21) {
                albumArtView.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(24));
                    }
                });
                albumArtView.setClipToOutline(true);
            }
            LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(dp(168), dp(168));
            artLp.topMargin = dp(18);
            artLp.bottomMargin = dp(16);
            musicCard.addView(albumArtView, artLp);

            trackTitleTv = new TextView(ctx);
            trackTitleTv.setTextColor(Color.WHITE);
            trackTitleTv.setTextSize(19f);
            trackTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
            trackTitleTv.setGravity(Gravity.CENTER);
            trackTitleTv.setSingleLine(true);
            trackTitleTv.setEllipsize(TextUtils.TruncateAt.END);
            musicCard.addView(trackTitleTv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            trackArtistTv = new TextView(ctx);
            trackArtistTv.setTextColor(0xFFB8D0E6);
            trackArtistTv.setTextSize(13.5f);
            trackArtistTv.setGravity(Gravity.CENTER);
            trackArtistTv.setSingleLine(true);
            trackArtistTv.setEllipsize(TextUtils.TruncateAt.END);
            trackArtistTv.setPadding(0, dp(4), 0, dp(18));
            musicCard.addView(trackArtistTv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout ctrlRow = new LinearLayout(ctx);
            ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
            ctrlRow.setGravity(Gravity.CENTER);
            musicCard.addView(ctrlRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            prevBtn = makeTransportButton("⏮", 52, new View.OnClickListener() {
                @Override public void onClick(View v) { sendMediaCommand(0); }
            });
            playPauseBtn = makeTransportButton("▶", 66, new View.OnClickListener() {
                @Override public void onClick(View v) { sendMediaCommand(1); }
            });
            nextBtn = makeTransportButton("⏭", 52, new View.OnClickListener() {
                @Override public void onClick(View v) { sendMediaCommand(2); }
            });

            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(52), dp(52));
            pLp.rightMargin = dp(18);
            ctrlRow.addView(prevBtn, pLp);

            LinearLayout.LayoutParams ppLp = new LinearLayout.LayoutParams(dp(66), dp(66));
            ppLp.rightMargin = dp(18);
            ctrlRow.addView(playPauseBtn, ppLp);

            ctrlRow.addView(nextBtn, new LinearLayout.LayoutParams(dp(52), dp(52)));

            // Barra volumen multimedia dentro de Música
            LinearLayout volRow = new LinearLayout(ctx);
            volRow.setOrientation(LinearLayout.HORIZONTAL);
            volRow.setGravity(Gravity.CENTER_VERTICAL);
            volRow.setPadding(dp(12), dp(8), dp(12), dp(8));
            LinearLayout.LayoutParams vrLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vrLp.topMargin = dp(20);
            musicCard.addView(volRow, vrLp);

            TextView spk = new TextView(ctx);
            spk.setText("🔊");
            spk.setTextSize(15f);
            spk.setTextColor(Color.WHITE);
            volRow.addView(spk);

            mediaVolSeek = new SeekBar(ctx);
            mediaVolSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) {
                        try {
                            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                            if (am != null) {
                                am.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                            }
                        } catch (Throwable ignored) {}
                    }
                    int max = Math.max(1, seekBar.getMax());
                    musicVolValTv.setText(Math.round((progress * 100f) / max) + "%");
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            sbLp.leftMargin = dp(8);
            sbLp.rightMargin = dp(8);
            volRow.addView(mediaVolSeek, sbLp);

            musicVolValTv = new TextView(ctx);
            musicVolValTv.setTextColor(0xFF00E5FF);
            musicVolValTv.setTextSize(12f);
            musicVolValTv.setTypeface(Typeface.DEFAULT_BOLD);
            volRow.addView(musicVolValTv);

            musicNavHint = new TextView(ctx);
            musicNavHint.setTextColor(0xCCFFFFFF);
            musicNavHint.setTextSize(12f);
            musicNavHint.setGravity(Gravity.CENTER);
            musicNavHint.setPadding(dp(14), dp(8), dp(14), dp(8));
            musicNavHint.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { switchToPage(2, true); }
            });
            LinearLayout.LayoutParams mnhLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mnhLp.topMargin = dp(14);
            musicPage.addView(musicNavHint, mnhLp);

            // Página 2: Modos y Conectividad iOS
            modesPage = new SwipeablePageLayout(ctx);
            modesPage.setOrientation(LinearLayout.VERTICAL);
            modesPage.setGravity(Gravity.CENTER_VERTICAL);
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
            addModeTile(grid1, "wifi", "📶", false);
            addModeTile(grid1, "data", "⇅", true);

            LinearLayout grid2 = new LinearLayout(ctx);
            grid2.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams g2Lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            g2Lp.topMargin = dp(10);
            modesPage.addView(grid2, g2Lp);
            addModeTile(grid2, "bt", "ᛒ", false);
            addModeTile(grid2, "airplane", "✈", true);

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
            addModeTile(grid3, "dnd", "🌙", false);
            addModeTile(grid3, "ringer", "🔔", true);

            LinearLayout grid4 = new LinearLayout(ctx);
            grid4.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams g4Lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            g4Lp.topMargin = dp(10);
            modesPage.addView(grid4, g4Lp);
            addModeTile(grid4, "torch", "🔦", false);
            addModeTile(grid4, "hotspot", "📡", true);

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

            // Barra lateral flotante estilo iOS (3 páginas)
            pageRail = new LinearLayout(ctx);
            pageRail.setOrientation(LinearLayout.VERTICAL);
            pageRail.setGravity(Gravity.CENTER);
            pageRail.setPadding(dp(2), dp(8), dp(2), dp(8));
            pageRail.setClickable(true);
            pageRail.setClipToOutline(true);
            if (Build.VERSION.SDK_INT >= 21) {
                pageRail.setElevation(dp(10));
            }
            FrameLayout.LayoutParams prLp = new FrameLayout.LayoutParams(dp(28), dp(122));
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

        private TextView makeTransportButton(String symbol, int sizeDp, View.OnClickListener listener) {
            TextView b = new TextView(ctx);
            b.setText(symbol);
            b.setTextColor(Color.WHITE);
            b.setTextSize(sizeDp > 56 ? 24f : 19f);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setGravity(Gravity.CENTER);
            b.setClipToOutline(true);
            attachTactilePress(b);
            b.setOnClickListener(listener);
            return b;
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

        private void addModeTile(LinearLayout row, final String key, String icon, boolean rightSpacing) {
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(14), dp(14), dp(14));
            card.setClipToOutline(true);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (rightSpacing) cLp.leftMargin = dp(10);
            row.addView(card, cLp);

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(top);

            TextView badge = new TextView(ctx);
            badge.setText(icon);
            badge.setTextSize(16f);
            badge.setTextColor(Color.WHITE);
            badge.setGravity(Gravity.CENTER);
            top.addView(badge, new LinearLayout.LayoutParams(dp(38), dp(38)));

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
            pageRail.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, dp(14), true));
            musicCard.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, dp(30), true));
            prevBtn.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, -1f, true));
            playPauseBtn.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, -1f, true));
            nextBtn.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, -1f, true));

            musicHeaderLabel.setText(t("♫ REPRODUCCIÓN EN CURSO", "♫ NOW PLAYING"));
            musicNavHint.setText(t("↑ Desliza para Controles   •   ↓ Modos", "↑ Swipe for Controls   •   ↓ Modes"));
            musicNavHint.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, dp(16), true));

            connTitleTv.setText(t("CONECTIVIDAD", "CONNECTIVITY"));
            focusTitleTv.setText(t("MODOS DE ENFOQUE Y RÁPIDOS", "FOCUS & QUICK MODES"));
            modesNavHint.setText(t("↑ Música   •   Toca para volver a Controles", "↑ Music   •   Tap for Controls"));
            modesNavHint.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, dp(16), true));

            for (ModeTileHolder h : modeTiles) {
                h.card.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(newCfg, dp(22), true));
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
                tv.setTextColor(sel ? 0xFF00E5FF : 0x77FFFFFF);
                tv.animate().scaleX(sel ? 1.08f : 0.92f).scaleY(sel ? 1.08f : 0.92f)
                        .setDuration(180L).setInterpolator(IOS_EASE).start();
                if (sel) {
                    GradientDrawable gd = new GradientDrawable();
                    gd.setColor(0x3000E5FF);
                    gd.setCornerRadius(dp(12));
                    gd.setStroke(dp(1), 0xAA00E5FF);
                    tv.setBackground(gd);
                } else {
                    tv.setBackground(null);
                }
            }
        }

        void refreshCurrentPage() {
            if (currentPage == 1) refreshMusicState();
            if (currentPage == 2) refreshModesState();
        }

        void onDispatchTouch(MotionEvent ev) {
            if (!active) return;
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = ev.getRawX();
                downY = ev.getRawY();
                startedInSeek = isPointInsideSlider(qcPanel, downX, downY)
                        || (downY > qcPanel.getHeight() - dp(44));
                trackingSwipe = !startedInSeek;
            } else if (action == MotionEvent.ACTION_UP && trackingSwipe) {
                trackingSwipe = false;
                float dx = ev.getRawX() - downX;
                float dy = ev.getRawY() - downY;
                float minDist = dp(68);
                if (Math.abs(dy) < minDist || Math.abs(dy) < Math.abs(dx) * 1.4f) {
                    return;
                }
                if (currentPage == 0) {
                    if (dy < -minDist && !contentScroller.canScrollVertically(1)) {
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
            String artist = t("Toca ▶ para reanudar tu música", "Tap ▶ to resume playback");
            String source = "Media";
            boolean playing = false;
            Bitmap art = null;

            MediaController mc = findActiveMediaController();
            if (mc != null) {
                try {
                    if (mc.getPackageName() != null) {
                        String pkg = mc.getPackageName();
                        int lastDot = pkg.lastIndexOf('.');
                        source = (lastDot >= 0 && lastDot + 1 < pkg.length())
                                ? pkg.substring(lastDot + 1).toUpperCase() : pkg;
                    }
                    PlaybackState ps = mc.getPlaybackState();
                    playing = (ps != null && ps.getState() == PlaybackState.STATE_PLAYING);
                    MediaMetadata md = mc.getMetadata();
                    if (md != null) {
                        CharSequence tt = md.getText(MediaMetadata.METADATA_KEY_TITLE);
                        CharSequence aa = md.getText(MediaMetadata.METADATA_KEY_ARTIST);
                        if (tt != null && tt.length() > 0) title = tt.toString();
                        if (aa != null && aa.length() > 0) artist = aa.toString();
                        art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                        if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
                        if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                    }
                } catch (Throwable ignored) {}
            } else {
                // Fallback seguro leyendo QuickCenterMediaView dentro del panel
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
            musicSourceBadge.setText(source);
            playPauseBtn.setText(playing ? "⏸" : "▶");
            if (art != null && !art.isRecycled()) {
                albumArtView.setImageBitmap(art);
            } else {
                albumArtView.setImageDrawable(buildDefaultAlbumDrawable());
            }

            try {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                    mediaVolSeek.setMax(Math.max(1, max));
                    mediaVolSeek.setProgress(cur);
                    musicVolValTv.setText(Math.round((cur * 100f) / Math.max(1, max)) + "%");
                }
            } catch (Throwable ignored) {}
        }

        private Drawable buildDefaultAlbumDrawable() {
            Bitmap bmp = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(0f, 0f, 240f, 240f,
                    new int[]{0xFF0E2338, 0xFF005C7A, 0xFF1A1432},
                    new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0f, 0f, 240f, 240f, p);
            p.setShader(null);
            p.setColor(0xDDFFFFFF);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(86f);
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
            h.statePill.setTextColor(activeState ? 0xFF00E5FF : 0x77FFFFFF);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setShape(GradientDrawable.OVAL);
            badgeBg.setColor(activeState ? 0xFFE91E63 : 0x26FFFFFF);
            badgeBg.setStroke(dp(1), activeState ? 0xFFFF80AB : 0x44FFFFFF);
            h.badge.setBackground(badgeBg);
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
                Object res = callNoArg(fc, "isEnabled");
                if (res instanceof Boolean) return (Boolean) res;
            }
            if (torchCallbackRegistered) return realTorchOn;
            if (getQsTileStateActive("flashlight", "torch")) return true;
            return isQsTileChecked(contentScroller, "linterna", "flashlight", "torch");
        }

        private void toggleTorch() {
            boolean target = !isTorchEnabled();
            Object fc = flashlightCtrlRef.get();
            if (fc != null && callBoolArg(fc, "setFlashlight", target)) {
                realTorchOn = target;
                return;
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
        final TextView badge;
        final TextView statePill;
        final TextView titleTv;
        final TextView subTv;

        ModeTileHolder(String key, LinearLayout card, TextView badge,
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
            if (titleView instanceof TextView) {
                CharSequence cs = ((TextView) titleView).getText();
                if (cs != null && cs.length() > 0) res.title = cs.toString();
            }
            Object authorView = readField(mv, "mSongAuthor");
            if (authorView instanceof TextView) {
                CharSequence cs = ((TextView) authorView).getText();
                if (cs != null && cs.length() > 0) res.artist = cs.toString();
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
}

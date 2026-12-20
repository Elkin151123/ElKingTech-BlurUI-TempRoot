package com.elkingtech.blurui.hook;

import android.app.UiModeManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.elkingtech.blurui.compat.ApiCompat;
import com.elkingtech.blurui.diag.ElKingDiagLogger;
import com.elkingtech.blurui.glass.LiquidGlassRenderer;
import com.elkingtech.blurui.motion.MotionDirector;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Overlays expandidos por pulsación larga (Haptic Touch estilo iOS) para Brillo, Volumen y Linterna.
 *
 * Se monta en memoria sobre la raíz del panel de control sin modificar archivos del sistema.
 */
public final class IosExpandedControlOverlay {
    public static final int TYPE_BRIGHTNESS = 1;
    public static final int TYPE_VOLUME = 2;
    public static final int TYPE_FLASHLIGHT = 3;

    public static final int TAG_EXPAND_TYPE = 0x7E10EE01;
    private static final int TAG_TOUCH_TRACKER = 0x7E10EE02;
    private static final int TAG_OVERLAY_ROOT = 0x7E10EE03;
    private static final long LONG_PRESS_MS = 380L;

    private static WeakReference<ActiveOverlay> activeOverlayRef = new WeakReference<>(null);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public interface ConfigSupplier {
        boolean isEnabled();
        boolean isSpanish();
        LiquidGlassRenderer.Config getConfig(float density);
    }

    private IosExpandedControlOverlay() {}

    /** Marca una vista nativa (Brillo, Volumen o Linterna) para responder a pulsación larga >= 360 ms. */
    public static void markLongPressTarget(View target, int type) {
        if (target == null) return;
        Object existing = target.getTag(TAG_EXPAND_TYPE);
        if (!(existing instanceof Integer) || ((Integer) existing) != type) {
            target.setTag(TAG_EXPAND_TYPE, Integer.valueOf(type));
            String label = (type == TYPE_BRIGHTNESS) ? "Brightness"
                    : (type == TYPE_VOLUME) ? "Volume" : "Flashlight";
            ElKingDiagLogger.logHookResult("ExpandedMenu_" + label, true, "target=" + target.getClass().getSimpleName());
        }
    }

    /** Limpia la marca de pulsación larga cuando el usuario desactiva los menús expandidos. */
    public static void clearLongPressTarget(View target) {
        if (target == null) return;
        target.setTag(TAG_EXPAND_TYPE, null);
    }

    /**
     * Procesa eventos táctiles de vistas marcadas sin interferir con el arrastre vertical ni toque rápido.
     * Retorna true únicamente cuando el menú expandido se acaba de disparar y absorbe el resto del gesto.
     */
    public static boolean handleTargetDispatchTouch(final View target, MotionEvent ev, final ConfigSupplier supplier) {
        if (target == null || ev == null || supplier == null || !supplier.isEnabled()) {
            return false;
        }
        Object typeObj = target.getTag(TAG_EXPAND_TYPE);
        if (!(typeObj instanceof Integer)) {
            return false;
        }
        final int type = (Integer) typeObj;

        TouchTracker tracker = (TouchTracker) target.getTag(TAG_TOUCH_TRACKER);
        if (tracker == null) {
            tracker = new TouchTracker(ViewConfiguration.get(target.getContext()).getScaledTouchSlop());
            target.setTag(TAG_TOUCH_TRACKER, tracker);
        }
        if (tracker.reentrantCancel) {
            return false;
        }

        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            tracker.cancel();
            tracker.downX = ev.getRawX();
            tracker.downY = ev.getRawY();
            tracker.triggered = false;
            final TouchTracker ref = tracker;
            tracker.pendingRunnable = new Runnable() {
                @Override
                public void run() {
                    if (!target.isAttachedToWindow() || !supplier.isEnabled()) return;
                    ref.triggered = true;
                    ViewParent parent = target.getParent();
                    if (parent != null) {
                        parent.requestDisallowInterceptTouchEvent(true);
                    }
                    MotionDirector.hapticLongPress(target);
                    // Inyecta ACTION_CANCEL sintético para soltar limpiamente el slider o tile nativo
                    long now = SystemClock.uptimeMillis();
                    MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0);
                    ref.reentrantCancel = true;
                    try {
                        target.dispatchTouchEvent(cancel);
                    } catch (Throwable ignored) {} finally {
                        ref.reentrantCancel = false;
                        cancel.recycle();
                    }
                    float density = Math.max(2f, target.getResources().getDisplayMetrics().density);
                    show(target, type, supplier.getConfig(density), supplier.isSpanish());
                }
            };
            MAIN_HANDLER.postDelayed(tracker.pendingRunnable, LONG_PRESS_MS);
            return false;
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (tracker.triggered) return true;
            double dist = Math.hypot(ev.getRawX() - tracker.downX, ev.getRawY() - tracker.downY);
            if (dist > tracker.touchSlop) {
                tracker.cancel();
            }
            return false;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            boolean wasTriggered = tracker.triggered;
            tracker.cancel();
            tracker.triggered = false;
            return wasTriggered;
        }
        return tracker.triggered;
    }

    public static boolean isShowing() {
        ActiveOverlay cur = activeOverlayRef.get();
        return cur != null && cur.isAttached();
    }

    public static void dismissIfShowing() {
        ActiveOverlay cur = activeOverlayRef.get();
        if (cur != null) {
            cur.dismiss(false);
        }
    }

    public static void show(View anchor, int type, LiquidGlassRenderer.Config cfg, boolean isEs) {
        if (anchor == null || cfg == null) return;
        dismissIfShowing();
        ViewGroup hostRoot = findPanelHostRoot(anchor);
        if (hostRoot == null) {
            ElKingDiagLogger.logHookResult("ExpandedMenu_Show", false, "hostRoot_null type=" + type);
            return;
        }

        String label = (type == TYPE_BRIGHTNESS) ? "Brightness"
                : (type == TYPE_VOLUME) ? "Volume" : "Flashlight";
        ElKingDiagLogger.logHookResult("ExpandedMenu_Show_" + label, true, "host=" + hostRoot.getClass().getSimpleName());

        ActiveOverlay overlay = new ActiveOverlay(hostRoot, anchor, type, cfg, isEs);
        activeOverlayRef = new WeakReference<>(overlay);
        overlay.show();
    }

    private static ViewGroup findPanelHostRoot(View anchor) {
        View root = anchor.getRootView();
        if (root instanceof ViewGroup) {
            return (ViewGroup) root;
        }
        View cur = anchor;
        while (cur != null) {
            if (cur instanceof ViewGroup && cur.getId() == android.R.id.content) {
                return (ViewGroup) cur;
            }
            if (!(cur.getParent() instanceof View)) break;
            cur = (View) cur.getParent();
        }
        return null;
    }

    private static final class TouchTracker {
        final float touchSlop;
        float downX;
        float downY;
        boolean triggered;
        boolean reentrantCancel;
        Runnable pendingRunnable;

        TouchTracker(int slop) {
            this.touchSlop = Math.max(12f, slop);
        }

        void cancel() {
            if (pendingRunnable != null) {
                MAIN_HANDLER.removeCallbacks(pendingRunnable);
                pendingRunnable = null;
            }
        }
    }

    private static final class ActiveOverlay {
        final ViewGroup hostRoot;
        final Context ctx;
        final int type;
        final LiquidGlassRenderer.Config cfg;
        final boolean isEs;
        final float density;

        final FrameLayout overlayBackdrop;
        final LinearLayout modalColumn;
        final List<View> dimmedSiblings = new ArrayList<>();

        TextView percentTv;
        VerticalGlassControlView verticalSlider;
        TextView torchFallbackBtn;
        String rearCameraId;
        int torchMaxLevel = 1;
        boolean torchOnState = false;
        int currentTorchLevel = 1;

        float dismissDownY;
        boolean closing = false;

        ActiveOverlay(ViewGroup hostRoot, View anchor, int type, LiquidGlassRenderer.Config cfg, boolean isEs) {
            this.hostRoot = hostRoot;
            this.ctx = hostRoot.getContext();
            this.type = type;
            this.cfg = cfg;
            this.isEs = isEs;
            this.density = Math.max(2f, ctx.getResources().getDisplayMetrics().density);

            this.overlayBackdrop = new FrameLayout(ctx);
            this.overlayBackdrop.setTag(TAG_OVERLAY_ROOT, Boolean.TRUE);
            this.overlayBackdrop.setBackgroundColor(0xC8050912);
            this.overlayBackdrop.setClickable(true);
            this.overlayBackdrop.setFocusable(true);
            this.overlayBackdrop.setAlpha(0f);
            if (Build.VERSION.SDK_INT >= 21) {
                this.overlayBackdrop.setElevation(120f);
                this.overlayBackdrop.setTranslationZ(120f);
            }

            this.modalColumn = new LinearLayout(ctx);
            this.modalColumn.setOrientation(LinearLayout.VERTICAL);
            this.modalColumn.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout.LayoutParams mcLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mcLp.gravity = Gravity.CENTER;
            this.overlayBackdrop.addView(this.modalColumn, mcLp);

            buildContent(anchor);
            installBackdropDismissGestures();
        }

        private int dp(int v) {
            return Math.round(v * density);
        }

        private String t(String es, String en) {
            return isEs ? es : en;
        }

        boolean isAttached() {
            return overlayBackdrop.isAttachedToWindow() && !closing;
        }

        private void buildContent(View anchor) {
            percentTv = new TextView(ctx);
            percentTv.setTextColor(Color.WHITE);
            percentTv.setTextSize(15f);
            percentTv.setTypeface(Typeface.DEFAULT_BOLD);
            percentTv.setGravity(Gravity.CENTER);
            percentTv.setPadding(0, 0, 0, dp(12));
            modalColumn.addView(percentTv);

            if (type == TYPE_FLASHLIGHT) {
                initCameraTorchInfo();
                if (torchMaxLevel > 1) {
                    verticalSlider = new VerticalGlassControlView(ctx, cfg, density, torchMaxLevel, true);
                    verticalSlider.setFraction(torchOnState ? (currentTorchLevel / (float) torchMaxLevel) : 0f);
                    verticalSlider.setListener(new VerticalGlassControlView.OnValueListener() {
                        @Override
                        public void onValueChanged(float fraction, int segment) {
                            if (segment <= 0) {
                                torchOnState = false;
                                ApiCompat.setTorchModeSafe(getCameraManager(), rearCameraId, false);
                                percentTv.setText(t("Linterna • Apagada", "Flashlight • Off"));
                            } else {
                                torchOnState = true;
                                currentTorchLevel = segment;
                                if (!ApiCompat.turnOnTorchWithStrength(getCameraManager(), rearCameraId, segment)) {
                                    ApiCompat.setTorchModeSafe(getCameraManager(), rearCameraId, true);
                                }
                                int pct = Math.round((segment * 100f) / Math.max(1, torchMaxLevel));
                                percentTv.setText(t("Linterna • ", "Flashlight • ") + pct + "%");
                            }
                        }
                    });
                    modalColumn.addView(verticalSlider, new LinearLayout.LayoutParams(dp(110), dp(280)));
                    percentTv.setText(torchOnState
                            ? (t("Linterna • ", "Flashlight • ") + Math.round((currentTorchLevel * 100f) / torchMaxLevel) + "%")
                            : t("Linterna • Apagada", "Flashlight • Off"));
                } else {
                    torchFallbackBtn = new TextView(ctx);
                    torchFallbackBtn.setGravity(Gravity.CENTER);
                    torchFallbackBtn.setTextSize(34f);
                    torchFallbackBtn.setClipToOutline(true);
                    torchFallbackBtn.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            torchOnState = !torchOnState;
                            ApiCompat.setTorchModeSafe(getCameraManager(), rearCameraId, torchOnState);
                            refreshSingleLevelTorchUi();
                        }
                    });
                    modalColumn.addView(torchFallbackBtn, new LinearLayout.LayoutParams(dp(136), dp(136)));
                    refreshSingleLevelTorchUi();
                }
                return;
            }

            if (type == TYPE_BRIGHTNESS) {
                float curFrac = readBrightnessFraction();
                verticalSlider = new VerticalGlassControlView(ctx, cfg, density, 0, false);
                verticalSlider.setVectorIcon(VectorIconDrawable.ICON_SUN, true);
                verticalSlider.setFraction(curFrac);
                verticalSlider.setListener(new VerticalGlassControlView.OnValueListener() {
                    @Override
                    public void onValueChanged(float fraction, int segment) {
                        writeBrightnessFraction(fraction);
                        percentTv.setText(t("Brillo • ", "Brightness • ") + Math.round(fraction * 100f) + "%");
                    }
                });
                percentTv.setText(t("Brillo • ", "Brightness • ") + Math.round(curFrac * 100f) + "%");
                modalColumn.addView(verticalSlider, new LinearLayout.LayoutParams(dp(110), dp(280)));
                buildBrightnessFooterButtons();
                return;
            }

            // TYPE_VOLUME
            float volFrac = readMediaVolumeFraction();
            verticalSlider = new VerticalGlassControlView(ctx, cfg, density, 0, false);
            verticalSlider.setVectorIcon(VectorIconDrawable.ICON_VOL_HIGH, false);
            verticalSlider.setFraction(volFrac);
            verticalSlider.setListener(new VerticalGlassControlView.OnValueListener() {
                @Override
                public void onValueChanged(float fraction, int segment) {
                    writeMediaVolumeFraction(fraction);
                    percentTv.setText(t("Volumen • ", "Volume • ") + Math.round(fraction * 100f) + "%");
                }
            });
            percentTv.setText(t("Volumen • ", "Volume • ") + Math.round(volFrac * 100f) + "%");
            modalColumn.addView(verticalSlider, new LinearLayout.LayoutParams(dp(110), dp(280)));
            buildVolumeFooterButtons();
        }

        private void refreshSingleLevelTorchUi() {
            if (torchFallbackBtn == null) return;
            torchFallbackBtn.setText("🔦");
            torchFallbackBtn.setTextColor(torchOnState ? 0xFF070B12 : Color.WHITE);
            torchFallbackBtn.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(
                    cfg, dp(68), !torchOnState));
            if (torchOnState) {
                android.graphics.drawable.GradientDrawable activeGlow = new android.graphics.drawable.GradientDrawable();
                activeGlow.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                activeGlow.setColor(0xF2FFF8E1);
                activeGlow.setStroke(dp(2), 0xFFFFD54F);
                torchFallbackBtn.setBackground(activeGlow);
            }
            percentTv.setText(torchOnState
                    ? t("Linterna • Encendida", "Flashlight • On")
                    : t("Linterna • Apagada", "Flashlight • Off"));
        }

        private void buildBrightnessFooterButtons() {
            LinearLayout row = makeFooterRow();
            final View[] darkRefs = new View[2];
            addFooterAction(row, VectorIconDrawable.ICON_DARK_MODE, t("Modo Oscuro", "Dark Mode"), isDarkModeActive(), darkRefs, new Runnable() {
                @Override
                public void run() {
                    boolean next = !isDarkModeActive();
                    toggleDarkMode(next);
                    updateFooterCircle(darkRefs[0], next, VectorIconDrawable.ICON_DARK_MODE);
                }
            });

            final View[] nightRefs = new View[2];
            addFooterAction(row, VectorIconDrawable.ICON_NIGHT_LIGHT, t("Luz Nocturna", "Night Light"), isNightLightActive(), nightRefs, new Runnable() {
                @Override
                public void run() {
                    boolean next = !isNightLightActive();
                    toggleNightLight(next);
                    updateFooterCircle(nightRefs[0], next, VectorIconDrawable.ICON_NIGHT_LIGHT);
                }
            });

            final View[] autoRefs = new View[2];
            addFooterAction(row, VectorIconDrawable.ICON_AUTO_BRIGHT, t("Brillo Auto", "Auto"), isAutoBrightnessActive(), autoRefs, new Runnable() {
                @Override
                public void run() {
                    boolean next = !isAutoBrightnessActive();
                    toggleAutoBrightness(next);
                    updateFooterCircle(autoRefs[0], next, VectorIconDrawable.ICON_AUTO_BRIGHT);
                }
            });
        }

        private void buildVolumeFooterButtons() {
            LinearLayout row = makeFooterRow();
            final AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);

            final View[] muteRefs = new View[2];
            boolean muted = isMediaMuted(am);
            int muteIcon = muted ? VectorIconDrawable.ICON_VOL_MUTE : VectorIconDrawable.ICON_VOL_HIGH;
            addFooterAction(row, muteIcon, t("Silenciar", "Mute"), muted, muteRefs, new Runnable() {
                @Override
                public void run() {
                    if (am != null) {
                        try {
                            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0);
                        } catch (Throwable ignored) {}
                    }
                    boolean nowMuted = isMediaMuted(am);
                    int nextIcon = nowMuted ? VectorIconDrawable.ICON_VOL_MUTE : VectorIconDrawable.ICON_VOL_HIGH;
                    updateFooterCircle(muteRefs[0], nowMuted, nextIcon);
                    float f = readMediaVolumeFraction();
                    if (verticalSlider != null) {
                        verticalSlider.setVectorIcon(nextIcon, false);
                        verticalSlider.setFraction(f);
                    }
                    percentTv.setText(t("Volumen • ", "Volume • ") + Math.round(f * 100f) + "%");
                }
            });

            final View[] ringRefs = new View[2];
            boolean ringNormal = am != null && am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
            addFooterAction(row, VectorIconDrawable.ICON_RINGER, t("Tono / Notif.", "Ring / Notif."), ringNormal, ringRefs, new Runnable() {
                @Override
                public void run() {
                    if (am != null) {
                        try {
                            int cur = am.getRingerMode();
                            int nextMode = (cur == AudioManager.RINGER_MODE_NORMAL)
                                    ? AudioManager.RINGER_MODE_VIBRATE
                                    : AudioManager.RINGER_MODE_NORMAL;
                            am.setRingerMode(nextMode);
                            updateFooterCircle(ringRefs[0], nextMode == AudioManager.RINGER_MODE_NORMAL, VectorIconDrawable.ICON_RINGER);
                        } catch (Throwable ignored) {}
                    }
                }
            });

            final View[] alarmRefs = new View[2];
            addFooterAction(row, VectorIconDrawable.ICON_ALARM, t("Alarma / Más", "Alarm / More"), false, alarmRefs, new Runnable() {
                @Override
                public void run() {
                    if (am != null) {
                        try {
                            am.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI);
                        } catch (Throwable ignored) {}
                    }
                    dismiss(true);
                }
            });
        }

        private LinearLayout makeFooterRow() {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = dp(24);
            modalColumn.addView(row, rLp);
            return row;
        }

        private void addFooterAction(
                LinearLayout row,
                int vectorIconType,
                String label,
                boolean activeState,
                View[] outRefs,
                final Runnable onClick) {
            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.leftMargin = dp(6);
            cLp.rightMargin = dp(6);
            row.addView(col, cLp);

            ImageView circleBtn = new ImageView(ctx);
            circleBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            int pad = dp(15);
            circleBtn.setPadding(pad, pad, pad, pad);
            circleBtn.setClipToOutline(true);
            updateFooterCircle(circleBtn, activeState, vectorIconType);
            circleBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try { v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); } catch (Throwable ignored) {}
                    onClick.run();
                }
            });
            col.addView(circleBtn, new LinearLayout.LayoutParams(dp(58), dp(58)));
            outRefs[0] = circleBtn;

            TextView lbl = new TextView(ctx);
            lbl.setText(label);
            lbl.setTextColor(0xDDFFFFFF);
            lbl.setTextSize(11f);
            lbl.setGravity(Gravity.CENTER);
            lbl.setPadding(0, dp(6), 0, 0);
            col.addView(lbl);
            outRefs[1] = lbl;
        }

        private void updateFooterCircle(View v, boolean activeState, int vectorIconType) {
            if (!(v instanceof ImageView)) return;
            ImageView iv = (ImageView) v;
            int iconColor;
            if (activeState) {
                android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
                gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                gd.setColor(0xF5FFFFFF);
                iv.setBackground(gd);
                iconColor = 0xFF070B12;
            } else {
                iv.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(cfg, dp(29), true));
                iconColor = Color.WHITE;
            }
            iv.setImageDrawable(new VectorIconDrawable(vectorIconType, iconColor));
        }

        private void installBackdropDismissGestures() {
            overlayBackdrop.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent ev) {
                    int a = ev.getActionMasked();
                    if (a == MotionEvent.ACTION_DOWN) {
                        dismissDownY = ev.getRawY();
                        return true;
                    } else if (a == MotionEvent.ACTION_UP) {
                        float dy = ev.getRawY() - dismissDownY;
                        if (dy > dp(52) || Math.abs(dy) < dp(16)) {
                            dismiss(true);
                        }
                        return true;
                    }
                    return false;
                }
            });
        }

        void show() {
            try {
                for (int i = 0; i < hostRoot.getChildCount(); i++) {
                    View c = hostRoot.getChildAt(i);
                    if (c != null && !Boolean.TRUE.equals(c.getTag(TAG_OVERLAY_ROOT))) {
                        dimmedSiblings.add(c);
                        c.animate().alpha(0.25f).scaleX(0.95f).scaleY(0.95f)
                                .setDuration(220L).setInterpolator(new DecelerateInterpolator()).start();
                    }
                }
                hostRoot.addView(overlayBackdrop, new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                overlayBackdrop.bringToFront();

                MotionDirector.animateModalEnter(modalColumn, overlayBackdrop);
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("expanded_overlay_show", "type=" + type, t);
            }
        }

        void dismiss(boolean animate) {
            if (closing) return;
            closing = true;
            boolean instant = !animate || MotionDirector.areAnimationsDisabled(ctx);
            for (View c : dimmedSiblings) {
                try {
                    if (instant) {
                        c.setAlpha(1f);
                        c.setScaleX(1f);
                        c.setScaleY(1f);
                    } else {
                        c.animate().alpha(1f).scaleX(1f).scaleY(1f)
                                .setDuration(200L)
                                .setInterpolator(new DecelerateInterpolator()).start();
                    }
                } catch (Throwable ignored) {}
            }
            if (instant) {
                removeSelf();
                return;
            }
            MotionDirector.animateModalExit(modalColumn, overlayBackdrop, new Runnable() {
                @Override
                public void run() {
                    removeSelf();
                }
            });
        }

        private void removeSelf() {
            try {
                if (overlayBackdrop.getParent() instanceof ViewGroup) {
                    ((ViewGroup) overlayBackdrop.getParent()).removeView(overlayBackdrop);
                }
            } catch (Throwable ignored) {}
        }

        private CameraManager getCameraManager() {
            try {
                return (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            } catch (Throwable ignored) {
                return null;
            }
        }

        private void initCameraTorchInfo() {
            CameraManager cm = getCameraManager();
            if (cm == null) return;
            try {
                for (String id : cm.getCameraIdList()) {
                    CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                    Boolean hasFlash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                    if (Boolean.TRUE.equals(hasFlash)
                            && facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                        rearCameraId = id;
                        torchMaxLevel = ApiCompat.getTorchMaxLevel(cm, id);
                        currentTorchLevel = Math.max(1, torchMaxLevel / 2);
                        break;
                    }
                }
            } catch (Throwable ignored) {}
        }

        private float readBrightnessFraction() {
            try {
                int cur = Settings.System.getInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
                return Math.max(0.02f, Math.min(1f, cur / 255f));
            } catch (Throwable ignored) {
                return 0.5f;
            }
        }

        private void writeBrightnessFraction(float fraction) {
            int val = Math.max(2, Math.min(255, Math.round(fraction * 255f)));
            try {
                Settings.System.putInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, val);
            } catch (Throwable ignored) {}
        }

        private float readMediaVolumeFraction() {
            try {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                    return am.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max;
                }
            } catch (Throwable ignored) {}
            return 0.5f;
        }

        private void writeMediaVolumeFraction(float fraction) {
            try {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(0, Math.min(max, Math.round(fraction * max))), 0);
                }
            } catch (Throwable ignored) {}
        }

        private boolean isMediaMuted(AudioManager am) {
            if (am == null) return false;
            try {
                return am.isStreamMute(AudioManager.STREAM_MUSIC) || am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private boolean isDarkModeActive() {
            return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
        }

        private void toggleDarkMode(boolean enableDark) {
            try {
                UiModeManager umm = (UiModeManager) ctx.getSystemService(Context.UI_MODE_SERVICE);
                if (umm != null) {
                    umm.setNightMode(enableDark ? UiModeManager.MODE_NIGHT_YES : UiModeManager.MODE_NIGHT_NO);
                    return;
                }
            } catch (Throwable ignored) {}
            try {
                Intent i = new Intent(Settings.ACTION_DISPLAY_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
            } catch (Throwable ignored) {}
        }

        private boolean isNightLightActive() {
            try {
                return Settings.Secure.getInt(ctx.getContentResolver(), "night_display_activated", 0) == 1;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private void toggleNightLight(boolean enable) {
            try {
                Object cdm = ctx.getSystemService("color_display");
                if (cdm != null) {
                    Method m = cdm.getClass().getMethod("setNightDisplayActivated", boolean.class);
                    m.invoke(cdm, enable);
                    return;
                }
            } catch (Throwable ignored) {}
            try {
                Settings.Secure.putInt(ctx.getContentResolver(), "night_display_activated", enable ? 1 : 0);
                return;
            } catch (Throwable ignored) {}
            try {
                Intent i = new Intent(Settings.ACTION_NIGHT_DISPLAY_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
            } catch (Throwable ignored) {}
        }

        private boolean isAutoBrightnessActive() {
            try {
                return Settings.System.getInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                        == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private void toggleAutoBrightness(boolean enable) {
            try {
                Settings.System.putInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        enable ? Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                                : Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            } catch (Throwable ignored) {}
        }
    }

    /** Slider vertical gigante de cristal líquido (radio semicircular exacto w * 0.5f, 0 GC en onDraw). */
    private static final class VerticalGlassControlView extends View {
        interface OnValueListener {
            void onValueChanged(float fraction, int segment);
        }

        private final LiquidGlassRenderer.Config cfg;
        private final float density;
        private final int segments;
        private final boolean segmentedTorch;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint divPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF boundsF = new RectF();
        private final RectF fillRect = new RectF();
        private final Path clipPath = new Path();

        private OnValueListener listener;
        private float fraction = 0.5f;
        private int lastSegment = -1;
        private String iconSymbol = "";
        private int vectorIconType = 0;
        private boolean rotateVectorWithFraction = false;
        private VectorIconDrawable darkVectorDrawable;
        private VectorIconDrawable lightVectorDrawable;

        VerticalGlassControlView(Context ctx, LiquidGlassRenderer.Config cfg, float density, int segments, boolean segmentedTorch) {
            super(ctx);
            this.cfg = cfg;
            this.density = density;
            this.segments = Math.max(0, segments);
            this.segmentedTorch = segmentedTorch;
            fillPaint.setColor(0xEDFFFFFF);
            divPaint.setColor(0x44070B12);
            divPaint.setStrokeWidth(Math.max(2f, 1.5f * density));
            iconPaint.setColor(0xFF0A1220);
            iconPaint.setTextAlign(Paint.Align.CENTER);
            iconPaint.setTextSize(28f * density);
            iconPaint.setTypeface(Typeface.DEFAULT_BOLD);
        }

        void setIconSymbol(String symbol) {
            this.iconSymbol = (symbol != null) ? symbol : "";
            this.vectorIconType = 0;
        }

        void setVectorIcon(int iconType, boolean rotateWithFraction) {
            this.vectorIconType = iconType;
            this.rotateVectorWithFraction = rotateWithFraction;
            this.darkVectorDrawable = new VectorIconDrawable(iconType, 0xFF0A1220);
            this.lightVectorDrawable = new VectorIconDrawable(iconType, Color.WHITE);
            this.iconSymbol = "";
            invalidate();
        }

        void setListener(OnValueListener l) {
            this.listener = l;
        }

        void setFraction(float f) {
            this.fraction = Math.max(0f, Math.min(1f, f));
            if (segmentedTorch && segments > 0) {
                lastSegment = Math.round(this.fraction * segments);
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 8f || h <= 8f) return;

            float radius = w * 0.5f;
            boundsF.set(0f, 0f, w, h);

            int save = canvas.save();
            clipPath.reset();
            clipPath.addRoundRect(boundsF, radius, radius, Path.Direction.CW);
            canvas.clipPath(clipPath);

            float fillTop = h * (1f - fraction);
            if (fraction > 0.01f) {
                fillRect.set(0f, fillTop, w, h);
                canvas.drawRect(fillRect, fillPaint);
            }

            if (segmentedTorch && segments > 1) {
                for (int i = 1; i < segments; i++) {
                    float y = h * (1f - (i / (float) segments));
                    canvas.drawLine(0f, y, w, y, divPaint);
                }
            }
            canvas.restoreToCount(save);

            LiquidGlassRenderer.drawGlassSurface(canvas, boundsF, radius, cfg, true);

            if (vectorIconType != 0 && darkVectorDrawable != null && lightVectorDrawable != null) {
                VectorIconDrawable icon = (fraction > 0.25f) ? darkVectorDrawable : lightVectorDrawable;
                int half = Math.round(20f * density);
                int cx = Math.round(w * 0.5f);
                int cy = Math.round(h - 42f * density);
                int iconSave = canvas.save();
                if (rotateVectorWithFraction) {
                    canvas.rotate(fraction * 180f, cx, cy);
                }
                icon.setBounds(cx - half, cy - half, cx + half, cy + half);
                icon.draw(canvas);
                canvas.restoreToCount(iconSave);
            } else if (!iconSymbol.isEmpty()) {
                iconPaint.setColor(fraction > 0.25f ? 0xFF0A1220 : Color.WHITE);
                int iconSave = canvas.save();
                float cx = w * 0.5f;
                float cy = h - 42f * density;
                canvas.drawText(iconSymbol, cx, cy + 10f * density, iconPaint);
                canvas.restoreToCount(iconSave);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int a = event.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE || a == MotionEvent.ACTION_UP) {
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                float h = Math.max(1f, getHeight());
                float rawFrac = Math.max(0f, Math.min(1f, 1f - (event.getY() / h)));
                int seg = (segmentedTorch && segments > 0) ? Math.round(rawFrac * segments) : 0;
                if (segmentedTorch && segments > 0) {
                    this.fraction = seg / (float) segments;
                    if (seg != lastSegment) {
                        lastSegment = seg;
                        try { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); } catch (Throwable ignored) {}
                        if (listener != null) listener.onValueChanged(this.fraction, seg);
                    }
                } else {
                    this.fraction = rawFrac;
                    if (listener != null) listener.onValueChanged(this.fraction, 0);
                }
                invalidate();
                return true;
            }
            return super.onTouchEvent(event);
        }
    }
}

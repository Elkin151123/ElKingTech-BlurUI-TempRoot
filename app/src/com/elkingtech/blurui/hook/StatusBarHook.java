package com.elkingtech.blurui.hook;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.elkingtech.blurui.BlurPrefs;
import com.elkingtech.blurui.diag.ElKingDiagLogger;
import com.elkingtech.blurui.statusbar.StatusBarIconDrawables.IosBatteryDrawable;
import com.elkingtech.blurui.statusbar.StatusBarIconDrawables.IosSignalDrawable;
import com.elkingtech.blurui.statusbar.StatusBarIconDrawables.IosWifiDrawable;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hooks aislados para iOS Status Bar (iOS 26 / iOS 27 + Lote 1) dentro de com.android.systemui.
 *
 * - Solo se instala cuando sb_enabled == true en BlurMainHook.handleLoadPackage.
 * - Cada sub-hook esta envuelto en try/catch (Throwable) con registro unico via ElKingDiagLogger.
 * - Cero IDs hexadecimales fijos: resuelve y cachea IDs via resources.getIdentifier(...).
 * - Respaldo/restauracion limpia en WeakHashMap al apagar cualquier sub-toggle en caliente.
 * - XSharedPreferences.reload() centralizado con throttle fuera de draw(Canvas).
 */
public final class StatusBarHook {
    private static final String SYSTEMUI_PKG = "com.android.systemui";
    private static final long RELOAD_INTERVAL_MS = 1500L;

    private static volatile boolean installed = false;
    private static XSharedPreferences prefs;
    private static VersionedSignatureCache sigCache;
    private static long lastReloadAt = 0L;

    // Configuracion viva (leida fuera de draw())
    private static volatile boolean sbEnabled = BlurPrefs.DEF_SB_ENABLED;
    private static volatile int sbIconStyle = BlurPrefs.DEF_SB_ICON_STYLE;
    private static volatile boolean sbSignalIos = BlurPrefs.DEF_SB_SIGNAL_IOS;
    private static volatile boolean sbWifiIos = BlurPrefs.DEF_SB_WIFI_IOS;
    private static volatile boolean sbBatteryIos = BlurPrefs.DEF_SB_BATTERY_IOS;
    private static volatile int sbBatIos26PctMode = BlurPrefs.DEF_SB_BAT_IOS26_PCT_MODE;
    private static volatile int sbBtMode = BlurPrefs.DEF_SB_BT_MODE;
    private static volatile boolean sbHideNetSpeed = BlurPrefs.DEF_SB_HIDE_NET_SPEED;
    private static volatile int sbNotifMode = BlurPrefs.DEF_SB_NOTIF_MODE;
    private static volatile boolean sbClockIos = BlurPrefs.DEF_SB_CLOCK_IOS;
    private static volatile int sbClockSizePct = BlurPrefs.DEF_SB_CLOCK_SIZE_PCT;
    private static volatile int sbClockLetterSpacing = BlurPrefs.DEF_SB_CLOCK_LETTER_SPACING;
    private static volatile int sbClockWeight = BlurPrefs.DEF_SB_CLOCK_WEIGHT;
    // Lote 2
    private static volatile String sbHiddenSlotsRaw = BlurPrefs.DEF_SB_HIDDEN_SLOTS;
    private static volatile Set<String> sbHiddenSlotsSet = Collections.emptySet();
    private static volatile boolean sbHideMobileType = BlurPrefs.DEF_SB_HIDE_MOBILE_TYPE;
    private static volatile boolean sbHideIoArrows = BlurPrefs.DEF_SB_HIDE_IO_ARROWS;
    private static volatile boolean sbPrivacyDotIos = BlurPrefs.DEF_SB_PRIVACY_DOT_IOS;
    private static volatile int sbSidePaddingDp = BlurPrefs.DEF_SB_SIDE_PADDING_DP;
    private static volatile int sbIconScalePct = BlurPrefs.DEF_SB_ICON_SCALE_PCT;

    // Estado Bluetooth y reloj en memoria (sin IPC ni esperar cambio de minuto)
    private static volatile WeakReference<Object> btControllerRef = new WeakReference<>(null);
    private static volatile boolean btConnectedCached = false;
    private static volatile WeakReference<TextView> clockViewRef = new WeakReference<>(null);

    // IDs dinamicos cacheados (0 = pendiente, -1 = no existe en esta ROM)
    private static volatile int idMobileSignal = 0;
    private static volatile int idMobileSignalSecond = 0;
    private static volatile int idVsimMobileSignal = 0;
    private static volatile int idWifiSignal = 0;
    private static volatile int idBatteryIcon = 0;
    private static volatile int idBatteryChargingIcon = 0;
    private static volatile int idBatteryRemainingIcon = 0;
    private static volatile int idStatusIconArea = 0;
    private static volatile int idAodNotifContainer = 0;
    private static volatile int idMobileType = 0;
    private static volatile int idMobileTypeContainer = 0;
    private static volatile int idImsIndicator = 0;
    private static volatile int idImsIndicatorOld = 0;
    private static volatile int idImsFirst = 0;
    private static volatile int idImsSecond = 0;
    private static volatile int idWifiIn = 0;
    private static volatile int idWifiOut = 0;
    private static volatile int idMobileIn = 0;
    private static volatile int idMobileOut = 0;
    private static volatile int idStatusBarContents = 0;
    private static volatile int idStartSideContent = 0;
    private static volatile int idEndSideContent = 0;
    private static volatile int idSystemIcons = 0;
    private static volatile boolean idsResolved = false;

    // Respaldos y referencias vivas para restauracion y refresco inmediato en caliente
    private static final WeakHashMap<ImageView, Drawable> origDrawables = new WeakHashMap<>();
    private static final WeakHashMap<View, Integer> origVisibility = new WeakHashMap<>();
    private static final WeakHashMap<View, Integer> viewTintCache = new WeakHashMap<>();
    private static final WeakHashMap<View, Integer> origMaxIcons = new WeakHashMap<>();
    private static final WeakHashMap<View, Integer> origPaddingLeft = new WeakHashMap<>();
    private static final WeakHashMap<TextView, Float> origClockSizePx = new WeakHashMap<>();
    private static final WeakHashMap<TextView, Float> origClockSpacing = new WeakHashMap<>();
    private static final WeakHashMap<TextView, String> origClockFeatures = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> batteryViews = new WeakHashMap<>();
    private static final WeakHashMap<ImageView, Drawable> lastSignalIncoming = new WeakHashMap<>();
    private static final WeakHashMap<ImageView, Drawable> lastWifiIncoming = new WeakHashMap<>();
    private static final WeakHashMap<ImageView, Integer> lastResIdMap = new WeakHashMap<>();
    private static final ConcurrentHashMap<Integer, String> resNameCache = new ConcurrentHashMap<>();
    private static final WeakHashMap<Drawable, Integer> drawableLevelMap = new WeakHashMap<>();
    private static final WeakHashMap<Drawable, WeakReference<ImageView>> origSignalDrawableToIv = new WeakHashMap<>();
    private static final ThreadLocal<Integer> lastThreadMobileLevel = new ThreadLocal<>();
    private static final WeakHashMap<View, Boolean> netRateViews = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> btIconViews = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> secSlotIconViews = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> mobileTypeViews = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> ioArrowViews = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> privacyChips = new WeakHashMap<>();
    private static final WeakHashMap<View, Drawable> origChipBg = new WeakHashMap<>();
    private static final WeakHashMap<View, int[]> origChipPad = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> layoutRootViews = new WeakHashMap<>();
    private static final WeakHashMap<View, int[]> origBarPaddingLR = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> scaledViews = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> notifContainers = new WeakHashMap<>();
    private static final String TAG_IOS_PRIV_DOT = "elking_ios_priv_dot";
    private static final ConcurrentHashMap<String, Field> fieldCache = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> inHookGuard = new ThreadLocal<>();

    private StatusBarHook() {}

    public static synchronized void install(
            ClassLoader cl, XSharedPreferences sharedPrefs, VersionedSignatureCache cache) {
        if (installed || cl == null) return;
        installed = true;
        prefs = sharedPrefs;
        sigCache = cache;
        reloadPrefs(true);

        ElKingDiagLogger.logHookResult("StatusBarHook_Init", true,
                "style=" + sbIconStyle + " sig=" + sbSignalIos + " wifi=" + sbWifiIos
                        + " bat=" + sbBatteryIos + " bt=" + sbBtMode
                        + " hideSpd=" + sbHideNetSpeed + " notif=" + sbNotifMode
                        + " clock=" + sbClockIos + " mobType=" + sbHideMobileType
                        + " io=" + sbHideIoArrows + " privDot=" + sbPrivacyDotIos
                        + " pad=" + sbSidePaddingDp + " scale=" + sbIconScalePct
                        + " slots=" + sbHiddenSlotsRaw);

        hookDarkChanged(cl);
        hookImageViewPipeline(cl);
        hookBatteryMeterViews(cl);
        hookBluetoothController(cl);
        hookBluetoothSlotVisibility(cl);
        hookNetworkRateView(cl);
        hookNotificationIconContainer(cl);
        hookClock(cl);
        hookStatusBarLayoutGeometry(cl);
        hookPrivacyChip(cl);
    }

    private static void reloadPrefs(boolean force) {
        long now = SystemClock.uptimeMillis();
        if (!force && (now - lastReloadAt) < RELOAD_INTERVAL_MS) {
            return;
        }
        lastReloadAt = now;
        if (prefs == null) return;
        try {
            prefs.reload();
            boolean prevEnabled = sbEnabled;
            int prevStyle = sbIconStyle;
            boolean prevSig = sbSignalIos;
            boolean prevWifi = sbWifiIos;
            boolean prevBat = sbBatteryIos;
            int prevBat26 = sbBatIos26PctMode;
            int prevBt = sbBtMode;
            boolean prevHideSpd = sbHideNetSpeed;
            int prevNotif = sbNotifMode;
            boolean prevClockIos = sbClockIos;
            int prevClockSize = sbClockSizePct;
            int prevClockLs = sbClockLetterSpacing;
            int prevClockW = sbClockWeight;
            String prevSlotsRaw = sbHiddenSlotsRaw;
            boolean prevHideMobType = sbHideMobileType;
            boolean prevHideIo = sbHideIoArrows;
            boolean prevPrivDot = sbPrivacyDotIos;
            int prevSidePad = sbSidePaddingDp;
            int prevScalePct = sbIconScalePct;

            sbEnabled = prefs.getBoolean(BlurPrefs.KEY_SB_ENABLED, BlurPrefs.DEF_SB_ENABLED);
            int st = prefs.getInt(BlurPrefs.KEY_SB_ICON_STYLE, BlurPrefs.DEF_SB_ICON_STYLE);
            sbIconStyle = (st == BlurPrefs.SB_STYLE_IOS_27)
                    ? BlurPrefs.SB_STYLE_IOS_27
                    : BlurPrefs.SB_STYLE_IOS_26;
            sbSignalIos = prefs.getBoolean(BlurPrefs.KEY_SB_SIGNAL_IOS, BlurPrefs.DEF_SB_SIGNAL_IOS);
            sbWifiIos = prefs.getBoolean(BlurPrefs.KEY_SB_WIFI_IOS, BlurPrefs.DEF_SB_WIFI_IOS);
            sbBatteryIos = prefs.getBoolean(BlurPrefs.KEY_SB_BATTERY_IOS, BlurPrefs.DEF_SB_BATTERY_IOS);
            sbBatIos26PctMode = clampInt(
                    prefs.getInt(BlurPrefs.KEY_SB_BAT_IOS26_PCT_MODE, BlurPrefs.DEF_SB_BAT_IOS26_PCT_MODE), 0, 2);
            sbBtMode = clampInt(
                    prefs.getInt(BlurPrefs.KEY_SB_BT_MODE, BlurPrefs.DEF_SB_BT_MODE), 0, 2);
            sbHideNetSpeed = prefs.getBoolean(BlurPrefs.KEY_SB_HIDE_NET_SPEED, BlurPrefs.DEF_SB_HIDE_NET_SPEED);
            sbNotifMode = clampInt(
                    prefs.getInt(BlurPrefs.KEY_SB_NOTIF_MODE, BlurPrefs.DEF_SB_NOTIF_MODE), 0, 2);
            sbClockIos = prefs.getBoolean(BlurPrefs.KEY_SB_CLOCK_IOS, BlurPrefs.DEF_SB_CLOCK_IOS);
            sbClockSizePct = clampInt(
                    prefs.getInt(BlurPrefs.KEY_SB_CLOCK_SIZE_PCT, BlurPrefs.DEF_SB_CLOCK_SIZE_PCT), 85, 120);
            sbClockLetterSpacing = clampInt(
                    prefs.getInt(BlurPrefs.KEY_SB_CLOCK_LETTER_SPACING, BlurPrefs.DEF_SB_CLOCK_LETTER_SPACING), -4, 4);
            sbClockWeight = clampInt(
                    prefs.getInt(BlurPrefs.KEY_SB_CLOCK_WEIGHT, BlurPrefs.DEF_SB_CLOCK_WEIGHT), 400, 700);
            String rawSlots = prefs.getString(BlurPrefs.KEY_SB_HIDDEN_SLOTS, BlurPrefs.DEF_SB_HIDDEN_SLOTS);
            sbHiddenSlotsRaw = (rawSlots != null) ? rawSlots.trim() : "";
            if (!sbHiddenSlotsRaw.equals(prevSlotsRaw) || force) {
                sbHiddenSlotsSet = parseHiddenSlots(sbHiddenSlotsRaw);
            }
            sbHideMobileType = prefs.getBoolean(BlurPrefs.KEY_SB_HIDE_MOBILE_TYPE, BlurPrefs.DEF_SB_HIDE_MOBILE_TYPE);
            sbHideIoArrows = prefs.getBoolean(BlurPrefs.KEY_SB_HIDE_IO_ARROWS, BlurPrefs.DEF_SB_HIDE_IO_ARROWS);
            sbPrivacyDotIos = prefs.getBoolean(BlurPrefs.KEY_SB_PRIVACY_DOT_IOS, BlurPrefs.DEF_SB_PRIVACY_DOT_IOS);
            sbSidePaddingDp = clampInt(
                    prefs.getInt(BlurPrefs.KEY_SB_SIDE_PADDING_DP, BlurPrefs.DEF_SB_SIDE_PADDING_DP), -8, 16);
            sbIconScalePct = clampInt(
                    prefs.getInt(BlurPrefs.KEY_SB_ICON_SCALE_PCT, BlurPrefs.DEF_SB_ICON_SCALE_PCT), 85, 125);

            if (!force) {
                boolean enabledChanged = (prevEnabled != sbEnabled);
                if (enabledChanged || prevStyle != sbIconStyle || prevSig != sbSignalIos) {
                    refreshCachedSignals();
                }
                if (enabledChanged || prevStyle != sbIconStyle || prevWifi != sbWifiIos) {
                    refreshCachedWifis();
                }
                if (enabledChanged || prevStyle != sbIconStyle || prevBat != sbBatteryIos
                        || prevBat26 != sbBatIos26PctMode) {
                    refreshCachedBatteries();
                }
                if (enabledChanged || prevBt != sbBtMode) {
                    refreshCachedBluetoothIcons();
                }
                if (enabledChanged || !sbHiddenSlotsRaw.equals(prevSlotsRaw)) {
                    refreshCachedSecSlotIcons();
                }
                if (enabledChanged || prevHideMobType != sbHideMobileType || prevHideIo != sbHideIoArrows) {
                    refreshCachedMobileExtras();
                }
                if (enabledChanged || prevPrivDot != sbPrivacyDotIos) {
                    refreshCachedPrivacyChips();
                }
                if (enabledChanged || prevSidePad != sbSidePaddingDp || prevScalePct != sbIconScalePct) {
                    refreshCachedLayoutViews();
                }
                if (enabledChanged || prevHideSpd != sbHideNetSpeed) {
                    refreshCachedNetRates();
                }
                if (enabledChanged || prevNotif != sbNotifMode) {
                    refreshCachedNotifContainers();
                }
                if (enabledChanged || prevClockIos != sbClockIos
                        || prevClockSize != sbClockSizePct
                        || prevClockLs != sbClockLetterSpacing
                        || prevClockW != sbClockWeight) {
                    refreshCachedClock();
                }
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_reload_prefs", "StatusBarHook", t);
        }
    }

    private static int clampInt(int v, int min, int max) {
        return v < min ? min : (v > max ? max : v);
    }

    private static void ensureIds(View view) {
        if (idsResolved || view == null) return;
        try {
            if (view.getContext() == null) return;
            String pkg = view.getContext().getPackageName();
            if (!SYSTEMUI_PKG.equals(pkg)) return;
            Resources res = view.getResources();
            if (res == null) return;
            if (idMobileSignal <= 0) idMobileSignal = resolveId(res, "mobile_signal");
            if (idMobileSignalSecond <= 0) idMobileSignalSecond = resolveId(res, "mobile_signal_second");
            if (idVsimMobileSignal <= 0) idVsimMobileSignal = resolveId(res, "vsim_mobile_signal");
            if (idWifiSignal <= 0) idWifiSignal = resolveId(res, "wifi_signal");
            if (idBatteryIcon <= 0) idBatteryIcon = resolveId(res, "battery_icon");
            if (idBatteryChargingIcon <= 0) idBatteryChargingIcon = resolveId(res, "battery_charging_icon");
            if (idBatteryRemainingIcon <= 0) idBatteryRemainingIcon = resolveId(res, "batteryRemainingIcon");
            if (idStatusIconArea <= 0) idStatusIconArea = resolveId(res, "status_icon_area");
            if (idAodNotifContainer <= 0) idAodNotifContainer = resolveId(res, "aod_notification_icon_container");
            if (idMobileType <= 0) idMobileType = resolveId(res, "mobile_type");
            if (idMobileTypeContainer <= 0) idMobileTypeContainer = resolveId(res, "mobile_type_container");
            if (idImsIndicator <= 0) idImsIndicator = resolveId(res, "ims_indicator");
            if (idImsIndicatorOld <= 0) idImsIndicatorOld = resolveId(res, "ims_indicator_old");
            if (idImsFirst <= 0) idImsFirst = resolveId(res, "ims_indicator_first");
            if (idImsSecond <= 0) idImsSecond = resolveId(res, "ims_indicator_second");
            if (idWifiIn <= 0) idWifiIn = resolveId(res, "wifi_in");
            if (idWifiOut <= 0) idWifiOut = resolveId(res, "wifi_out");
            if (idMobileIn <= 0) idMobileIn = resolveId(res, "mobile_in");
            if (idMobileOut <= 0) idMobileOut = resolveId(res, "mobile_out");
            if (idStatusBarContents <= 0) idStatusBarContents = resolveId(res, "status_bar_contents");
            if (idStartSideContent <= 0) idStartSideContent = resolveId(res, "status_bar_start_side_content");
            if (idEndSideContent <= 0) idEndSideContent = resolveId(res, "status_bar_end_side_content");
            if (idSystemIcons <= 0) idSystemIcons = resolveId(res, "system_icons");
            if (idBatteryIcon > 0 && idBatteryChargingIcon > 0 && idMobileSignal > 0 && idWifiSignal > 0) {
                idsResolved = true;
                ElKingDiagLogger.logHookResult("StatusBarHook_Ids", true,
                        "mob=" + idMobileSignal + " mob2=" + idMobileSignalSecond
                                + " wifi=" + idWifiSignal + " bat=" + idBatteryIcon
                                + " chg=" + idBatteryChargingIcon + " area=" + idStatusIconArea);
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_resolve_ids", "getIdentifier", t);
        }
    }

    private static int resolveId(Resources res, String name) {
        int id = res.getIdentifier(name, "id", SYSTEMUI_PKG);
        return id > 0 ? id : -1;
    }

    private static boolean isSignalId(int id) {
        if (id <= 0) return false;
        return id == idMobileSignal || id == idMobileSignalSecond || id == idVsimMobileSignal;
    }

    private static boolean isWifiId(int id) {
        return id > 0 && id == idWifiSignal;
    }

    private static boolean isMobileTypeId(int id) {
        if (id <= 0) return false;
        return id == idMobileType || id == idMobileTypeContainer
                || id == idImsIndicator || id == idImsIndicatorOld
                || id == idImsFirst || id == idImsSecond;
    }

    private static boolean isIoArrowId(int id) {
        if (id <= 0) return false;
        return id == idWifiIn || id == idWifiOut || id == idMobileIn || id == idMobileOut;
    }

    private static Set<String> parseHiddenSlots(String csv) {
        if (csv == null || csv.isEmpty()) return Collections.emptySet();
        HashSet<String> set = new HashSet<>();
        String[] parts = csv.split(",");
        for (String p : parts) {
            String t = p.trim();
            if (t.isEmpty()) continue;
            set.add(t);
            if ("airplane".equals(t)) {
                set.add("ts_status_bar_airplane");
            } else if ("ethernet".equals(t)) {
                set.add("ts_status_bar_ethernet");
            }
        }
        return set.isEmpty() ? Collections.<String>emptySet() : Collections.unmodifiableSet(set);
    }

    private static boolean isSlotHidden(String slot) {
        if (!sbEnabled || slot == null || slot.isEmpty()) return false;
        if ("bluetooth".equals(slot)) return shouldHideBluetoothIcon();
        Set<String> set = sbHiddenSlotsSet;
        return !set.isEmpty() && set.contains(slot);
    }

    private static boolean isInQsHeader(View v) {
        if (v == null) return false;
        View cur = v;
        int depth = 0;
        while (cur != null && depth < 14) {
            String clsName = cur.getClass().getSimpleName();
            if (clsName.contains("ShadeHeader") || clsName.contains("QSPanel")
                    || clsName.contains("QuickStatusBarHeader")
                    || clsName.contains("CombinedShadeHeaders")
                    || clsName.contains("FakeStatusBarView")
                    || clsName.contains("QsQuickStatusBarIconContainer")
                    || clsName.contains("TrControlCenterHeader")) {
                return true;
            }
            int id = cur.getId();
            if (id > 0) {
                try {
                    String name = cur.getResources().getResourceEntryName(id);
                    if ("layoutBattery".equals(name)
                            || "start_side_container_second".equals(name)
                            || "end_side_container".equals(name)
                            || "shade_header_system_icons".equals(name)
                            || "qs_status_icons".equals(name)) {
                        return true;
                    }
                } catch (Throwable ignored) {}
            }
            ViewParent p = cur.getParent();
            cur = (p instanceof View) ? (View) p : null;
            depth++;
        }
        return false;
    }

    private static boolean isInCollapsedStatusBar(View v) {
        if (v == null) return false;
        if (idAodNotifContainer > 0 && v.getId() == idAodNotifContainer) {
            return false;
        }
        View cur = v;
        int depth = 0;
        while (cur != null && depth < 14) {
            int curId = cur.getId();
            if (idAodNotifContainer > 0 && curId == idAodNotifContainer) {
                return false;
            }
            if (idStatusIconArea > 0 && curId == idStatusIconArea) {
                return true;
            }
            String clsName = cur.getClass().getSimpleName();
            if ("StatusBarStartSideLayout".equals(clsName)
                    || "PhoneStatusBarView".equals(clsName)) {
                return true;
            }
            if (clsName.contains("ShadeHeader") || clsName.contains("QSPanel")
                    || clsName.contains("QuickStatusBarHeader") || clsName.contains("KeyguardStatusBar")) {
                return false;
            }
            ViewParent p = cur.getParent();
            cur = (p instanceof View) ? (View) p : null;
            depth++;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Hook 1: Tinte dinamico claro/oscuro (ArrayList<Rect> confirmado en X6855)
    // -------------------------------------------------------------------------
    private static void hookDarkChanged(ClassLoader cl) {
        String[] viewCandidates = new String[]{
                "com.android.systemui.battery.TrBatteryMeterView",
                "com.android.systemui.battery.BatteryMeterView",
                "com.android.systemui.statusbar.pipeline.mobile.ui.view.StatusBarMobileView",
                "com.android.systemui.statusbar.pipeline.mobile.ui.view.ModernStatusBarMobileView",
                "com.android.systemui.statusbar.pipeline.wifi.ui.view.ModernStatusBarWifiView"
        };
        for (final String clsName : viewCandidates) {
            try {
                Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
                if (cls == null) continue;
                try {
                    XposedBridge.hookAllMethods(
                            cls,
                            "onDarkChanged",
                            new XC_MethodHook() {
                                @Override
                                protected void afterHookedMethod(MethodHookParam param) {
                                    try {
                                        if (!(param.thisObject instanceof View)) return;
                                        if (param.args == null || param.args.length != 3
                                                || !(param.args[1] instanceof Float)
                                                || !(param.args[2] instanceof Integer)) {
                                            return;
                                        }
                                        View v = (View) param.thisObject;
                                        int tint = (Integer) param.args[2];
                                        float darkIntensity = (Float) param.args[1];
                                        int resolvedTint = (tint != 0)
                                                ? tint
                                                : (darkIntensity > 0.5f ? 0xFF0A0D12 : Color.WHITE);
                                        synchronized (viewTintCache) {
                                            viewTintCache.put(v, resolvedTint);
                                        }
                                        reloadPrefs(false);
                                        ensureIds(v);
                                        propagateTintToDescendants(v, resolvedTint);
                                    } catch (Throwable t) {
                                        ElKingDiagLogger.logFailureOnce("sb_dark_cb_" + clsName, clsName, t);
                                    }
                                }
                            });
                } catch (Throwable t) {
                    ElKingDiagLogger.logFailureOnce("sb_dark_hook_" + clsName, clsName, t);
                }
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("sb_dark_hook_" + clsName, clsName, t);
            }
        }
    }

    private static void propagateTintToDescendants(View v, int tint) {
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            int n = vg.getChildCount();
            for (int i = 0; i < n; i++) {
                View c = vg.getChildAt(i);
                if (c instanceof ImageView) {
                    Drawable d = ((ImageView) c).getDrawable();
                    if (d instanceof IosSignalDrawable) {
                        ((IosSignalDrawable) d).setStyle(sbIconStyle);
                        ((IosSignalDrawable) d).setTintColor(tint);
                    } else if (d instanceof IosWifiDrawable) {
                        ((IosWifiDrawable) d).setStyle(sbIconStyle);
                        ((IosWifiDrawable) d).setTintColor(tint);
                    } else if (d instanceof IosBatteryDrawable) {
                        ((IosBatteryDrawable) d).setStyle(sbIconStyle);
                        ((IosBatteryDrawable) d).setTintColor(tint);
                    }
                } else if (c instanceof ViewGroup) {
                    propagateTintToDescendants(c, tint);
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Hook 2: ImageView.setImageDrawable / setImageTintList
    // -------------------------------------------------------------------------
    private static void hookImageViewPipeline(ClassLoader cl) {
        try {
            XposedBridge.hookAllMethods(
                    ImageView.class,
                    "setImageDrawable",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (Boolean.TRUE.equals(inHookGuard.get())) return;
                            try {
                                if (param.args == null || param.args.length != 1
                                        || (param.args[0] != null && !(param.args[0] instanceof Drawable))) {
                                    return;
                                }
                                ImageView iv = (ImageView) param.thisObject;
                                if (iv == null) return;
                                int id = iv.getId();
                                if (id <= 0) return;

                                ensureIds(iv);
                                boolean isSig = isSignalId(id);
                                boolean isWifi = isWifiId(id);
                                if (!isSig && !isWifi) return;

                                reloadPrefs(false);
                                Drawable incoming = (Drawable) param.args[0];

                                if (!sbEnabled || (isSig && !sbSignalIos) || (isWifi && !sbWifiIos)) {
                                    restoreOriginalDrawable(iv);
                                    return;
                                }

                                if (incoming != null
                                        && !(incoming instanceof IosSignalDrawable)
                                        && !(incoming instanceof IosWifiDrawable)) {
                                    synchronized (origDrawables) {
                                        origDrawables.put(iv, incoming);
                                    }
                                    if (isSig) {
                                        synchronized (lastSignalIncoming) {
                                            lastSignalIncoming.put(iv, incoming);
                                        }
                                        if (incoming.getClass().getSimpleName().contains("SignalDrawable")) {
                                            synchronized (origSignalDrawableToIv) {
                                                origSignalDrawableToIv.put(incoming, new WeakReference<>(iv));
                                            }
                                        }
                                    } else {
                                        synchronized (lastWifiIncoming) {
                                            lastWifiIncoming.put(iv, incoming);
                                        }
                                    }
                                } else {
                                    if (isSig) {
                                        synchronized (lastSignalIncoming) {
                                            if (!lastSignalIncoming.containsKey(iv)) lastSignalIncoming.put(iv, null);
                                        }
                                    } else {
                                        synchronized (lastWifiIncoming) {
                                            if (!lastWifiIncoming.containsKey(iv)) lastWifiIncoming.put(iv, null);
                                        }
                                    }
                                }

                                int tint = resolveCurrentTint(iv);
                                if (isSig) {
                                    applyIosSignal(iv, incoming, tint);
                                } else {
                                    applyIosWifi(iv, incoming, tint);
                                }
                            } catch (Throwable t) {
                                ElKingDiagLogger.logFailureOnce("sb_iv_drawable", "setImageDrawable", t);
                            }
                        }
                    });
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_hook_set_drawable", "ImageView", t);
        }

        try {
            XposedBridge.hookAllMethods(
                    ImageView.class,
                    "setImageTintList",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (Boolean.TRUE.equals(inHookGuard.get())) return;
                            try {
                                if (param.args == null || param.args.length != 1
                                        || (param.args[0] != null && !(param.args[0] instanceof ColorStateList))) {
                                    return;
                                }
                                ImageView iv = (ImageView) param.thisObject;
                                if (iv == null) return;
                                int id = iv.getId();
                                if (id <= 0) return;
                                ensureIds(iv);
                                if (!isSignalId(id) && !isWifiId(id) && id != idBatteryIcon) return;

                                ColorStateList csl = (ColorStateList) param.args[0];
                                if (csl == null) return;
                                int tint = csl.getDefaultColor();
                                synchronized (viewTintCache) {
                                    viewTintCache.put(iv, tint);
                                }
                                Drawable d = iv.getDrawable();
                                if (d instanceof IosSignalDrawable) {
                                    ((IosSignalDrawable) d).setTintColor(tint);
                                } else if (d instanceof IosWifiDrawable) {
                                    ((IosWifiDrawable) d).setTintColor(tint);
                                } else if (d instanceof IosBatteryDrawable) {
                                    ((IosBatteryDrawable) d).setTintColor(tint);
                                }
                            } catch (Throwable t) {
                                ElKingDiagLogger.logFailureOnce("sb_iv_tint", "setImageTintList", t);
                            }
                        }
                    });
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_hook_set_tint", "ImageView", t);
        }

        // Hook ImageView.setImageResource para capturar nombres de recursos estaticos (Wi-Fi / Senal XOS)
        try {
            XposedBridge.hookAllMethods(ImageView.class, "setImageResource", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(inHookGuard.get())) return;
                    try {
                        if (param.args == null || param.args.length != 1
                                || !(param.args[0] instanceof Integer)) {
                            return;
                        }
                        ImageView iv = (ImageView) param.thisObject;
                        if (iv == null) return;
                        int id = iv.getId();
                        if (id <= 0) return;
                        ensureIds(iv);
                        if (!isSignalId(id) && !isWifiId(id)) return;
                        int resId = (Integer) param.args[0];
                        synchronized (lastResIdMap) {
                            lastResIdMap.put(iv, resId);
                        }
                    } catch (Throwable ignored) {}
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(inHookGuard.get())) return;
                    try {
                        if (param.args == null || param.args.length != 1
                                || !(param.args[0] instanceof Integer)) {
                            return;
                        }
                        ImageView iv = (ImageView) param.thisObject;
                        if (iv == null) return;
                        int id = iv.getId();
                        if (id <= 0) return;
                        ensureIds(iv);
                        boolean isSig = isSignalId(id);
                        boolean isWifi = isWifiId(id);
                        if (!isSig && !isWifi) return;
                        reloadPrefs(false);
                        if (!sbEnabled || (isSig && !sbSignalIos) || (isWifi && !sbWifiIos)) {
                            return;
                        }
                        int tint = resolveCurrentTint(iv);
                        Drawable cur = iv.getDrawable();
                        if (isSig) {
                            applyIosSignal(iv, cur, tint);
                        } else {
                            applyIosWifi(iv, cur, tint);
                        }
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("sb_iv_res", "setImageResource", t);
                    }
                }
            });
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_hook_set_res", "ImageView", t);
        }

        // Hook ImageView.setImageLevel para iconos de nivel dinamico
        try {
            XposedBridge.hookAllMethods(ImageView.class, "setImageLevel", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(inHookGuard.get())) return;
                    try {
                        if (param.args == null || param.args.length != 1
                                || !(param.args[0] instanceof Integer)) {
                            return;
                        }
                        ImageView iv = (ImageView) param.thisObject;
                        if (iv == null) return;
                        int id = iv.getId();
                        if (id <= 0) return;
                        ensureIds(iv);
                        boolean isSig = isSignalId(id);
                        boolean isWifi = isWifiId(id);
                        if (!isSig && !isWifi) return;
                        reloadPrefs(false);
                        if (!sbEnabled || (isSig && !sbSignalIos) || (isWifi && !sbWifiIos)) {
                            return;
                        }
                        int lvl = (Integer) param.args[0];
                        Drawable inc = isSig ? lastSignalIncoming.get(iv) : lastWifiIncoming.get(iv);
                        if (inc != null) {
                            synchronized (drawableLevelMap) {
                                drawableLevelMap.put(inc, lvl);
                            }
                        }
                        int tint = resolveCurrentTint(iv);
                        if (isSig) {
                            applyIosSignal(iv, inc, tint);
                        } else {
                            applyIosWifi(iv, inc, tint);
                        }
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("sb_iv_lvl", "setImageLevel", t);
                    }
                }
            });
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_hook_set_lvl", "ImageView", t);
        }

        // Hook View.setContentDescription: IconViewBinder suele actualizar la descripcion despues de setImageResource
        try {
            XposedBridge.hookAllMethods(View.class, "setContentDescription", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(inHookGuard.get())) return;
                    if (!(param.thisObject instanceof ImageView)) return;
                    try {
                        ImageView iv = (ImageView) param.thisObject;
                        int id = iv.getId();
                        if (id <= 0) return;
                        ensureIds(iv);
                        boolean isSig = isSignalId(id);
                        boolean isWifi = isWifiId(id);
                        if (!isSig && !isWifi) return;
                        reloadPrefs(false);
                        if (!sbEnabled || (isSig && !sbSignalIos) || (isWifi && !sbWifiIos)) {
                            return;
                        }
                        int tint = resolveCurrentTint(iv);
                        Drawable inc = isSig ? lastSignalIncoming.get(iv) : lastWifiIncoming.get(iv);
                        if (isSig) {
                            applyIosSignal(iv, inc, tint);
                        } else {
                            applyIosWifi(iv, inc, tint);
                        }
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("sb_iv_desc", "setContentDescription", t);
                    }
                }
            });
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_hook_set_desc", "View", t);
        }

        // Hook MobileSignalIcons (TranSystemUI): captura nivel real desde SignalIconModel
        try {
            Class<?> msiCls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.pipeline.mobile.ui.MobileSignalIcons", cl);
            if (msiCls != null) {
                try {
                    XposedBridge.hookAllMethods(msiCls, "getNewSignalDrawable", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (param.args == null || param.args.length < 2 || param.args[1] == null) return;
                                int level = extractSignalModelLevel(param.args[1]);
                                if (level >= 0) {
                                    lastThreadMobileLevel.set(level);
                                    Object res = param.getResult();
                                    if (res instanceof Drawable) {
                                        synchronized (drawableLevelMap) {
                                            drawableLevelMap.put((Drawable) res, level);
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable t) {
                    ElKingDiagLogger.logFailureOnce("sb_msi_new_sig", "getNewSignalDrawable", t);
                }
                try {
                    XposedBridge.hookAllMethods(msiCls, "getSignalDrawableRes", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (param.args == null || param.args.length < 1 || param.args[0] == null) return;
                                int level = extractSignalModelLevel(param.args[0]);
                                if (level >= 0) {
                                    lastThreadMobileLevel.set(level);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                } catch (Throwable t) {
                    ElKingDiagLogger.logFailureOnce("sb_msi_sig_res", "getSignalDrawableRes", t);
                }
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_msi_hook", "MobileSignalIcons", t);
        }

        // Hook SignalDrawable.onLevelChange (compatibilidad AOSP API 33-36)
        try {
            Class<?> sdCls = XposedHelpers.findClassIfExists(
                    "com.android.settingslib.graph.SignalDrawable", cl);
            if (sdCls != null) {
                XposedBridge.hookAllMethods(sdCls, "onLevelChange", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (Boolean.TRUE.equals(inHookGuard.get())) return;
                        try {
                            if (!(param.thisObject instanceof Drawable)) return;
                            Drawable d = (Drawable) param.thisObject;
                            WeakReference<ImageView> ref;
                            synchronized (origSignalDrawableToIv) {
                                ref = origSignalDrawableToIv.get(d);
                            }
                            if (ref == null) return;
                            ImageView iv = ref.get();
                            if (iv == null) return;
                            reloadPrefs(false);
                            if (!sbEnabled || !sbSignalIos) return;
                            applyIosSignal(iv, d, resolveCurrentTint(iv));
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_sd_level", "SignalDrawable", t);
        }
    }

    private static int extractSignalModelLevel(Object model) {
        if (model == null) return -1;
        try {
            Object val = XposedHelpers.callMethod(model, "getLevel");
            if (val instanceof Integer) return (Integer) val;
        } catch (Throwable ignored) {}
        return readIntField(model, "level", -1);
    }

    private static String getCachedResEntryName(View v, Integer resId) {
        if (v == null || resId == null || resId <= 0) return null;
        String cached = resNameCache.get(resId);
        if (cached != null) return cached;
        try {
            String name = v.getResources().getResourceEntryName(resId);
            if (name != null) {
                resNameCache.put(resId, name);
                return name;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void applyIosSignal(ImageView iv, Drawable incoming, int tint) {
        try {
            CharSequence desc = iv.getContentDescription();
            Integer resId;
            synchronized (lastResIdMap) {
                resId = lastResIdMap.get(iv);
            }
            String resName = getCachedResEntryName(iv, resId);
            Drawable refIncoming = (incoming instanceof IosSignalDrawable) ? lastSignalIncoming.get(iv) : incoming;
            int level = decodeSignalLevel(refIncoming, resName, desc);
            boolean noService = isNoServiceDesc(desc)
                    || (resName != null && (resName.contains("no_sim") || resName.contains("no_service")))
                    || (refIncoming != null && refIncoming.getLevel() < 0);
            boolean airplane = isAirplaneDesc(desc)
                    || (resName != null && resName.contains("airplane"));

            Drawable cur = iv.getDrawable();
            IosSignalDrawable sig = (cur instanceof IosSignalDrawable)
                    ? (IosSignalDrawable) cur
                    : new IosSignalDrawable(iv.getResources().getDisplayMetrics().density);
            sig.updateState(sbIconStyle, level, noService, airplane, tint);
            setDrawableSafe(iv, sig);
        } finally {
            lastThreadMobileLevel.remove();
        }
    }

    private static void applyIosWifi(ImageView iv, Drawable incoming, int tint) {
        CharSequence desc = iv.getContentDescription();
        Integer resId;
        synchronized (lastResIdMap) {
            resId = lastResIdMap.get(iv);
        }
        String resName = getCachedResEntryName(iv, resId);
        Drawable refIncoming = (incoming instanceof IosWifiDrawable) ? lastWifiIncoming.get(iv) : incoming;
        boolean noInternet = isNoInternetDesc(desc)
                || (resName != null && resName.contains("no_internet"));
        boolean connected = !isDisconnectedWifiDesc(desc)
                && (resName == null || !resName.contains("wifi_off"));
        int level = decodeWifiLevel(refIncoming, resName, desc, connected);

        Drawable cur = iv.getDrawable();
        IosWifiDrawable wifi = (cur instanceof IosWifiDrawable)
                ? (IosWifiDrawable) cur
                : new IosWifiDrawable(iv.getResources().getDisplayMetrics().density);
        wifi.updateState(sbIconStyle, level, connected, noInternet, tint);
        setDrawableSafe(iv, wifi);
    }

    // -------------------------------------------------------------------------
    // Hook 3: Bateria (TrBatteryMeterView y BatteryMeterView) + respiro ~1dp
    // -------------------------------------------------------------------------
    private static void hookBatteryMeterViews(ClassLoader cl) {
        String[] batClasses = new String[]{
                "com.android.systemui.battery.TrBatteryMeterView",
                "com.android.systemui.battery.BatteryMeterView"
        };
        String[] triggerMethods = new String[]{
                "updatePercentText",
                "updatePercentTextLegacy",
                "updateShowPercent",
                "updateShowPercentLegacy",
                "updateChargingBolt",
                "onChargingUEventStateChanged",
                "onPowerSaveChanged",
                "onDarkChanged",
                "updateColors",
                "scaleBatteryMeterViews",
                "onAttachedToWindow",
                "onLayout"
        };

        for (final String clsName : batClasses) {
            try {
                Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
                if (cls == null) continue;
                for (String mName : triggerMethods) {
                    try {
                        XposedBridge.hookAllMethods(cls, mName, new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                if (Boolean.TRUE.equals(inHookGuard.get())) return;
                                try {
                                    if (!(param.thisObject instanceof View)) return;
                                    updateBatteryView((View) param.thisObject);
                                } catch (Throwable t) {
                                    ElKingDiagLogger.logFailureOnce("sb_bat_update_" + clsName, mName, t);
                                }
                            }
                        });
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("sb_bat_hook_" + clsName, clsName, t);
            }
        }

        // Hook getChargeIcon() en TrBatteryMeterView: cuando devuelve 0, updateChargingBolt() remueve mChargingBolt
        try {
            Class<?> trBatCls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.battery.TrBatteryMeterView", cl);
            if (trBatCls != null) {
                XposedBridge.hookAllMethods(trBatCls, "getChargeIcon", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            reloadPrefs(false);
                            if (sbEnabled && sbBatteryIos) {
                                param.setResult(0);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
                // Evita que TrBatteryMeterView.onLayout oculte la bateria de QS si mChildTotalWidth difiere 1-3px
                XposedBridge.hookAllMethods(trBatCls, "startAnimation$3", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            if (!sbEnabled || !sbBatteryIos) return;
                            if (!(param.thisObject instanceof View)) return;
                            if (param.args == null || param.args.length != 1
                                    || !Boolean.FALSE.equals(param.args[0])) {
                                return;
                            }
                            View bv = (View) param.thisObject;
                            boolean isQs = (idBatteryRemainingIcon > 0 && bv.getId() == idBatteryRemainingIcon)
                                    || isInQsHeader(bv);
                            if (isQs) {
                                param.args[0] = Boolean.TRUE;
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_bat_charge_icon", "getChargeIcon", t);
        }
    }

    private static void updateBatteryView(View batteryView) {
        reloadPrefs(false);
        ensureIds(batteryView);
        synchronized (batteryViews) {
            batteryViews.put(batteryView, Boolean.TRUE);
        }

        ImageView iconView = findBatteryIconView(batteryView);
        if (iconView == null) return;

        View chargingIcon = (idBatteryChargingIcon > 0) ? batteryView.findViewById(idBatteryChargingIcon) : null;
        ImageView chargingBoltField = readField(batteryView, "mChargingBolt", ImageView.class);
        TextView percentView = readField(batteryView, "mBatteryPercentView", TextView.class);

        if (!sbEnabled || !sbBatteryIos) {
            restoreOriginalDrawable(iconView);
            restoreOriginalVisibility(chargingIcon);
            if (chargingBoltField != null && chargingBoltField != chargingIcon) {
                restoreOriginalVisibility(chargingBoltField);
            }
            try {
                XposedHelpers.callMethod(batteryView, "updateChargingBolt");
            } catch (Throwable ignored) {}
            restoreOriginalVisibility(percentView);
            restoreDirectBatteryTextViewsVisibility(batteryView);
            restoreOriginalPaddingLeft(batteryView);
            return;
        }

        boolean isQsBattery = (idBatteryRemainingIcon > 0 && batteryView.getId() == idBatteryRemainingIcon)
                || isInQsHeader(batteryView);

        // En QS NO agregamos padding extra para que TrBatteryMeterView.onMeasure no supere getWidth()
        if (isQsBattery) {
            restoreOriginalPaddingLeft(batteryView);
        } else {
            // Respiro discreto ~1dp entre Wi-Fi y bateria cuando esta en la barra
            applySmallLeftPadding(batteryView, Math.round(batteryView.getResources().getDisplayMetrics().density * 1f));
        }

        Drawable cur = iconView.getDrawable();
        if (cur != null && !(cur instanceof IosBatteryDrawable)) {
            synchronized (origDrawables) {
                origDrawables.put(iconView, cur);
            }
        }

        int level = readIntField(batteryView, "mLevel", 100);
        boolean charging = readBoolField(batteryView, "mPluggedIn", false);
        boolean powerSave = readBoolField(batteryView, "mPowerSaveEnabled", false);
        int textColor = readIntField(batteryView, "mTextColor", 0);
        int nonAdaptedSingle = readIntField(batteryView, "mNonAdaptedSingleToneColor", 0);
        int tint = (textColor != 0)
                ? textColor
                : (nonAdaptedSingle != 0 ? nonAdaptedSingle : resolveCurrentTint(batteryView));
        if (isQsBattery && tint == 0) {
            tint = Color.WHITE;
        }
        if (isQsBattery) {
            if (batteryView.getAlpha() < 0.99f) {
                batteryView.setAlpha(1f);
            }
            if (batteryView.getTranslationX() != 0f) {
                batteryView.setTranslationX(0f);
            }
            iconView.setAlpha(1f);
            iconView.setImageAlpha(255);
        }
        boolean qsPercentHasText = (percentView != null
                && percentView.getText() != null
                && percentView.getText().length() > 0);

        boolean drawPercentInside;
        boolean drawPercentSide = false;
        if (sbIconStyle == BlurPrefs.SB_STYLE_IOS_27) {
            // iOS 27 siempre dibuja el porcentaje interno en la capsula solida (sin duplicado en QS)
            drawPercentInside = true;
            if (percentView != null) {
                saveAndSetVisibility(percentView, View.GONE);
            }
            setDirectBatteryTextViewsVisibility(batteryView, View.GONE);
        } else {
            // iOS 26: 0 = Sin %, 1 = Dentro, 2 = Al lado (nunca duplicado en QS)
            if (sbBatIos26PctMode == BlurPrefs.SB_BAT_PCT_INSIDE) {
                drawPercentInside = true;
                if (percentView != null) {
                    saveAndSetVisibility(percentView, View.GONE);
                }
                setDirectBatteryTextViewsVisibility(batteryView, View.GONE);
            } else if (sbBatIos26PctMode == BlurPrefs.SB_BAT_PCT_SIDE) {
                drawPercentInside = false;
                TextView targetTv = (percentView != null) ? percentView : findFirstDirectTextView(batteryView);
                if (targetTv != null) {
                    String targetTxt = level + "%";
                    if (targetTv.getText() == null || !targetTxt.contentEquals(targetTv.getText())) {
                        targetTv.setText(targetTxt);
                    }
                    targetTv.setTextColor(tint);
                    inHookGuard.set(Boolean.TRUE);
                    try {
                        targetTv.setVisibility(View.VISIBLE);
                    } finally {
                        inHookGuard.set(Boolean.FALSE);
                    }
                } else {
                    drawPercentSide = true;
                }
            } else {
                drawPercentInside = false;
                if (isQsBattery) {
                    restoreOriginalVisibility(percentView);
                    restoreDirectBatteryTextViewsVisibility(batteryView);
                } else {
                    if (percentView != null) {
                        saveAndSetVisibility(percentView, View.GONE);
                    }
                    setDirectBatteryTextViewsVisibility(batteryView, View.GONE);
                }
            }
        }

        if (chargingIcon != null) {
            saveAndSetVisibility(chargingIcon, View.GONE);
        }
        if (chargingBoltField != null && chargingBoltField != chargingIcon) {
            saveAndSetVisibility(chargingBoltField, View.GONE);
        }

        IosBatteryDrawable bat = (cur instanceof IosBatteryDrawable)
                ? (IosBatteryDrawable) cur
                : new IosBatteryDrawable(batteryView.getResources().getDisplayMetrics().density);
        bat.updateState(sbIconStyle, level, charging, powerSave, drawPercentInside, drawPercentSide, tint);
        setDrawableSafe(iconView, bat);

        if (isQsBattery && batteryView.getWidth() > 0) {
            ViewParent p = batteryView.getParent();
            float pAlpha = (p instanceof View) ? ((View) p).getAlpha() : -1f;
            float pTx = (p instanceof View) ? ((View) p).getTranslationX() : -1f;
            ElKingDiagLogger.logHookResult("SB_Bat_QS", true,
                    "lvl=" + level + " chg=" + charging
                            + " tint=0x" + Integer.toHexString(tint)
                            + " bvVis=" + batteryView.getVisibility()
                            + " bvA=" + batteryView.getAlpha()
                            + " bvTx=" + batteryView.getTranslationX()
                            + " bvWH=" + batteryView.getWidth() + "x" + batteryView.getHeight()
                            + " icVis=" + iconView.getVisibility()
                            + " icA=" + iconView.getAlpha()
                            + " icImgA=" + iconView.getImageAlpha()
                            + " icWH=" + iconView.getWidth() + "x" + iconView.getHeight()
                            + " pA=" + pAlpha + " pTx=" + pTx);
        }
    }

    // -------------------------------------------------------------------------
    // Hook 4: Bluetooth en memoria (TrBluetoothControllerImpl / BluetoothControllerImpl)
    // -------------------------------------------------------------------------
    private static void hookBluetoothController(ClassLoader cl) {
        String[] btClasses = new String[]{
                "com.android.systemui.statusbar.policy.TrBluetoothControllerImpl",
                "com.android.systemui.statusbar.policy.BluetoothControllerImpl"
        };
        for (final String clsName : btClasses) {
            try {
                Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
                if (cls == null) continue;
                XposedBridge.hookAllConstructors(cls, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        btControllerRef = new WeakReference<>(param.thisObject);
                        refreshBluetoothConnectedCache(param.thisObject);
                    }
                });
                String[] events = new String[]{
                        "updateConnected",
                        "onConnectionStateChanged",
                        "onActiveDeviceChanged",
                        "onBluetoothStateChanged"
                };
                for (String ev : events) {
                    try {
                        XposedBridge.hookAllMethods(cls, ev, new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                btControllerRef = new WeakReference<>(param.thisObject);
                                refreshBluetoothConnectedCache(param.thisObject);
                                refreshCachedBluetoothIcons();
                            }
                        });
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("sb_bt_ctrl_" + clsName, clsName, t);
            }
        }
    }

    private static void refreshBluetoothConnectedCache(Object ctrl) {
        if (ctrl == null) return;
        try {
            Object res = XposedHelpers.callMethod(ctrl, "isBluetoothConnected");
            if (res instanceof Boolean && (Boolean) res) {
                btConnectedCached = true;
                return;
            }
        } catch (Throwable ignored) {}
        try {
            Object devList = readField(ctrl, "mConnectedDevices", ArrayList.class);
            if (devList instanceof ArrayList && !((ArrayList<?>) devList).isEmpty()) {
                btConnectedCached = true;
                return;
            }
        } catch (Throwable ignored) {}
        try {
            int state = readIntField(ctrl, "mConnectionState", 0);
            btConnectedCached = (state == 2 /* STATE_CONNECTED */);
        } catch (Throwable ignored) {}
    }

    private static boolean shouldHideBluetoothIcon() {
        if (!sbEnabled || sbBtMode == BlurPrefs.SB_BT_NATIVE) return false;
        if (sbBtMode == BlurPrefs.SB_BT_HIDDEN) return true;
        // Modo "Solo conectado": leer estado fresco desde WeakReference si existe
        Object ctrl = btControllerRef.get();
        if (ctrl != null) {
            refreshBluetoothConnectedCache(ctrl);
        }
        return !btConnectedCached;
    }

    private static void hookBluetoothSlotVisibility(ClassLoader cl) {
        try {
            Class<?> cls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.StatusBarIconView", cl);
            if (cls == null) return;
            XposedBridge.hookAllMethods(cls, "isIconVisible", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(inHookGuard.get())) return;
                    try {
                        if (!(param.thisObject instanceof View)) return;
                        View v = (View) param.thisObject;
                        String slot = readField(v, "mSlot", String.class);
                        if (slot == null || slot.isEmpty()) return;
                        if ("bluetooth".equals(slot)) {
                            synchronized (btIconViews) {
                                btIconViews.put(v, Boolean.TRUE);
                            }
                        } else {
                            synchronized (secSlotIconViews) {
                                secSlotIconViews.put(v, Boolean.TRUE);
                            }
                        }
                        reloadPrefs(false);
                        if (isSlotHidden(slot)) {
                            param.setResult(Boolean.FALSE);
                        }
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("sb_bt_is_vis", "isIconVisible", t);
                    }
                }
            });
            XposedBridge.hookAllMethods(cls, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(inHookGuard.get())) return;
                    try {
                        if (!(param.thisObject instanceof View)) return;
                        View v = (View) param.thisObject;
                        String slot = readField(v, "mSlot", String.class);
                        if (slot == null || slot.isEmpty()) return;
                        if ("bluetooth".equals(slot)) {
                            synchronized (btIconViews) {
                                btIconViews.put(v, Boolean.TRUE);
                            }
                        } else {
                            synchronized (secSlotIconViews) {
                                secSlotIconViews.put(v, Boolean.TRUE);
                            }
                        }
                        reloadPrefs(false);
                        if (isSlotHidden(slot)) {
                            saveAndSetVisibility(v, View.GONE);
                        }
                    } catch (Throwable ignored) {}
                }
            });
            XposedBridge.hookAllMethods(cls, "setVisibleState", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(inHookGuard.get())) return;
                    try {
                        if (!(param.thisObject instanceof View)) return;
                        View v = (View) param.thisObject;
                        String slot = readField(v, "mSlot", String.class);
                        if (slot == null || slot.isEmpty()) return;
                        if ("bluetooth".equals(slot)) {
                            synchronized (btIconViews) {
                                btIconViews.put(v, Boolean.TRUE);
                            }
                        } else {
                            synchronized (secSlotIconViews) {
                                secSlotIconViews.put(v, Boolean.TRUE);
                            }
                        }
                        reloadPrefs(false);
                        if (isSlotHidden(slot) && param.args.length > 0 && param.args[0] instanceof Integer) {
                            param.args[0] = 2; // STATE_HIDDEN
                        }
                    } catch (Throwable ignored) {}
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(inHookGuard.get())) return;
                    try {
                        if (!(param.thisObject instanceof View)) return;
                        View v = (View) param.thisObject;
                        String slot = readField(v, "mSlot", String.class);
                        if (slot == null || slot.isEmpty()) return;
                        if ("bluetooth".equals(slot)) {
                            synchronized (btIconViews) {
                                btIconViews.put(v, Boolean.TRUE);
                            }
                        } else {
                            synchronized (secSlotIconViews) {
                                secSlotIconViews.put(v, Boolean.TRUE);
                            }
                        }
                        reloadPrefs(false);
                        if (isSlotHidden(slot)) {
                            saveAndSetVisibility(v, View.GONE);
                        } else if ("bluetooth".equals(slot) || !sbHiddenSlotsSet.isEmpty()) {
                            restoreOriginalVisibility(v);
                        }
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("sb_bt_vis_state", "setVisibleState", t);
                    }
                }
            });
            XposedBridge.hookAllMethods(View.class, "setVisibility", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(inHookGuard.get())) return;
                    try {
                        if (param.args == null || param.args.length != 1
                                || !(param.args[0] instanceof Integer)) {
                            return;
                        }
                        Object obj = param.thisObject;
                        if (!(obj instanceof View)) return;
                        int reqVis = (Integer) param.args[0];
                        if (reqVis != View.VISIBLE) return;

                        View v = (View) obj;
                        // 1. Rayo blanco nativo de carga (idBatteryChargingIcon o mChargingBolt de TrBaseBatteryMeterView)
                        if (sbEnabled && sbBatteryIos) {
                            if (idBatteryChargingIcon > 0 && v.getId() == idBatteryChargingIcon) {
                                param.args[0] = View.GONE;
                                return;
                            }
                            ViewParent boltParent = v.getParent();
                            if (boltParent != null) {
                                String bpn = boltParent.getClass().getSimpleName();
                                if ("TrBatteryMeterView".equals(bpn) || "BatteryMeterView".equals(bpn)) {
                                    ImageView bolt = readField(boltParent, "mChargingBolt", ImageView.class);
                                    if (bolt != null && bolt == v) {
                                        param.args[0] = View.GONE;
                                        return;
                                    }
                                }
                            }
                        }
                        // 2. TextView de % nativo en QS cuando iOS dibuja % dentro de la capsula
                        if (sbEnabled && sbBatteryIos && v instanceof TextView
                                && (sbIconStyle == BlurPrefs.SB_STYLE_IOS_27
                                    || sbBatIos26PctMode == BlurPrefs.SB_BAT_PCT_INSIDE)) {
                            ViewParent p = v.getParent();
                            if (p != null) {
                                String pn = p.getClass().getSimpleName();
                                if ("TrBatteryMeterView".equals(pn) || "BatteryMeterView".equals(pn)) {
                                    param.args[0] = View.GONE;
                                    return;
                                }
                            }
                        }

                        int vid = v.getId();
                        if (vid > 0) {
                            ensureIds(v);
                            // 3. Tipo de red 4G/5G/VoLTE/IMS (solo barra superior, conserva operador en QS)
                            if (isMobileTypeId(vid)) {
                                if (!isInQsHeader(v)) {
                                    synchronized (mobileTypeViews) {
                                        mobileTypeViews.put(v, Boolean.TRUE);
                                    }
                                    if (sbEnabled && sbHideMobileType) {
                                        synchronized (origVisibility) {
                                            if (!origVisibility.containsKey(v)) {
                                                origVisibility.put(v, View.VISIBLE);
                                            }
                                        }
                                        param.args[0] = View.GONE;
                                        return;
                                    }
                                }
                            } else if (isIoArrowId(vid)) {
                                // 4. Flechas de subida/bajada en senal y Wi-Fi
                                synchronized (ioArrowViews) {
                                    ioArrowViews.put(v, Boolean.TRUE);
                                }
                                if (sbEnabled && sbHideIoArrows) {
                                    synchronized (origVisibility) {
                                        if (!origVisibility.containsKey(v)) {
                                            origVisibility.put(v, View.VISIBLE);
                                        }
                                    }
                                    param.args[0] = View.GONE;
                                    return;
                                }
                            }
                        }

                        String simple = v.getClass().getSimpleName();
                        if ("StatusBarIconView".equals(simple)) {
                            String slot = readField(v, "mSlot", String.class);
                            if (slot == null || slot.isEmpty()) return;
                            if ("bluetooth".equals(slot)) {
                                synchronized (btIconViews) {
                                    btIconViews.put(v, Boolean.TRUE);
                                }
                            } else {
                                synchronized (secSlotIconViews) {
                                    secSlotIconViews.put(v, Boolean.TRUE);
                                }
                            }
                            if (sbEnabled) {
                                reloadPrefs(false);
                                if (isSlotHidden(slot)) {
                                    synchronized (origVisibility) {
                                        if (!origVisibility.containsKey(v)) {
                                            origVisibility.put(v, View.VISIBLE);
                                        }
                                    }
                                    param.args[0] = View.GONE;
                                }
                            }
                        } else if ("StatusBarNetworkRateView".equals(simple)) {
                            synchronized (netRateViews) {
                                netRateViews.put(v, Boolean.TRUE);
                            }
                            if (sbEnabled && sbHideNetSpeed) {
                                reloadPrefs(false);
                                if (shouldHideNetRateView(v)) {
                                    param.args[0] = View.GONE;
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_bt_slot_hook", "StatusBarIconView", t);
        }
    }

    // -------------------------------------------------------------------------
    // Hook 5: Velocidad de red KB/S (solo barra superior, nunca QS)
    // -------------------------------------------------------------------------
    private static boolean shouldHideNetRateView(View v) {
        if (v == null || !sbEnabled || !sbHideNetSpeed) return false;
        Object loc = readField(v, "mLocation", Object.class);
        String locStr = (loc != null) ? loc.toString() : "";
        boolean isQsLoc = locStr.contains("QS");
        boolean inQsHdr = isInQsHeader(v);
        if (isQsLoc || inQsHdr) {
            ElKingDiagLogger.logHookResult("SB_NetRate_Eval", true,
                    "loc=" + (locStr.isEmpty() ? "null" : locStr) + " inQsHdr=" + inQsHdr);
            return false;
        }
        // Nunca ocultar antes de adjuntarse a la ventana ni antes de recibir setLocation(QS_NEW)
        if (locStr.isEmpty() && !v.isAttachedToWindow()) {
            return false;
        }
        ElKingDiagLogger.logHookResult("SB_NetRate_Eval", true,
                "loc=" + (locStr.isEmpty() ? "null" : locStr) + " inQsHdr=" + inQsHdr);
        return true;
    }

    private static void hookNetworkRateView(ClassLoader cl) {
        try {
            Class<?> cls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.StatusBarNetworkRateView", cl);
            if (cls == null) return;

            // 1. StatusIconDisplayable: isIconVisible() -> false en barra superior cuando se oculta KB/S
            try {
                XposedBridge.hookAllMethods(cls, "isIconVisible", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (Boolean.TRUE.equals(inHookGuard.get())) return;
                        try {
                            if (!(param.thisObject instanceof View)) return;
                            View v = (View) param.thisObject;
                            synchronized (netRateViews) {
                                netRateViews.put(v, Boolean.TRUE);
                            }
                            reloadPrefs(false);
                            if (shouldHideNetRateView(v)) {
                                param.setResult(Boolean.FALSE);
                            }
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("sb_net_rate_is_vis", "isIconVisible", t);
                        }
                    }
                });
            } catch (Throwable ignored) {}

            // 2. checkViewVisibleState(int) -> STATE_HIDDEN (2) en barra superior
            try {
                XposedBridge.hookAllMethods(cls, "checkViewVisibleState", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (Boolean.TRUE.equals(inHookGuard.get())) return;
                        try {
                            if (!(param.thisObject instanceof View)) return;
                            View v = (View) param.thisObject;
                            synchronized (netRateViews) {
                                netRateViews.put(v, Boolean.TRUE);
                            }
                            reloadPrefs(false);
                            if (shouldHideNetRateView(v)) {
                                param.setResult(2); // STATE_HIDDEN
                            }
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("sb_net_rate_chk_vis", "checkViewVisibleState", t);
                        }
                    }
                });
            } catch (Throwable ignored) {}

            // 3. setVisibleState(int / int, boolean) -> forzar STATE_HIDDEN (2)
            try {
                XposedBridge.hookAllMethods(cls, "setVisibleState", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (Boolean.TRUE.equals(inHookGuard.get())) return;
                        try {
                            if (!(param.thisObject instanceof View)) return;
                            View v = (View) param.thisObject;
                            synchronized (netRateViews) {
                                netRateViews.put(v, Boolean.TRUE);
                            }
                            reloadPrefs(false);
                            if (shouldHideNetRateView(v) && param.args.length > 0 && param.args[0] instanceof Integer) {
                                param.args[0] = 2; // STATE_HIDDEN
                            }
                        } catch (Throwable ignored) {}
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (Boolean.TRUE.equals(inHookGuard.get())) return;
                        try {
                            if (!(param.thisObject instanceof View)) return;
                            View v = (View) param.thisObject;
                            applyNetRateState(v);
                        } catch (Throwable t) {
                            ElKingDiagLogger.logFailureOnce("sb_net_rate_set_vis", "setVisibleState", t);
                        }
                    }
                });
            } catch (Throwable ignored) {}

            // 4. setNetworkRateState / updateNetworkViewState / setLocation / onAttachedToWindow
            String[] methods = new String[]{"setNetworkRateState", "updateNetworkViewState", "setLocation", "onAttachedToWindow"};
            for (final String mName : methods) {
                try {
                    XposedBridge.hookAllMethods(cls, mName, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (Boolean.TRUE.equals(inHookGuard.get())) return;
                            try {
                                if (!(param.thisObject instanceof View)) return;
                                View v = (View) param.thisObject;
                                ensureIds(v);
                                synchronized (netRateViews) {
                                    netRateViews.put(v, Boolean.TRUE);
                                }
                                reloadPrefs(false);
                                applyNetRateState(v);
                            } catch (Throwable t) {
                                ElKingDiagLogger.logFailureOnce("sb_net_rate_cb", mName, t);
                            }
                        }
                    });
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_net_rate_hook", "StatusBarNetworkRateView", t);
        }
    }

    private static void applyNetRateState(View v) {
        if (v == null) return;
        if (shouldHideNetRateView(v)) {
            saveAndSetVisibility(v, View.GONE);
            try {
                XposedHelpers.setIntField(v, "mVisibleState", 2);
            } catch (Throwable ignored) {}
        } else {
            Object loc = readField(v, "mLocation", Object.class);
            String locStr = (loc != null) ? loc.toString() : "";
            boolean isQs = locStr.contains("QS") || isInQsHeader(v);
            boolean hadSavedVis;
            synchronized (origVisibility) {
                hadSavedVis = origVisibility.containsKey(v);
            }
            if (hadSavedVis) {
                restoreOriginalVisibility(v);
            }
            if (isQs) {
                try {
                    XposedHelpers.setIntField(v, "mVisibleState", 0);
                } catch (Throwable ignored) {}
                if (v.getAlpha() < 0.95f) {
                    v.setAlpha(1f);
                }
                try {
                    v.setAnimationMatrix(null);
                } catch (Throwable ignored) {}
                try {
                    Field appearField = findFieldCached(v.getClass(), "mIconAppearAmount");
                    float appear = (appearField != null) ? appearField.getFloat(v) : 1.0f;
                    if (appear < 0.95f) {
                        inHookGuard.set(Boolean.TRUE);
                        try {
                            XposedHelpers.callMethod(v, "setIconAppearAmount", 1.0f);
                        } finally {
                            inHookGuard.set(Boolean.FALSE);
                        }
                    }
                } catch (Throwable ignored) {}
                if (v.getWidth() > 0) {
                    ElKingDiagLogger.logHookResult("SB_NR_QS", true,
                            "loc=" + locStr + " vis=" + v.getVisibility()
                                    + " a=" + v.getAlpha()
                                    + " tx=" + v.getTranslationX()
                                    + " wh=" + v.getWidth() + "x" + v.getHeight());
                }
            } else {
                try {
                    XposedHelpers.setIntField(v, "mVisibleState", 0);
                } catch (Throwable ignored) {}
            }
        }
    }

    // -------------------------------------------------------------------------
    // Hook 6: Notificaciones en barra colapsada (nunca AOD ni panel desplegado)
    // -------------------------------------------------------------------------
    private static void hookNotificationIconContainer(ClassLoader cl) {
        try {
            Class<?> cls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.phone.NotificationIconContainer", cl);
            if (cls == null) return;

            XposedBridge.hookAllMethods(cls, "setMaxIconsAmount", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (!(param.thisObject instanceof View)) return;
                        View v = (View) param.thisObject;
                        ensureIds(v);
                        if (!isInCollapsedStatusBar(v)) return;
                        synchronized (notifContainers) {
                            notifContainers.put(v, Boolean.TRUE);
                        }
                        reloadPrefs(false);
                        synchronized (origMaxIcons) {
                            if (!origMaxIcons.containsKey(v) && param.args.length > 0 && param.args[0] instanceof Integer) {
                                origMaxIcons.put(v, (Integer) param.args[0]);
                            }
                        }
                        if (sbEnabled && sbNotifMode == BlurPrefs.SB_NOTIF_MAX3 && param.args.length > 0) {
                            param.args[0] = 3;
                        } else if (sbEnabled && sbNotifMode == BlurPrefs.SB_NOTIF_HIDDEN && param.args.length > 0) {
                            param.args[0] = 0;
                        }
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("sb_notif_max", "setMaxIconsAmount", t);
                    }
                }
            });

            XposedBridge.hookAllMethods(cls, "applyIconStates", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (!(param.thisObject instanceof View)) return;
                        View v = (View) param.thisObject;
                        ensureIds(v);
                        if (!isInCollapsedStatusBar(v)) return;
                        synchronized (notifContainers) {
                            notifContainers.put(v, Boolean.TRUE);
                        }
                        reloadPrefs(false);
                        if (!sbEnabled || sbNotifMode == BlurPrefs.SB_NOTIF_NATIVE) {
                            restoreOriginalVisibility(v);
                            Integer origMax;
                            synchronized (origMaxIcons) {
                                origMax = origMaxIcons.remove(v);
                            }
                            if (origMax != null) {
                                try {
                                    XposedHelpers.setIntField(v, "mMaxIcons", origMax);
                                } catch (Throwable ignored) {}
                            }
                            return;
                        }
                        if (sbNotifMode == BlurPrefs.SB_NOTIF_HIDDEN) {
                            saveAndSetVisibility(v, View.GONE);
                        } else if (sbNotifMode == BlurPrefs.SB_NOTIF_MAX3) {
                            restoreOriginalVisibility(v);
                            try {
                                XposedHelpers.setIntField(v, "mMaxIcons", 3);
                            } catch (Throwable ignored) {}
                        }
                    } catch (Throwable t) {
                        ElKingDiagLogger.logFailureOnce("sb_notif_apply", "applyIconStates", t);
                    }
                }
            });
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_notif_hook", "NotificationIconContainer", t);
        }
    }

    // -------------------------------------------------------------------------
    // Hook 7: Reloj estilo iOS (tnum, tamaño, letterSpacing, sin chocar con SF Pro)
    // -------------------------------------------------------------------------
    private static void hookClock(ClassLoader cl) {
        String[] clockClasses = new String[]{
                "com.android.systemui.statusbar.policy.Clock",
                "com.android.systemui.statusbar.policy.StatusbarClock"
        };
        String[] methods = new String[]{"updateClock", "updateViewState", "onAttachedToWindow"};
        for (final String clsName : clockClasses) {
            try {
                Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
                if (cls == null) continue;
                for (final String mName : methods) {
                    try {
                        XposedBridge.hookAllMethods(cls, mName, new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try {
                                    if (!(param.thisObject instanceof TextView)) return;
                                    TextView tv = (TextView) param.thisObject;
                                    reloadPrefs(false);
                                    applyClockStyle(tv);
                                } catch (Throwable t) {
                                    ElKingDiagLogger.logFailureOnce("sb_clock_update_" + mName, clsName, t);
                                }
                            }
                        });
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("sb_clock_hook_" + clsName, clsName, t);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Hook 8 (Lote 2): Geometria de barra superior, bloqueo y FakeStatusBarView
    // -------------------------------------------------------------------------
    private static void hookStatusBarLayoutGeometry(ClassLoader cl) {
        String[] barClasses = new String[]{
                "com.android.systemui.statusbar.phone.TrPhoneStatusBarView",
                "com.android.systemui.statusbar.phone.PhoneStatusBarView",
                "com.android.systemui.statusbar.phone.KeyguardStatusBarView",
                "com.transsion.systemui.spliteQsStatusBar.FakeStatusBarView"
        };
        String[] methods = new String[]{"onAttachedToWindow", "onLayout"};
        for (final String clsName : barClasses) {
            try {
                Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
                if (cls == null) continue;
                for (final String mName : methods) {
                    try {
                        XposedBridge.hookAllMethods(cls, mName, new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try {
                                    if (!(param.thisObject instanceof View)) return;
                                    View root = (View) param.thisObject;
                                    ensureIds(root);
                                    synchronized (layoutRootViews) {
                                        layoutRootViews.put(root, Boolean.TRUE);
                                    }
                                    reloadPrefs(false);
                                    applyBarGeometry(root);
                                } catch (Throwable t) {
                                    ElKingDiagLogger.logFailureOnce("sb_geom_cb_" + clsName, mName, t);
                                }
                            }
                        });
                    } catch (Throwable ignored) {}
                }
                if (clsName.endsWith("KeyguardStatusBarView")) {
                    try {
                        XposedBridge.hookAllMethods(cls, "setTopClipping", new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) {
                                try {
                                    if (!sbEnabled || sbIconScalePct <= 100) return;
                                    if (param.args != null && param.args.length == 1
                                            && param.args[0] instanceof Integer
                                            && ((Integer) param.args[0]) > 0) {
                                        param.args[0] = 0;
                                    }
                                } catch (Throwable ignored) {}
                            }
                        });
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable t) {
                ElKingDiagLogger.logFailureOnce("sb_geom_hook_" + clsName, clsName, t);
            }
        }
    }

    private static void applyBarGeometry(View root) {
        if (root == null) return;
        String simple = root.getClass().getSimpleName();
        boolean isFakeBar = "FakeStatusBarView".equals(simple);
        boolean isKeyguard = simple.contains("KeyguardStatusBarView");

        View padTarget = root;
        if (!isFakeBar && !isKeyguard && idStatusBarContents > 0) {
            View c = root.findViewById(idStatusBarContents);
            if (c != null) padTarget = c;
        }

        if (!sbEnabled || (sbSidePaddingDp == 0 && sbIconScalePct == 100)) {
            int[] savedLR;
            synchronized (origBarPaddingLR) {
                savedLR = origBarPaddingLR.remove(padTarget);
            }
            if (savedLR != null) {
                padTarget.setPadding(savedLR[0], padTarget.getPaddingTop(), savedLR[1], padTarget.getPaddingBottom());
            }
            restoreScaleOnDescendants(root);
            return;
        }

        // Margen lateral (no aplicar a FakeStatusBarView para no desplazar la animacion interna de CC)
        if (!isFakeBar) {
            int[] baseLR;
            synchronized (origBarPaddingLR) {
                baseLR = origBarPaddingLR.get(padTarget);
                if (baseLR == null) {
                    baseLR = new int[]{padTarget.getPaddingLeft(), padTarget.getPaddingRight()};
                    origBarPaddingLR.put(padTarget, baseLR);
                }
            }
            float d = root.getResources().getDisplayMetrics().density;
            int delta = Math.round(sbSidePaddingDp * d);
            int targetL = Math.max(0, baseLR[0] + delta);
            int targetR = Math.max(0, baseLR[1] + delta);
            if (padTarget.getPaddingLeft() != targetL || padTarget.getPaddingRight() != targetR) {
                padTarget.setPadding(targetL, padTarget.getPaddingTop(), targetR, padTarget.getPaddingBottom());
            }
        }

        // Escala sincronizada (evita recorte superior y saltos al bajar CC)
        float s = sbIconScalePct / 100f;
        if (isFakeBar) {
            applyScaleWithPivot(root, s, true);
            disableClippingUpwards(root, 2);
        } else if (isKeyguard) {
            View sysIcons = (idSystemIcons > 0) ? root.findViewById(idSystemIcons) : null;
            if (sysIcons != null) {
                applyScaleWithPivot(sysIcons, s, true);
                disableClippingUpwards(sysIcons, 3);
            }
        } else {
            View startSide = (idStartSideContent > 0) ? root.findViewById(idStartSideContent) : null;
            View endSide = (idEndSideContent > 0) ? root.findViewById(idEndSideContent) : null;
            if (endSide == null && idSystemIcons > 0) endSide = root.findViewById(idSystemIcons);
            if (startSide != null) {
                applyScaleWithPivot(startSide, s, false);
                disableClippingUpwards(startSide, 3);
            }
            if (endSide != null) {
                applyScaleWithPivot(endSide, s, true);
                disableClippingUpwards(endSide, 3);
            }
        }
    }

    private static void applyScaleWithPivot(View v, float scale, boolean anchorEnd) {
        if (v == null) return;
        int w = v.getWidth();
        int h = v.getHeight();
        if (w > 0 && h > 0) {
            v.setPivotX(anchorEnd ? (float) w : 0f);
            v.setPivotY(h * 0.5f);
        }
        if (Math.abs(v.getScaleX() - scale) > 0.002f) v.setScaleX(scale);
        if (Math.abs(v.getScaleY() - scale) > 0.002f) v.setScaleY(scale);
        synchronized (scaledViews) {
            scaledViews.put(v, Boolean.TRUE);
        }
    }

    private static void restoreScaleOnDescendants(View root) {
        ArrayList<View> list;
        synchronized (scaledViews) {
            list = new ArrayList<>(scaledViews.keySet());
        }
        for (View v : list) {
            if (v == null) continue;
            if (v == root || isDescendantOf(v, root)) {
                if (Math.abs(v.getScaleX() - 1f) > 0.002f) v.setScaleX(1f);
                if (Math.abs(v.getScaleY() - 1f) > 0.002f) v.setScaleY(1f);
                synchronized (scaledViews) {
                    scaledViews.remove(v);
                }
            }
        }
    }

    private static boolean isDescendantOf(View v, View root) {
        ViewParent p = v.getParent();
        int depth = 0;
        while (p instanceof View && depth < 12) {
            if (p == root) return true;
            p = p.getParent();
            depth++;
        }
        return false;
    }

    private static void disableClippingUpwards(View v, int levels) {
        ViewParent p = v.getParent();
        int i = 0;
        while (p instanceof ViewGroup && i < levels) {
            ViewGroup vg = (ViewGroup) p;
            vg.setClipChildren(false);
            vg.setClipToPadding(false);
            p = vg.getParent();
            i++;
        }
    }

    // -------------------------------------------------------------------------
    // Hook 9 (Lote 2): Punto de privacidad compacto iOS (nunca oculta el aviso)
    // -------------------------------------------------------------------------
    private static void hookPrivacyChip(ClassLoader cl) {
        try {
            Class<?> cls = XposedHelpers.findClassIfExists(
                    "com.android.systemui.privacy.OngoingPrivacyChip", cl);
            if (cls == null) return;
            String[] methods = new String[]{"setPrivacyList", "updateResources$3", "onAttachedToWindow"};
            for (final String mName : methods) {
                try {
                    XposedBridge.hookAllMethods(cls, mName, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (!(param.thisObject instanceof View)) return;
                                View chip = (View) param.thisObject;
                                synchronized (privacyChips) {
                                    privacyChips.put(chip, Boolean.TRUE);
                                }
                                reloadPrefs(false);
                                applyPrivacyChipStyle(chip);
                            } catch (Throwable t) {
                                ElKingDiagLogger.logFailureOnce("sb_priv_cb_" + mName, "OngoingPrivacyChip", t);
                            }
                        }
                    });
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sb_priv_hook", "OngoingPrivacyChip", t);
        }
    }

    private static void applyPrivacyChipStyle(View chip) {
        if (!(chip instanceof ViewGroup)) return;
        ViewGroup chipVg = (ViewGroup) chip;
        ViewGroup iconsContainer = readField(chip, "iconsContainer", ViewGroup.class);

        if (!sbEnabled || !sbPrivacyDotIos) {
            Drawable oldBg;
            int[] oldPad;
            synchronized (origChipBg) { oldBg = origChipBg.remove(chip); }
            synchronized (origChipPad) { oldPad = origChipPad.remove(chip); }
            if (oldBg != null) chip.setBackground(oldBg);
            if (oldPad != null) chip.setPadding(oldPad[0], oldPad[1], oldPad[2], oldPad[3]);
            View oldDots = chipVg.findViewWithTag(TAG_IOS_PRIV_DOT);
            if (oldDots != null) chipVg.removeView(oldDots);
            if (iconsContainer != null) {
                restoreOriginalVisibility(iconsContainer);
            }
            return;
        }

        List<?> items = readField(chip, "privacyList", List.class);
        if (items == null || items.isEmpty()) {
            View oldDots = chipVg.findViewWithTag(TAG_IOS_PRIV_DOT);
            if (oldDots != null) oldDots.setVisibility(View.GONE);
            return;
        }

        boolean hasCam = false;
        boolean hasMic = false;
        boolean hasLoc = false;
        for (Object it : items) {
            if (it == null) continue;
            String s = it.toString().toUpperCase(Locale.US);
            if (s.contains("CAMERA")) hasCam = true;
            else if (s.contains("MICROPHONE") || s.contains("MIC")) hasMic = true;
            else if (s.contains("LOCATION")) hasLoc = true;
        }
        if (!hasCam && !hasMic && !hasLoc) hasCam = true;

        synchronized (origChipBg) {
            if (!origChipBg.containsKey(chip) && chip.getBackground() != null) {
                origChipBg.put(chip, chip.getBackground());
            }
        }
        synchronized (origChipPad) {
            if (!origChipPad.containsKey(chip)) {
                origChipPad.put(chip, new int[]{
                        chip.getPaddingLeft(), chip.getPaddingTop(),
                        chip.getPaddingRight(), chip.getPaddingBottom()
                });
            }
        }
        chip.setBackground(null);
        float d = chip.getResources().getDisplayMetrics().density;
        int pH = Math.round(2f * d);
        chip.setPadding(pH, 0, pH, 0);

        if (iconsContainer != null) {
            saveAndSetVisibility(iconsContainer, View.GONE);
        }

        LinearLayout dotRow;
        View existing = chipVg.findViewWithTag(TAG_IOS_PRIV_DOT);
        if (existing instanceof LinearLayout) {
            dotRow = (LinearLayout) existing;
            dotRow.removeAllViews();
            dotRow.setVisibility(View.VISIBLE);
        } else {
            dotRow = new LinearLayout(chip.getContext());
            dotRow.setTag(TAG_IOS_PRIV_DOT);
            dotRow.setOrientation(LinearLayout.HORIZONTAL);
            dotRow.setGravity(Gravity.CENTER_VERTICAL);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
            chipVg.addView(dotRow, lp);
        }

        int dotPx = Math.max(6, Math.round(7f * d));
        int gapPx = Math.max(2, Math.round(3f * d));
        int[] colors = new int[]{
                hasCam ? 0xFF30D158 : 0,
                hasMic ? 0xFFFF9F0A : 0,
                hasLoc ? 0xFF0A84FF : 0
        };
        int added = 0;
        for (int c : colors) {
            if (c == 0) continue;
            View dot = new View(chip.getContext());
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setColor(c);
            dot.setBackground(gd);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dotPx, dotPx);
            if (added > 0) dlp.leftMargin = gapPx;
            dotRow.addView(dot, dlp);
            added++;
        }
    }

    private static void applyClockStyle(TextView tv) {
        clockViewRef = new WeakReference<>(tv);
        if (!sbEnabled || !sbClockIos) {
            Float basePx;
            Float baseLs;
            String baseFeat;
            synchronized (origClockSizePx) { basePx = origClockSizePx.remove(tv); }
            synchronized (origClockSpacing) { baseLs = origClockSpacing.remove(tv); }
            synchronized (origClockFeatures) { baseFeat = origClockFeatures.remove(tv); }
            if (basePx != null) {
                tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, basePx);
            }
            if (baseLs != null) {
                tv.setLetterSpacing(baseLs);
            }
            if (baseFeat != null) {
                tv.setFontFeatureSettings(baseFeat);
            }
            return;
        }

        float basePx;
        synchronized (origClockSizePx) {
            Float saved = origClockSizePx.get(tv);
            if (saved == null) {
                saved = tv.getTextSize();
                origClockSizePx.put(tv, saved);
            }
            basePx = saved;
        }
        synchronized (origClockSpacing) {
            if (!origClockSpacing.containsKey(tv)) {
                origClockSpacing.put(tv, tv.getLetterSpacing());
            }
        }
        synchronized (origClockFeatures) {
            if (!origClockFeatures.containsKey(tv)) {
                String f = tv.getFontFeatureSettings();
                origClockFeatures.put(tv, f != null ? f : "");
            }
        }

        float targetPx = basePx * (sbClockSizePct / 100f);
        if (Math.abs(tv.getTextSize() - targetPx) > 0.5f) {
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, targetPx);
        }
        float ls = sbClockLetterSpacing / 100f;
        if (Math.abs(tv.getLetterSpacing() - ls) > 0.002f) {
            tv.setLetterSpacing(ls);
        }
        tv.setFontFeatureSettings("tnum");

        // Fuentes estaticas (ej. SF Pro Bold) ignoran silenciosamente setFontVariationSettings
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                tv.setFontVariationSettings("'wght' " + sbClockWeight);
            } catch (Throwable ignored) {}
        }
    }

    // -------------------------------------------------------------------------
    // Refresco inmediato en caliente de vistas cacheadas (al cambiar prefs/BT)
    // -------------------------------------------------------------------------
    private static void refreshCachedSignals() {
        ArrayList<ImageView> list;
        synchronized (lastSignalIncoming) {
            list = new ArrayList<>(lastSignalIncoming.keySet());
        }
        for (final ImageView iv : list) {
            if (iv == null) continue;
            final Drawable inc;
            synchronized (lastSignalIncoming) {
                inc = lastSignalIncoming.get(iv);
            }
            iv.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (!sbEnabled || !sbSignalIos) {
                            restoreOriginalDrawable(iv);
                        } else {
                            applyIosSignal(iv, inc, resolveCurrentTint(iv));
                        }
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    private static void refreshCachedWifis() {
        ArrayList<ImageView> list;
        synchronized (lastWifiIncoming) {
            list = new ArrayList<>(lastWifiIncoming.keySet());
        }
        for (final ImageView iv : list) {
            if (iv == null) continue;
            final Drawable inc;
            synchronized (lastWifiIncoming) {
                inc = lastWifiIncoming.get(iv);
            }
            iv.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (!sbEnabled || !sbWifiIos) {
                            restoreOriginalDrawable(iv);
                        } else {
                            applyIosWifi(iv, inc, resolveCurrentTint(iv));
                        }
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    private static void refreshCachedBatteries() {
        ArrayList<View> list;
        synchronized (batteryViews) {
            list = new ArrayList<>(batteryViews.keySet());
        }
        for (final View bv : list) {
            if (bv == null) continue;
            bv.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        updateBatteryView(bv);
                        bv.requestLayout();
                        bv.invalidate();
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    private static void refreshCachedBluetoothIcons() {
        ArrayList<View> list;
        synchronized (btIconViews) {
            list = new ArrayList<>(btIconViews.keySet());
        }
        for (final View v : list) {
            if (v == null) continue;
            v.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (shouldHideBluetoothIcon()) {
                            saveAndSetVisibility(v, View.GONE);
                            try {
                                XposedHelpers.callMethod(v, "setVisibleState", 2, false);
                            } catch (Throwable ignored) {}
                        } else {
                            restoreOriginalVisibility(v);
                            try {
                                XposedHelpers.callMethod(v, "setVisibleState", 0, false);
                            } catch (Throwable ignored) {}
                        }
                        ViewParent p = v.getParent();
                        if (p != null) p.requestLayout();
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    private static void refreshCachedNetRates() {
        ArrayList<View> list;
        synchronized (netRateViews) {
            list = new ArrayList<>(netRateViews.keySet());
        }
        for (final View v : list) {
            if (v == null) continue;
            v.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        applyNetRateState(v);
                        ViewParent p = v.getParent();
                        if (p != null) p.requestLayout();
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    private static void refreshCachedNotifContainers() {
        ArrayList<View> list;
        synchronized (notifContainers) {
            list = new ArrayList<>(notifContainers.keySet());
        }
        for (final View v : list) {
            if (v == null) continue;
            v.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (!sbEnabled || sbNotifMode == BlurPrefs.SB_NOTIF_NATIVE) {
                            restoreOriginalVisibility(v);
                            Integer origMax;
                            synchronized (origMaxIcons) {
                                origMax = origMaxIcons.remove(v);
                            }
                            if (origMax != null) {
                                try {
                                    XposedHelpers.setIntField(v, "mMaxIcons", origMax);
                                } catch (Throwable ignored) {}
                            }
                        } else if (sbNotifMode == BlurPrefs.SB_NOTIF_HIDDEN) {
                            saveAndSetVisibility(v, View.GONE);
                        } else if (sbNotifMode == BlurPrefs.SB_NOTIF_MAX3) {
                            restoreOriginalVisibility(v);
                            try {
                                XposedHelpers.setIntField(v, "mMaxIcons", 3);
                            } catch (Throwable ignored) {}
                        }
                        v.requestLayout();
                        v.invalidate();
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    private static void refreshCachedClock() {
        final TextView clockTv = clockViewRef.get();
        if (clockTv == null) return;
        clockTv.post(new Runnable() {
            @Override
            public void run() {
                try {
                    applyClockStyle(clockTv);
                    clockTv.requestLayout();
                    clockTv.invalidate();
                } catch (Throwable ignored) {}
            }
        });
    }

    private static void refreshCachedSecSlotIcons() {
        ArrayList<View> list;
        synchronized (secSlotIconViews) {
            list = new ArrayList<>(secSlotIconViews.keySet());
        }
        for (final View v : list) {
            if (v == null) continue;
            v.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        String slot = readField(v, "mSlot", String.class);
                        if (slot == null || slot.isEmpty()) return;
                        if (isSlotHidden(slot)) {
                            saveAndSetVisibility(v, View.GONE);
                            try {
                                XposedHelpers.callMethod(v, "setVisibleState", 2, false);
                            } catch (Throwable ignored) {}
                        } else {
                            restoreOriginalVisibility(v);
                            try {
                                XposedHelpers.callMethod(v, "setVisibleState", 0, false);
                            } catch (Throwable ignored) {}
                        }
                        ViewParent p = v.getParent();
                        if (p != null) p.requestLayout();
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    private static void refreshCachedMobileExtras() {
        ArrayList<View> mobList;
        ArrayList<View> ioList;
        synchronized (mobileTypeViews) { mobList = new ArrayList<>(mobileTypeViews.keySet()); }
        synchronized (ioArrowViews) { ioList = new ArrayList<>(ioArrowViews.keySet()); }
        for (final View v : mobList) {
            if (v == null) continue;
            v.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (sbEnabled && sbHideMobileType && !isInQsHeader(v)) {
                            saveAndSetVisibility(v, View.GONE);
                        } else {
                            restoreOriginalVisibility(v);
                        }
                        ViewParent p = v.getParent();
                        if (p != null) p.requestLayout();
                    } catch (Throwable ignored) {}
                }
            });
        }
        for (final View v : ioList) {
            if (v == null) continue;
            v.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (sbEnabled && sbHideIoArrows) {
                            saveAndSetVisibility(v, View.GONE);
                        } else {
                            restoreOriginalVisibility(v);
                        }
                        ViewParent p = v.getParent();
                        if (p != null) p.requestLayout();
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    private static void refreshCachedPrivacyChips() {
        ArrayList<View> list;
        synchronized (privacyChips) {
            list = new ArrayList<>(privacyChips.keySet());
        }
        for (final View chip : list) {
            if (chip == null) continue;
            chip.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        applyPrivacyChipStyle(chip);
                        chip.requestLayout();
                        chip.invalidate();
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    private static void refreshCachedLayoutViews() {
        ArrayList<View> list;
        synchronized (layoutRootViews) {
            list = new ArrayList<>(layoutRootViews.keySet());
        }
        for (final View root : list) {
            if (root == null) continue;
            root.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        applyBarGeometry(root);
                        root.requestLayout();
                        root.invalidate();
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    // -------------------------------------------------------------------------
    // Helpers compartidos
    // -------------------------------------------------------------------------
    private static ImageView findBatteryIconView(View batteryView) {
        if (idBatteryIcon > 0) {
            View v = batteryView.findViewById(idBatteryIcon);
            if (v instanceof ImageView) return (ImageView) v;
        }
        return readField(batteryView, "mBatteryIconView", ImageView.class);
    }

    private static TextView findFirstDirectTextView(View batteryView) {
        if (!(batteryView instanceof ViewGroup)) return null;
        ViewGroup vg = (ViewGroup) batteryView;
        int n = vg.getChildCount();
        for (int i = 0; i < n; i++) {
            View c = vg.getChildAt(i);
            if (c instanceof TextView) return (TextView) c;
        }
        return null;
    }

    private static void setDirectBatteryTextViewsVisibility(View batteryView, int vis) {
        if (!(batteryView instanceof ViewGroup)) return;
        ViewGroup vg = (ViewGroup) batteryView;
        int n = vg.getChildCount();
        for (int i = 0; i < n; i++) {
            View c = vg.getChildAt(i);
            if (c instanceof TextView) {
                saveAndSetVisibility(c, vis);
            }
        }
    }

    private static void restoreDirectBatteryTextViewsVisibility(View batteryView) {
        if (!(batteryView instanceof ViewGroup)) return;
        ViewGroup vg = (ViewGroup) batteryView;
        int n = vg.getChildCount();
        for (int i = 0; i < n; i++) {
            View c = vg.getChildAt(i);
            if (c instanceof TextView) {
                restoreOriginalVisibility(c);
            }
        }
    }

    private static void setDrawableSafe(ImageView iv, Drawable d) {
        if (iv.getDrawable() == d) return;
        inHookGuard.set(Boolean.TRUE);
        try {
            iv.setImageDrawable(d);
        } finally {
            inHookGuard.set(Boolean.FALSE);
        }
    }

    private static void restoreOriginalDrawable(ImageView iv) {
        Drawable orig;
        synchronized (origDrawables) {
            orig = origDrawables.remove(iv);
        }
        if (orig != null && iv.getDrawable() != orig) {
            setDrawableSafe(iv, orig);
        }
    }

    private static void saveAndSetVisibility(View v, int visibility) {
        if (v == null) return;
        synchronized (origVisibility) {
            if (!origVisibility.containsKey(v)) {
                origVisibility.put(v, v.getVisibility());
            }
        }
        if (v.getVisibility() != visibility) {
            inHookGuard.set(Boolean.TRUE);
            try {
                v.setVisibility(visibility);
            } finally {
                inHookGuard.set(Boolean.FALSE);
            }
        }
    }

    private static void restoreOriginalVisibility(View v) {
        if (v == null) return;
        Integer prev;
        synchronized (origVisibility) {
            prev = origVisibility.remove(v);
        }
        if (prev != null && v.getVisibility() != prev) {
            inHookGuard.set(Boolean.TRUE);
            try {
                v.setVisibility(prev);
            } finally {
                inHookGuard.set(Boolean.FALSE);
            }
        }
    }

    private static void applySmallLeftPadding(View v, int extraPx) {
        if (v == null || extraPx <= 0) return;
        int baseLeft;
        synchronized (origPaddingLeft) {
            Integer saved = origPaddingLeft.get(v);
            if (saved == null) {
                saved = v.getPaddingLeft();
                origPaddingLeft.put(v, saved);
            }
            baseLeft = saved;
        }
        int target = baseLeft + extraPx;
        if (v.getPaddingLeft() != target) {
            v.setPadding(target, v.getPaddingTop(), v.getPaddingRight(), v.getPaddingBottom());
        }
    }

    private static void restoreOriginalPaddingLeft(View v) {
        if (v == null) return;
        Integer base;
        synchronized (origPaddingLeft) {
            base = origPaddingLeft.remove(v);
        }
        if (base != null && v.getPaddingLeft() != base) {
            v.setPadding(base, v.getPaddingTop(), v.getPaddingRight(), v.getPaddingBottom());
        }
    }

    private static int resolveCurrentTint(View v) {
        View cur = v;
        int depth = 0;
        while (cur != null && depth < 6) {
            synchronized (viewTintCache) {
                Integer cached = viewTintCache.get(cur);
                if (cached != null && cached != 0) {
                    return cached;
                }
            }
            if (cur instanceof ImageView) {
                ColorStateList csl = ((ImageView) cur).getImageTintList();
                if (csl != null) return csl.getDefaultColor();
            }
            ViewParent p = cur.getParent();
            cur = (p instanceof View) ? (View) p : null;
            depth++;
        }
        return Color.WHITE;
    }

    private static int parseTrailingSignalDigit(String resName, int maxLevel) {
        if (resName == null || resName.isEmpty()) return -1;
        String lower = resName.toLowerCase();
        if (lower.contains("zero_bar")) return 0;
        int idx = lower.indexOf("signal_");
        if (idx >= 0) {
            int pos = idx + 7;
            if (pos < lower.length()) {
                char c = lower.charAt(pos);
                if (c >= '0' && c <= ('0' + maxLevel)) {
                    return c - '0';
                }
            }
        }
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c >= '0' && c <= ('0' + maxLevel)) {
                boolean prevOk = (i == 0 || lower.charAt(i - 1) == '_');
                boolean nextOk = (i + 1 == lower.length() || lower.charAt(i + 1) == '_');
                if (prevOk && nextOk) {
                    return c - '0';
                }
            }
        }
        return -1;
    }

    private static int decodeSignalLevel(Drawable incoming, String resName, CharSequence desc) {
        if (incoming != null) {
            Integer mapped;
            synchronized (drawableLevelMap) {
                mapped = drawableLevelMap.get(incoming);
            }
            if (mapped != null && mapped >= 0 && mapped <= 5) {
                return Math.min(4, mapped);
            }
        }
        int fromRes = parseTrailingSignalDigit(resName, 5);
        if (fromRes >= 0) {
            return Math.min(4, fromRes);
        }
        if (incoming != null && (incoming.getClass().getSimpleName().contains("SignalDrawable")
                || incoming.getLevel() > 0)) {
            int raw = incoming.getLevel();
            int unpacked = (raw > 10) ? (raw & 0xFF) : raw;
            if (unpacked >= 0 && unpacked <= 5) {
                return Math.min(4, unpacked);
            }
        }
        Integer threadLvl = lastThreadMobileLevel.get();
        if (threadLvl != null) {
            lastThreadMobileLevel.remove();
            if (threadLvl >= 0 && threadLvl <= 5) {
                return Math.min(4, threadLvl);
            }
        }
        if (desc != null) {
            String s = desc.toString().toLowerCase();
            if (s.contains("full") || s.contains("máxima") || s.contains("maxima")
                    || s.contains("cuatro") || s.contains("4") || s.contains("5")) return 4;
            if (s.contains("three") || s.contains("tres") || s.contains("3")) return 3;
            if (s.contains("two") || s.contains("dos") || s.contains("2")) return 2;
            if (s.contains("one") || s.contains("una") || s.contains("1")) return 1;
            if (s.contains("no signal") || s.contains("sin señal") || s.contains("sin senal") || s.contains("0")) return 0;
        }
        return 3;
    }

    private static int decodeWifiLevel(Drawable incoming, String resName, CharSequence desc, boolean connected) {
        if (!connected) return 0;
        int fromRes = parseTrailingSignalDigit(resName, 4);
        if (fromRes >= 0) {
            return fromRes;
        }
        if (incoming != null) {
            Integer mapped;
            synchronized (drawableLevelMap) {
                mapped = drawableLevelMap.get(incoming);
            }
            if (mapped != null && mapped >= 0 && mapped <= 4) {
                return mapped;
            }
            int raw = incoming.getLevel();
            if (raw > 0 && raw <= 4) {
                return raw;
            }
        }
        if (desc != null) {
            String s = desc.toString().toLowerCase();
            if (s.contains("full") || s.contains("máxima") || s.contains("maxima")
                    || s.contains("cuatro") || s.contains("4")) return 4;
            if (s.contains("three") || s.contains("tres") || s.contains("3")) return 3;
            if (s.contains("two") || s.contains("dos") || s.contains("2")) return 2;
            if (s.contains("one") || s.contains("una") || s.contains("1")) return 1;
            if (s.contains("no signal") || s.contains("sin señal") || s.contains("sin senal") || s.contains("0")) return 0;
        }
        return 3;
    }

    private static boolean isNoServiceDesc(CharSequence desc) {
        if (desc == null) return false;
        String s = desc.toString().toLowerCase();
        return s.contains("no service") || s.contains("sin servicio") || s.contains("no sim") || s.contains("emergency");
    }

    private static boolean isAirplaneDesc(CharSequence desc) {
        if (desc == null) return false;
        String s = desc.toString().toLowerCase();
        return s.contains("airplane") || s.contains("avión") || s.contains("avion");
    }

    private static boolean isNoInternetDesc(CharSequence desc) {
        if (desc == null) return false;
        String s = desc.toString().toLowerCase();
        return s.contains("no internet") || s.contains("sin internet") || s.contains("limited") || s.contains("limitada");
    }

    private static boolean isDisconnectedWifiDesc(CharSequence desc) {
        if (desc == null) return false;
        String s = desc.toString().toLowerCase();
        return s.contains("disconnected") || s.contains("desconectado") || s.contains("off");
    }

    private static Field findFieldCached(Class<?> cls, String name) {
        String key = cls.getName() + "#" + name;
        Field cached = fieldCache.get(key);
        if (cached != null) return cached;
        Class<?> cur = cls;
        while (cur != null && cur != Object.class) {
            try {
                Field f = cur.getDeclaredField(name);
                f.setAccessible(true);
                fieldCache.put(key, f);
                return f;
            } catch (NoSuchFieldException ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <T> T readField(Object target, String name, Class<T> type) {
        if (target == null) return null;
        try {
            Field f = findFieldCached(target.getClass(), name);
            if (f == null) return null;
            Object val = f.get(target);
            return type.isInstance(val) ? (T) val : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int readIntField(Object target, String name, int fallback) {
        if (target == null) return fallback;
        try {
            Field f = findFieldCached(target.getClass(), name);
            return (f != null) ? f.getInt(target) : fallback;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static boolean readBoolField(Object target, String name, boolean fallback) {
        if (target == null) return fallback;
        try {
            Field f = findFieldCached(target.getClass(), name);
            return (f != null) ? f.getBoolean(target) : fallback;
        } catch (Throwable ignored) {
            return fallback;
        }
    }
}

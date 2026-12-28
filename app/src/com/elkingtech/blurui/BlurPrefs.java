package com.elkingtech.blurui;

import android.content.Context;
import android.content.SharedPreferences;
import com.elkingtech.blurui.i18n.UiStrings;
import java.util.Locale;

public final class BlurPrefs {
    public static final String PKG = "com.elkingtech.blurui";
    public static final String PREFS_NAME = "elking_blurui_prefs";

    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_UNLOCK_API = "unlock_api";
    public static final String KEY_DIALOG_BLUR = "dialog_blur";
    public static final String KEY_WINDOW_BG_BLUR = "window_bg_blur";
    public static final String KEY_GLASS_TINT = "glass_tint";
    public static final String KEY_BLUR_RADIUS = "blur_radius";
    public static final String KEY_DIM_AMOUNT = "dim_amount";
    public static final String KEY_RENDER_EFFECT_BLUR = "render_effect_blur";
    public static final String KEY_SYSTEMUI_GLASS = "systemui_glass";
    public static final String KEY_LANG_ES = "lang_es";
    public static final String KEY_LANG_CODE = "lang_code";

    public static final String KEY_GLASS_STYLE = "glass_style";
    public static final String KEY_REFRACTION_PCT = "refraction_pct";
    public static final String KEY_REFLECTION_PCT = "reflection_pct";
    public static final String KEY_RIM_PCT = "rim_pct";
    public static final String KEY_SHADOW_PCT = "shadow_pct";

    public static final String KEY_QS_TILES_GLASS = "qs_tiles_glass";
    public static final String KEY_QS_SLIDERS_GLASS = "qs_sliders_glass";
    public static final String KEY_QS_MEDIA_GLASS = "qs_media_glass";
    public static final String KEY_VOLUME_GLASS = "volume_glass";
    public static final String KEY_NOTIF_GLASS = "notif_glass";
    public static final String KEY_NOTIF_OPACITY_PCT = "notif_opacity_pct";
    public static final String KEY_CLEAR_PANEL_BG = "clear_panel_bg";
    public static final String KEY_CLEAR_PANEL_BLUR_PCT = "clear_panel_blur_pct";
    public static final String KEY_CLEAR_PANEL_DIM_PCT = "clear_panel_dim_pct";
    public static final String KEY_IOS_MULTIPAGE_CC = "ios_multipage_cc";
    public static final String KEY_IOS_EXPANDED_MENUS = "ios_expanded_menus";
    public static final String KEY_RENDER_ROUTE = "render_route";

    // iOS Status Bar (apagada por defecto para no alterar instalaciones actuales)
    public static final String KEY_SB_ENABLED = "sb_enabled";
    public static final String KEY_SB_ICON_STYLE = "sb_icon_style";
    public static final String KEY_SB_SIGNAL_IOS = "sb_signal_ios";
    public static final String KEY_SB_WIFI_IOS = "sb_wifi_ios";
    public static final String KEY_SB_BATTERY_IOS = "sb_battery_ios";

    // Lote 1 — Ampliacion modular iOS Status Bar
    public static final String KEY_SB_PRESET = "sb_preset";
    public static final String KEY_SB_BAT_IOS26_PCT_MODE = "sb_battery_ios26_pct_mode";
    public static final String KEY_SB_BT_MODE = "sb_bt_mode";
    public static final String KEY_SB_HIDE_NET_SPEED = "sb_hide_net_speed";
    public static final String KEY_SB_NOTIF_MODE = "sb_notif_mode";
    public static final String KEY_SB_CLOCK_IOS = "sb_clock_ios";
    public static final String KEY_SB_CLOCK_SIZE_PCT = "sb_clock_size_pct";
    public static final String KEY_SB_CLOCK_LETTER_SPACING = "sb_clock_letter_spacing";
    public static final String KEY_SB_CLOCK_WEIGHT = "sb_clock_weight";
    // Lote 2: iconos secundarios (CSV, nunca StringSet para evitar cache obsoleta en XSharedPreferences),
    // tipo de red/IMS, flechas de actividad, punto de privacidad iOS y geometria de barra/bloqueo
    public static final String KEY_SB_HIDDEN_SLOTS = "sb_hidden_slots";
    public static final String KEY_SB_HIDE_MOBILE_TYPE = "sb_hide_mobile_type";
    public static final String KEY_SB_HIDE_IO_ARROWS = "sb_hide_io_arrows";
    public static final String KEY_SB_PRIVACY_DOT_IOS = "sb_privacy_dot_ios";
    public static final String KEY_SB_SIDE_PADDING_DP = "sb_side_padding_dp";
    public static final String KEY_SB_ICON_SCALE_PCT = "sb_icon_scale_pct";

    public static final int SB_STYLE_IOS_26 = 0;
    public static final int SB_STYLE_IOS_27 = 1;
    public static final int SB_PRESET_CUSTOM = 0;
    public static final int SB_PRESET_IOS_PURE = 1;
    public static final int SB_PRESET_HYBRID = 2;
    public static final int SB_BAT_PCT_NONE = 0;
    public static final int SB_BAT_PCT_INSIDE = 1;
    public static final int SB_BAT_PCT_SIDE = 2;
    public static final int SB_BT_NATIVE = 0;
    public static final int SB_BT_HIDDEN = 1;
    public static final int SB_BT_CONNECTED_ONLY = 2;
    public static final int SB_NOTIF_NATIVE = 0;
    public static final int SB_NOTIF_HIDDEN = 1;
    public static final int SB_NOTIF_MAX3 = 2;

    public static final boolean DEF_SB_ENABLED = false;
    public static final int DEF_SB_ICON_STYLE = SB_STYLE_IOS_26;
    public static final boolean DEF_SB_SIGNAL_IOS = true;
    public static final boolean DEF_SB_WIFI_IOS = true;
    public static final boolean DEF_SB_BATTERY_IOS = true;
    public static final int DEF_SB_PRESET = SB_PRESET_CUSTOM;
    public static final int DEF_SB_BAT_IOS26_PCT_MODE = SB_BAT_PCT_NONE;
    public static final int DEF_SB_BT_MODE = SB_BT_NATIVE;
    public static final boolean DEF_SB_HIDE_NET_SPEED = false;
    public static final int DEF_SB_NOTIF_MODE = SB_NOTIF_NATIVE;
    public static final boolean DEF_SB_CLOCK_IOS = false;
    public static final int DEF_SB_CLOCK_SIZE_PCT = 94;
    public static final int DEF_SB_CLOCK_LETTER_SPACING = -2;
    public static final int DEF_SB_CLOCK_WEIGHT = 600;
    public static final String DEF_SB_HIDDEN_SLOTS = "";
    public static final boolean DEF_SB_HIDE_MOBILE_TYPE = false;
    public static final boolean DEF_SB_HIDE_IO_ARROWS = false;
    public static final boolean DEF_SB_PRIVACY_DOT_IOS = false;
    public static final int DEF_SB_SIDE_PADDING_DP = 0;
    public static final int DEF_SB_ICON_SCALE_PCT = 100;

    public static final int ROUTE_AUTO = 0;
    public static final int ROUTE_DIRECT_SHADER = 1;
    public static final int ROUTE_RENDERNODE_EFFECT = 2;

    public static final int STYLE_NEUTRAL = 0;
    public static final int STYLE_FROSTED = 1;
    public static final int STYLE_AMOLED = 2;
    public static final int STYLE_ELKING_TECH = 3;
    public static final int STYLE_TRANSPARENT = 4;

    public static final int DEF_BLUR_RADIUS = 36;
    public static final int DEF_CLEAR_PANEL_BLUR_PCT = 0;
    public static final int DEF_CLEAR_PANEL_DIM_PCT = 6;
    public static final int DEF_NOTIF_OPACITY_PCT = 35;
    public static final float DEF_DIM_AMOUNT = 0.32f;
    public static final int DEF_GLASS_STYLE = STYLE_NEUTRAL;
    public static final int DEF_REFRACTION = 80;
    public static final int DEF_REFLECTION = 95;
    public static final int DEF_RIM = 100;
    public static final int DEF_SHADOW = 55;

    private BlurPrefs() {}

    public static void resetDefaults(SharedPreferences prefs, boolean keepLangEs) {
        String keepLangCode = (prefs != null)
                ? prefs.getString(KEY_LANG_CODE, keepLangEs ? UiStrings.LANG_ES : UiStrings.LANG_AUTO)
                : (keepLangEs ? UiStrings.LANG_ES : UiStrings.LANG_AUTO);
        resetDefaults(prefs, keepLangCode);
    }

    public static void resetDefaults(SharedPreferences prefs, String keepLangCode) {
        if (prefs == null) return;
        String safeCode = (keepLangCode != null && !keepLangCode.trim().isEmpty())
                ? keepLangCode.trim()
                : UiStrings.LANG_AUTO;
        String eff = UiStrings.resolveEffectiveLang(safeCode);
        prefs.edit()
                .putBoolean(KEY_ENABLED, true)
                .putBoolean(KEY_UNLOCK_API, true)
                .putBoolean(KEY_DIALOG_BLUR, true)
                .putBoolean(KEY_WINDOW_BG_BLUR, false)
                .putBoolean(KEY_GLASS_TINT, true)
                .putBoolean(KEY_RENDER_EFFECT_BLUR, true)
                .putBoolean(KEY_SYSTEMUI_GLASS, true)
                .putBoolean(KEY_QS_TILES_GLASS, true)
                .putBoolean(KEY_QS_SLIDERS_GLASS, true)
                .putBoolean(KEY_QS_MEDIA_GLASS, true)
                .putBoolean(KEY_VOLUME_GLASS, true)
                .putBoolean(KEY_NOTIF_GLASS, true)
                .putInt(KEY_NOTIF_OPACITY_PCT, DEF_NOTIF_OPACITY_PCT)
                .putBoolean(KEY_CLEAR_PANEL_BG, false)
                .putInt(KEY_CLEAR_PANEL_BLUR_PCT, DEF_CLEAR_PANEL_BLUR_PCT)
                .putInt(KEY_CLEAR_PANEL_DIM_PCT, DEF_CLEAR_PANEL_DIM_PCT)
                .putBoolean(KEY_IOS_MULTIPAGE_CC, true)
                .putBoolean(KEY_IOS_EXPANDED_MENUS, true)
                .putBoolean(KEY_SB_ENABLED, DEF_SB_ENABLED)
                .putInt(KEY_SB_ICON_STYLE, DEF_SB_ICON_STYLE)
                .putBoolean(KEY_SB_SIGNAL_IOS, DEF_SB_SIGNAL_IOS)
                .putBoolean(KEY_SB_WIFI_IOS, DEF_SB_WIFI_IOS)
                .putBoolean(KEY_SB_BATTERY_IOS, DEF_SB_BATTERY_IOS)
                .putInt(KEY_SB_PRESET, DEF_SB_PRESET)
                .putInt(KEY_SB_BAT_IOS26_PCT_MODE, DEF_SB_BAT_IOS26_PCT_MODE)
                .putInt(KEY_SB_BT_MODE, DEF_SB_BT_MODE)
                .putBoolean(KEY_SB_HIDE_NET_SPEED, DEF_SB_HIDE_NET_SPEED)
                .putInt(KEY_SB_NOTIF_MODE, DEF_SB_NOTIF_MODE)
                .putBoolean(KEY_SB_CLOCK_IOS, DEF_SB_CLOCK_IOS)
                .putInt(KEY_SB_CLOCK_SIZE_PCT, DEF_SB_CLOCK_SIZE_PCT)
                .putInt(KEY_SB_CLOCK_LETTER_SPACING, DEF_SB_CLOCK_LETTER_SPACING)
                .putInt(KEY_SB_CLOCK_WEIGHT, DEF_SB_CLOCK_WEIGHT)
                .putString(KEY_SB_HIDDEN_SLOTS, DEF_SB_HIDDEN_SLOTS)
                .putBoolean(KEY_SB_HIDE_MOBILE_TYPE, DEF_SB_HIDE_MOBILE_TYPE)
                .putBoolean(KEY_SB_HIDE_IO_ARROWS, DEF_SB_HIDE_IO_ARROWS)
                .putBoolean(KEY_SB_PRIVACY_DOT_IOS, DEF_SB_PRIVACY_DOT_IOS)
                .putInt(KEY_SB_SIDE_PADDING_DP, DEF_SB_SIDE_PADDING_DP)
                .putInt(KEY_SB_ICON_SCALE_PCT, DEF_SB_ICON_SCALE_PCT)
                .putInt(KEY_RENDER_ROUTE, ROUTE_AUTO)
                .putInt(KEY_GLASS_STYLE, DEF_GLASS_STYLE)
                .putInt(KEY_BLUR_RADIUS, DEF_BLUR_RADIUS)
                .putInt(KEY_REFRACTION_PCT, DEF_REFRACTION)
                .putInt(KEY_REFLECTION_PCT, DEF_REFLECTION)
                .putInt(KEY_RIM_PCT, DEF_RIM)
                .putInt(KEY_SHADOW_PCT, DEF_SHADOW)
                .putFloat(KEY_DIM_AMOUNT, DEF_DIM_AMOUNT)
                .putString(KEY_LANG_CODE, safeCode)
                .putBoolean(KEY_LANG_ES, UiStrings.LANG_ES.equals(eff))
                .apply();
    }

    /** Restablece unicamente los ajustes de iOS Status Bar sin tocar sb_enabled ni el resto de BlurUI. */
    public static void resetStatusBarDefaultsKeepEnabled(SharedPreferences prefs) {
        if (prefs == null) return;
        prefs.edit()
                .putInt(KEY_SB_ICON_STYLE, DEF_SB_ICON_STYLE)
                .putBoolean(KEY_SB_SIGNAL_IOS, DEF_SB_SIGNAL_IOS)
                .putBoolean(KEY_SB_WIFI_IOS, DEF_SB_WIFI_IOS)
                .putBoolean(KEY_SB_BATTERY_IOS, DEF_SB_BATTERY_IOS)
                .putInt(KEY_SB_PRESET, DEF_SB_PRESET)
                .putInt(KEY_SB_BAT_IOS26_PCT_MODE, DEF_SB_BAT_IOS26_PCT_MODE)
                .putInt(KEY_SB_BT_MODE, DEF_SB_BT_MODE)
                .putBoolean(KEY_SB_HIDE_NET_SPEED, DEF_SB_HIDE_NET_SPEED)
                .putInt(KEY_SB_NOTIF_MODE, DEF_SB_NOTIF_MODE)
                .putBoolean(KEY_SB_CLOCK_IOS, DEF_SB_CLOCK_IOS)
                .putInt(KEY_SB_CLOCK_SIZE_PCT, DEF_SB_CLOCK_SIZE_PCT)
                .putInt(KEY_SB_CLOCK_LETTER_SPACING, DEF_SB_CLOCK_LETTER_SPACING)
                .putInt(KEY_SB_CLOCK_WEIGHT, DEF_SB_CLOCK_WEIGHT)
                .putString(KEY_SB_HIDDEN_SLOTS, DEF_SB_HIDDEN_SLOTS)
                .putBoolean(KEY_SB_HIDE_MOBILE_TYPE, DEF_SB_HIDE_MOBILE_TYPE)
                .putBoolean(KEY_SB_HIDE_IO_ARROWS, DEF_SB_HIDE_IO_ARROWS)
                .putBoolean(KEY_SB_PRIVACY_DOT_IOS, DEF_SB_PRIVACY_DOT_IOS)
                .putInt(KEY_SB_SIDE_PADDING_DP, DEF_SB_SIDE_PADDING_DP)
                .putInt(KEY_SB_ICON_SCALE_PCT, DEF_SB_ICON_SCALE_PCT)
                .apply();
    }

    /** Verifica si un token exacto existe dentro de una cadena CSV (sin espacios extra). */
    public static boolean hasCsvToken(String csv, String token) {
        if (csv == null || csv.isEmpty() || token == null || token.isEmpty()) return false;
        String[] parts = csv.split(",");
        for (String p : parts) {
            if (token.equals(p.trim())) return true;
        }
        return false;
    }

    /** Agrega o quita uno o varios tokens dentro de una cadena CSV preservando orden y sin duplicados. */
    public static String toggleCsvTokens(String csv, String[] tokens, boolean enable) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
        if (csv != null && !csv.isEmpty()) {
            String[] parts = csv.split(",");
            for (String p : parts) {
                String t = p.trim();
                if (!t.isEmpty()) set.add(t);
            }
        }
        if (tokens != null) {
            for (String tk : tokens) {
                if (tk == null) continue;
                String t = tk.trim();
                if (t.isEmpty()) continue;
                if (enable) {
                    set.add(t);
                } else {
                    set.remove(t);
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String t : set) {
            if (sb.length() > 0) sb.append(',');
            sb.append(t);
        }
        return sb.toString();
    }

    @SuppressWarnings("deprecation")
    public static SharedPreferences getPrefs(Context ctx) {
        try {
            return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE);
        } catch (SecurityException ignored) {
            return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        }
    }

    @SuppressWarnings("deprecation")
    public static boolean isWorldReadableActive(Context ctx) {
        try {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE);
            return true;
        } catch (SecurityException ignored) {
            return false;
        }
    }

    public static String getLangPref(Context ctx) {
        SharedPreferences sp = getPrefs(ctx);
        if (sp.contains(KEY_LANG_CODE)) {
            String stored = sp.getString(KEY_LANG_CODE, UiStrings.LANG_AUTO);
            if (stored != null && !stored.trim().isEmpty()) {
                return stored.trim();
            }
        }
        // Migración transparente desde preferencia booleana heredada KEY_LANG_ES
        if (sp.contains(KEY_LANG_ES)) {
            return sp.getBoolean(KEY_LANG_ES, true) ? UiStrings.LANG_ES : UiStrings.LANG_EN;
        }
        return UiStrings.LANG_AUTO;
    }

    public static String getEffectiveLang(Context ctx) {
        return UiStrings.resolveEffectiveLang(getLangPref(ctx));
    }

    public static void setLangPref(SharedPreferences prefs, String langPref) {
        if (prefs == null) return;
        String safeCode = (langPref != null && !langPref.trim().isEmpty())
                ? langPref.trim()
                : UiStrings.LANG_AUTO;
        String eff = UiStrings.resolveEffectiveLang(safeCode);
        prefs.edit()
                .putString(KEY_LANG_CODE, safeCode)
                .putBoolean(KEY_LANG_ES, UiStrings.LANG_ES.equals(eff))
                .apply();
    }

    public static boolean isSpanish(Context ctx) {
        SharedPreferences sp = getPrefs(ctx);
        if (sp.contains(KEY_LANG_CODE)) {
            return UiStrings.LANG_ES.equals(UiStrings.resolveEffectiveLang(
                    sp.getString(KEY_LANG_CODE, UiStrings.LANG_AUTO)));
        }
        if (sp.contains(KEY_LANG_ES)) {
            return sp.getBoolean(KEY_LANG_ES, true);
        }
        return "es".equalsIgnoreCase(Locale.getDefault().getLanguage());
    }

    /**
     * Selecciona la ruta gráfica AGSL activa según versión de Android y preferencia del usuario.
     * - En API 33-35 (Android 13-15): Ruta A (Direct setInputShader) por defecto para evitar fallos
     *   de RenderNode + RenderEffect.createChainEffect en drivers Mali/Adreno antiguos.
     * - En API 36+ (Android 16+): Ruta B (RenderNode + RenderEffect encadenado) por defecto.
     */
    public static int resolveEffectiveRenderRoute(int prefRoute) {
        if (prefRoute == ROUTE_DIRECT_SHADER || prefRoute == ROUTE_RENDERNODE_EFFECT) {
            return prefRoute;
        }
        return (android.os.Build.VERSION.SDK_INT >= 36)
                ? ROUTE_RENDERNODE_EFFECT
                : ROUTE_DIRECT_SHADER;
    }
}

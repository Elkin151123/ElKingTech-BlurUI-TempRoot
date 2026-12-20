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
    public static final String KEY_CLEAR_PANEL_BG = "clear_panel_bg";
    public static final String KEY_IOS_MULTIPAGE_CC = "ios_multipage_cc";
    public static final String KEY_IOS_EXPANDED_MENUS = "ios_expanded_menus";
    public static final String KEY_RENDER_ROUTE = "render_route";

    public static final int ROUTE_AUTO = 0;
    public static final int ROUTE_DIRECT_SHADER = 1;
    public static final int ROUTE_RENDERNODE_EFFECT = 2;

    public static final int STYLE_NEUTRAL = 0;
    public static final int STYLE_FROSTED = 1;
    public static final int STYLE_AMOLED = 2;
    public static final int STYLE_ELKING_TECH = 3;
    public static final int STYLE_TRANSPARENT = 4;

    public static final int DEF_BLUR_RADIUS = 36;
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
                .putBoolean(KEY_CLEAR_PANEL_BG, false)
                .putBoolean(KEY_IOS_MULTIPAGE_CC, true)
                .putBoolean(KEY_IOS_EXPANDED_MENUS, true)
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

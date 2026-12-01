package com.elkingtech.blurui;

import android.content.Context;
import android.content.SharedPreferences;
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
    public static final String KEY_IOS_MULTIPAGE_CC = "ios_multipage_cc";

    public static final int STYLE_LIQUID = 0;
    public static final int STYLE_FROSTED = 1;
    public static final int STYLE_SMOKED = 2;

    public static final int DEF_BLUR_RADIUS = 36;
    public static final float DEF_DIM_AMOUNT = 0.32f;
    public static final int DEF_GLASS_STYLE = STYLE_LIQUID;
    public static final int DEF_REFRACTION = 65;
    public static final int DEF_REFLECTION = 85;
    public static final int DEF_RIM = 100;
    public static final int DEF_SHADOW = 55;

    private BlurPrefs() {}

    public static void resetDefaults(SharedPreferences prefs, boolean keepLangEs) {
        if (prefs == null) return;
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
                .putBoolean(KEY_IOS_MULTIPAGE_CC, true)
                .putInt(KEY_GLASS_STYLE, DEF_GLASS_STYLE)
                .putInt(KEY_BLUR_RADIUS, DEF_BLUR_RADIUS)
                .putInt(KEY_REFRACTION_PCT, DEF_REFRACTION)
                .putInt(KEY_REFLECTION_PCT, DEF_REFLECTION)
                .putInt(KEY_RIM_PCT, DEF_RIM)
                .putInt(KEY_SHADOW_PCT, DEF_SHADOW)
                .putFloat(KEY_DIM_AMOUNT, DEF_DIM_AMOUNT)
                .putBoolean(KEY_LANG_ES, keepLangEs)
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

    public static boolean isSpanish(Context ctx) {
        SharedPreferences sp = getPrefs(ctx);
        if (sp.contains(KEY_LANG_ES)) {
            return sp.getBoolean(KEY_LANG_ES, true);
        }
        return "es".equalsIgnoreCase(Locale.getDefault().getLanguage());
    }
}

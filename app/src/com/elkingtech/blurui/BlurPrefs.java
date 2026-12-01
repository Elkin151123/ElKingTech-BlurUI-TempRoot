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

    private BlurPrefs() {}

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

package com.elkingtech.blurui;

import android.os.Build;
import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Detector ligero de versión de Android y capa de personalización (XOS / HiOS / itelOS / AOSP)
 * para adaptar rutas de hooks de forma segura entre Android 13 y Android 16 (API 33-36).
 */
public final class RomDetector {
    private static volatile String cachedFlavor;
    private static volatile String cachedVersion;

    private RomDetector() {}

    public static String getProp(String key, String defVal) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("get", String.class, String.class);
            Object res = get.invoke(null, key, defVal);
            if (res instanceof String) {
                return ((String) res).trim();
            }
        } catch (Throwable ignored) {}
        return defVal;
    }

    public static String getRomFlavor() {
        if (cachedFlavor != null) return cachedFlavor;

        String trType = getProp("ro.tr_os.type", "");
        String trOsVer = firstNonEmpty(
                getProp("ro.os.version", ""),
                getProp("ro.transsion.os.version", ""),
                getProp("ro.tr_os.version", ""));
        String xosVer = getProp("ro.xos.version", "");
        String hiosVer = getProp("ro.hios.version", "");
        String itelVer = getProp("ro.itelos.version", "");
        String display = getProp("ro.build.display.id", "");
        String mfg = (Build.MANUFACTURER != null ? Build.MANUFACTURER : "").toUpperCase(Locale.US);
        String brand = (Build.BRAND != null ? Build.BRAND : "").toUpperCase(Locale.US);

        String combined = (trType + " " + trOsVer + " " + display).toUpperCase(Locale.US);
        String flavor;
        if (!xosVer.isEmpty() || combined.contains("XOS") || mfg.contains("INFINIX") || brand.contains("INFINIX")) {
            flavor = "XOS";
        } else if (!hiosVer.isEmpty() || combined.contains("HIOS") || mfg.contains("TECNO") || brand.contains("TECNO")) {
            flavor = "HiOS";
        } else if (!itelVer.isEmpty() || combined.contains("ITELOS") || mfg.contains("ITEL") || brand.contains("ITEL")) {
            flavor = "itelOS";
        } else if (!trType.isEmpty() || !trOsVer.isEmpty()) {
            flavor = "Transsion OS";
        } else {
            flavor = "AOSP / Generic";
        }
        cachedFlavor = flavor;
        return flavor;
    }

    public static String getRomVersion() {
        if (cachedVersion != null) return cachedVersion;

        String raw = firstNonEmpty(
                getProp("ro.os.version", ""),
                getProp("ro.transsion.os.version", ""),
                getProp("ro.tr_os.version", ""),
                getProp("ro.xos.version", ""),
                getProp("ro.hios.version", ""),
                getProp("ro.itelos.version", ""),
                getProp("ro.tr_os.type", ""));
        if (raw.isEmpty()) {
            String display = getProp("ro.build.display.id", "");
            int idx = display.toUpperCase(Locale.US).indexOf("V");
            if (idx >= 0 && idx + 1 < display.length()) {
                raw = display.substring(idx);
            }
        }
        String cleaned = extractVersionNumber(raw);
        cachedVersion = cleaned;
        return cleaned;
    }

    public static boolean isTranssionRom() {
        String f = getRomFlavor();
        return "XOS".equals(f) || "HiOS".equals(f) || "itelOS".equals(f) || "Transsion OS".equals(f);
    }

    public static String getSummary() {
        String flavor = getRomFlavor();
        String ver = getRomVersion();
        String romLabel = ver.isEmpty() ? flavor : (flavor + " " + ver);
        String rel = (Build.VERSION.RELEASE != null && !Build.VERSION.RELEASE.isEmpty())
                ? Build.VERSION.RELEASE
                : String.valueOf(Build.VERSION.SDK_INT);
        return romLabel + " • Android " + rel + " (API " + Build.VERSION.SDK_INT + ")";
    }

    private static String firstNonEmpty(String... vals) {
        if (vals == null) return "";
        for (String v : vals) {
            if (v != null && !v.trim().isEmpty()) {
                return v.trim();
            }
        }
        return "";
    }

    private static String extractVersionNumber(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        boolean started = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= '0' && c <= '9') || (started && c == '.')) {
                out.append(c);
                started = true;
            } else if (started) {
                break;
            }
        }
        while (out.length() > 0 && out.charAt(out.length() - 1) == '.') {
            out.deleteCharAt(out.length() - 1);
        }
        return out.toString();
    }
}

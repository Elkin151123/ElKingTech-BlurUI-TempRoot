package com.elkingtech.blurui.hook;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import com.elkingtech.blurui.compat.ApiCompat;
import com.elkingtech.blurui.diag.ElKingDiagLogger;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caché persistente de resolución de clases y firmas indexada por longVersionCode de la app objetivo.
 * Permite escanear candidatos multi-versión (Android 13-16 / XOS / HiOS) una sola vez por actualización
 * y mantener el arranque instantáneo en sesiones posteriores.
 */
public final class VersionedSignatureCache {
    private static final String PREF_NAME = "elking_blurui_sig_cache";
    private static final String KEY_TARGET_VER = "__target_long_version__";

    private final String packageName;
    private final long targetVersionCode;
    private final ConcurrentHashMap<String, String> memCache = new ConcurrentHashMap<>();
    private volatile SharedPreferences diskPrefs;
    private volatile boolean diskChecked = false;

    public VersionedSignatureCache(String packageName, long targetVersionCode) {
        this.packageName = (packageName != null) ? packageName : "";
        this.targetVersionCode = targetVersionCode;
    }

    public static long resolveTargetVersionCode(ClassLoader cl, String packageName) {
        try {
            Class<?> atCls = Class.forName("android.app.ActivityThread", false, cl);
            Object app = XposedHelpers.callStaticMethod(atCls, "currentApplication");
            if (app instanceof Context) {
                PackageInfo pi = ((Context) app).getPackageManager().getPackageInfo(packageName, 0);
                return ApiCompat.getPackageVersionCode(pi);
            }
        } catch (Throwable ignored) {}
        return 0L;
    }

    public synchronized void bindContext(Context context) {
        if (diskChecked || context == null) return;
        diskChecked = true;
        try {
            SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            long savedVer = sp.getLong(KEY_TARGET_VER, -1L);
            if (targetVersionCode > 0L && savedVer != targetVersionCode) {
                sp.edit().clear().putLong(KEY_TARGET_VER, targetVersionCode).apply();
            } else {
                for (java.util.Map.Entry<String, ?> entry : sp.getAll().entrySet()) {
                    if (entry.getValue() instanceof String) {
                        memCache.putIfAbsent(entry.getKey(), (String) entry.getValue());
                    }
                }
            }
            diskPrefs = sp;
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("sig_cache_bind", packageName, t);
        }
    }

    /**
     * Resuelve la primera clase existente dentro de una lista ordenada de candidatos (API 36 -> 33)
     * y memoriza el ganador por longVersionCode.
     */
    public Class<?> resolveFirstClass(String cacheKey, ClassLoader cl, String... orderedCandidates) {
        if (cl == null || orderedCandidates == null || orderedCandidates.length == 0) return null;

        String cachedName = memCache.get(cacheKey);
        if (cachedName != null) {
            if (cachedName.isEmpty()) return null;
            Class<?> cls = XposedHelpers.findClassIfExists(cachedName, cl);
            if (cls != null) return cls;
            memCache.remove(cacheKey);
        }

        for (String candidate : orderedCandidates) {
            if (candidate == null || candidate.isEmpty()) continue;
            Class<?> cls = XposedHelpers.findClassIfExists(candidate, cl);
            if (cls != null) {
                persist(cacheKey, candidate);
                return cls;
            }
        }

        persist(cacheKey, "");
        return null;
    }

    /**
     * Busca métodos candidatos (incluyendo variantes R8 -$$Nest$m...) usando nombre exacto o prefijo/sufijo.
     */
    public Method resolveMethodByCandidates(Class<?> cls, String cacheKey, String... methodNames) {
        if (cls == null || methodNames == null) return null;
        String cached = memCache.get(cacheKey);
        if (cached != null && !cached.isEmpty()) {
            Method m = findDeclaredOrSuperMethod(cls, cached);
            if (m != null) return m;
        }

        for (String name : methodNames) {
            if (name == null || name.isEmpty()) continue;
            Method m = findDeclaredOrSuperMethod(cls, name);
            if (m != null) {
                persist(cacheKey, m.getName());
                return m;
            }
        }
        return null;
    }

    private Method findDeclaredOrSuperMethod(Class<?> cls, String name) {
        Class<?> c = cls;
        while (c != null && c != Object.class) {
            for (Method m : c.getDeclaredMethods()) {
                if (name.equals(m.getName())) {
                    m.setAccessible(true);
                    return m;
                }
            }
            c = c.getSuperclass();
        }
        return null;
    }

    private void persist(String key, String value) {
        if (key == null || value == null) return;
        memCache.put(key, value);
        SharedPreferences sp = diskPrefs;
        if (sp != null) {
            try {
                sp.edit().putString(key, value).apply();
            } catch (Throwable ignored) {}
        }
    }
}

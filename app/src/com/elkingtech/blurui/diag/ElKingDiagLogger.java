package com.elkingtech.blurui.diag;

import android.util.Log;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registrador diagnóstico deduplicado para procesos inyectados y app de ajustes.
 * Garantiza cero escrituras en disco y una sola emisión por clave de evento (cero spam en onDraw),
 * escribiendo en android.util.Log (etiqueta ElKingDiag) y en XposedBridge.log si está presente.
 */
public final class ElKingDiagLogger {
    public static final String TAG = "ElKingDiag";
    private static final int MAX_KEYS = 512;
    private static final int RING_CAPACITY = 140;

    private static final ElKingDiagLogger INSTANCE = new ElKingDiagLogger();

    private final ConcurrentHashMap<String, Boolean> emittedKeys = new ConcurrentHashMap<>();
    private final ArrayDeque<String> recentLines = new ArrayDeque<>(RING_CAPACITY);
    private volatile Method xposedLogMethod;
    private volatile boolean xposedLookupDone = false;

    private ElKingDiagLogger() {}

    public static ElKingDiagLogger get() {
        return INSTANCE;
    }

    public static ElKingDiagLogger getInstance() {
        return INSTANCE;
    }

    /** Registra el inicio de sesión del módulo sobre la app objetivo una sola vez por proceso/versión. */
    public static void logSessionStart(String targetPkg, String targetVersion, String moduleVersion) {
        String pkg = safe(targetPkg);
        String ver = safe(targetVersion);
        String mod = safe(moduleVersion);
        INSTANCE.emitOnce(
                "session:" + pkg + ":" + ver + ":" + mod,
                true,
                "SESSION_START pkg=" + pkg + " targetVer=" + ver + " moduleVer=" + mod);
    }

    /** Registra el resultado de instalación o ejecución de un hook sin repetir entradas idénticas. */
    public static void logHookResult(String hookName, boolean success, String detail) {
        String name = safe(hookName);
        INSTANCE.emitOnce(
                "hook:" + name + ":" + success,
                success,
                "HOOK[" + name + "] ok=" + success + " detail=" + safe(detail));
    }

    /** Registra compilación o fallo de un RuntimeShader / RenderEffect deduplicado por resultado. */
    public static void logShaderResult(String shaderName, boolean success, String errorMessage) {
        String name = safe(shaderName);
        INSTANCE.emitOnce(
                "shader:" + name + ":" + success + ":" + safe(errorMessage),
                success,
                "SHADER[" + name + "] ok=" + success + " detail=" + safe(errorMessage));
    }

    /**
     * Registra la ruta gráfica elegida para una vista/superficie una sola vez por combinación
     * vista-ruta-aceleración para mantener 0 impacto en FPS dentro de onDraw/dispatchDraw.
     */
    public static void logRenderRoute(String viewTag, String route, boolean hwAccel, String blurMode) {
        String vt = safe(viewTag);
        String rt = safe(route);
        String bm = safe(blurMode);
        INSTANCE.emitOnce(
                "route:" + vt + ":" + rt + ":" + hwAccel + ":" + bm,
                true,
                "RENDER_ROUTE[" + vt + "] route=" + rt + " hwAccel=" + hwAccel + " blurMode=" + bm);
    }

    /** Registra una falla única capturada en bloques try/catch críticos. */
    public static void logFailureOnce(String key, String detail, Throwable error) {
        String errMsg = (error != null)
                ? (error.getClass().getSimpleName() + ": " + safe(error.getMessage()))
                : "none";
        INSTANCE.emitOnce(
                "fail:" + safe(key) + ":" + errMsg,
                false,
                "FAIL[" + safe(key) + "] " + safe(detail) + " err=" + errMsg);
    }

    /** Devuelve las trazas recientes retenidas en memoria para adjuntar al reporte diagnóstico. */
    public static List<String> getRecentEntries() {
        synchronized (INSTANCE.recentLines) {
            return new ArrayList<>(INSTANCE.recentLines);
        }
    }

    private void emitOnce(String dedupKey, boolean infoLevel, String message) {
        if (dedupKey == null || message == null) return;
        if (emittedKeys.size() >= MAX_KEYS) {
            emittedKeys.clear();
        }
        if (emittedKeys.putIfAbsent(dedupKey, Boolean.TRUE) != null) {
            return;
        }
        String formatted = "[ElKingDiag] " + message;
        try {
            if (infoLevel) {
                Log.i(TAG, formatted);
            } else {
                Log.w(TAG, formatted);
            }
        } catch (Throwable ignored) {}

        synchronized (recentLines) {
            if (recentLines.size() >= RING_CAPACITY) {
                recentLines.removeFirst();
            }
            recentLines.addLast(formatted);
        }
        writeToXposedBridgeIfPresent(formatted);
    }

    private void writeToXposedBridgeIfPresent(String message) {
        try {
            if (!xposedLookupDone) {
                xposedLookupDone = true;
                Class<?> bridgeCls = Class.forName("de.robv.android.xposed.XposedBridge");
                xposedLogMethod = bridgeCls.getMethod("log", String.class);
            }
            Method m = xposedLogMethod;
            if (m != null) {
                m.invoke(null, message);
            }
        } catch (Throwable ignored) {
            // En el proceso normal de configuración no existe XposedBridge; se ignora de forma segura.
        }
    }

    private static String safe(String v) {
        if (v == null) return "";
        String cleaned = v.replace('\n', ' ').replace('\r', ' ').trim();
        return cleaned.length() > 240 ? cleaned.substring(0, 240) : cleaned;
    }
}

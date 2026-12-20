package com.elkingtech.blurui.diag;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.elkingtech.blurui.BlurPrefs;
import com.elkingtech.blurui.RomDetector;
import com.elkingtech.blurui.compat.ApiCompat;
import com.elkingtech.blurui.i18n.UiStrings;
import com.elkingtech.blurui.glass.LiquidGlassRenderer;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Recolector diagnóstico en segundo plano para reportes de bugs en Android 13-16.
 * Captura cabecera técnica, logcat filtrado con timeout de 4 s, sanitiza datos personales
 * y genera fullMarkdown (máx. 350 líneas) + urlSafeBody compatible con GitHub Issues (<5000 chars URL).
 */
public final class DiagnosticReportExporter {
    public static final int MAX_FULL_LINES = 350;
    private static final long LOGCAT_TIMEOUT_SEC = 4L;
    private static final int MAX_LOGCAT_LINES = 250;
    private static final int MAX_LSPOSD_LOG_LINES = 100;

    private static final String[] LOG_KEYWORDS = new String[]{
            "ElKingDiag", "BlurMainHook", "LiquidGlass", "RuntimeShader", "RenderEffect",
            "OpenGLRenderer", "Skia", "LSPosed", "Xposed",
            "NoSuchMethodError", "NoSuchFieldError", "ClassNotFoundException",
            "IllegalArgumentException", "VerifyError", "Exception", "Error"
    };

    private static final String[] LSPD_KEYWORDS = new String[]{
            "ElKingDiag", "BlurMainHook", "LiquidGlass", "RuntimeShader",
            "Exception", "Error", "VerifyError", "NoSuchMethodError",
            "NoSuchFieldError", "ClassNotFoundException", "IllegalArgumentException"
    };

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("(?<!\\d)(?:\\+?\\d{1,3}[\\s.\\-]?)?(?:\\(?\\d{3}\\)?[\\s.\\-]?){2}\\d{3,4}(?!\\d)");
    private static final Pattern USER_PATH_PATTERN =
            Pattern.compile("(?i)(?:/storage/emulated/\\d+/[^\\s]+|/data/user/\\d+/[^\\s]+|/sdcard/[^\\s]+|[A-Z]:\\\\Users\\\\[^\\s]+|/Users/[^\\s]+|/home/[^\\s]+)");

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread th = new Thread(r, "ElKingDiagExporter");
        th.setDaemon(true);
        return th;
    });

    public static final class ReportPayload {
        public final String issueTitle;
        public final String fullMarkdown;
        public final String urlSafeBody;
        public final int apiLevel;
        public final String deviceModel;
        public final String moduleVersion;

        ReportPayload(
                String issueTitle,
                String fullMarkdown,
                String urlSafeBody,
                int apiLevel,
                String deviceModel,
                String moduleVersion) {
            this.issueTitle = issueTitle;
            this.fullMarkdown = fullMarkdown;
            this.urlSafeBody = urlSafeBody;
            this.apiLevel = apiLevel;
            this.deviceModel = deviceModel;
            this.moduleVersion = moduleVersion;
        }
    }

    private DiagnosticReportExporter() {}

    public static void showBugReportDialog(
            final Activity activity,
            final String moduleVersion,
            final LiquidGlassRenderer.Config cfg,
            final boolean isEs) {
        showBugReportDialog(activity, moduleVersion, cfg, isEs ? UiStrings.LANG_ES : UiStrings.LANG_EN);
    }

    public static void showBugReportDialog(
            final Activity activity,
            final String moduleVersion,
            final LiquidGlassRenderer.Config cfg,
            final String langCode) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        final String effLang = UiStrings.resolveEffectiveLang(langCode);

        final Dialog dlg = new Dialog(activity);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        float density = activity.getResources().getDisplayMetrics().density;
        int p16 = Math.round(16f * density);
        int p12 = Math.round(12f * density);
        int p8 = Math.round(8f * density);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p16, p16, p16, p16);
        box.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(cfg, 24f * density, true));

        boolean frosted = (cfg != null && cfg.style == BlurPrefs.STYLE_FROSTED);
        int titleColor = frosted ? 0xFF07101E : 0xFFD4AF37;
        int textColor = frosted ? 0xFF0E1B2E : Color.WHITE;
        int subColor = frosted ? 0xFF334B68 : 0xFFA9C0D8;

        TextView titleTv = new TextView(activity);
        titleTv.setText(UiStrings.get(effLang, UiStrings.K_BUG_TITLE));
        titleTv.setTextColor(titleColor);
        titleTv.setTextSize(16f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(titleTv);

        TextView descTv = new TextView(activity);
        descTv.setText(UiStrings.get(effLang, UiStrings.K_BUG_DESC));
        descTv.setTextColor(subColor);
        descTv.setTextSize(12f);
        descTv.setPadding(0, p8, 0, p12);
        box.addView(descTv);

        final EditText noteInput = new EditText(activity);
        noteInput.setHint(UiStrings.get(effLang, UiStrings.K_BUG_HINT));
        noteInput.setHintTextColor(0xFF7D93AC);
        noteInput.setTextColor(textColor);
        noteInput.setTextSize(13f);
        noteInput.setMinLines(3);
        noteInput.setMaxLines(5);
        noteInput.setGravity(Gravity.TOP | Gravity.START);
        noteInput.setPadding(p12, p12, p12, p12);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(frosted ? 0x33FFFFFF : 0x66070B12);
        inputBg.setCornerRadius(12f * density);
        inputBg.setStroke(Math.max(1, Math.round(density)), 0x6600E5FF);
        noteInput.setBackground(inputBg);
        box.addView(noteInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = p12;
        box.addView(btnRow, brLp);

        TextView cancelBtn = new TextView(activity);
        cancelBtn.setText(UiStrings.get(effLang, UiStrings.K_CANCEL));
        cancelBtn.setTextColor(0xFFFF8A80);
        cancelBtn.setTextSize(13f);
        cancelBtn.setTypeface(Typeface.DEFAULT_BOLD);
        cancelBtn.setGravity(Gravity.CENTER);
        cancelBtn.setPadding(p12, p12, p12, p12);
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setColor(0x28FF5252);
        cancelBg.setCornerRadius(12f * density);
        cancelBg.setStroke(Math.max(1, Math.round(density)), 0x88FF5252);
        cancelBtn.setBackground(cancelBg);
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cLp.rightMargin = p8;
        btnRow.addView(cancelBtn, cLp);

        TextView sendBtn = new TextView(activity);
        sendBtn.setText(UiStrings.get(effLang, UiStrings.K_BUG_COLLECT_BTN));
        sendBtn.setTextColor(0xFF070B12);
        sendBtn.setTextSize(13f);
        sendBtn.setTypeface(Typeface.DEFAULT_BOLD);
        sendBtn.setGravity(Gravity.CENTER);
        sendBtn.setPadding(p12, p12, p12, p12);
        GradientDrawable sendBg = new GradientDrawable();
        sendBg.setColor(0xFF00E5FF);
        sendBg.setCornerRadius(12f * density);
        sendBg.setStroke(Math.max(1, Math.round(density)), Color.WHITE);
        sendBtn.setBackground(sendBg);
        sendBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String userNote = noteInput.getText() != null ? noteInput.getText().toString().trim() : "";
                dlg.dismiss();
                collectAndDispatchAsync(activity, moduleVersion, userNote, effLang);
            }
        });
        btnRow.addView(sendBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f));

        dlg.setContentView(box);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        dlg.show();
    }

    private static void collectAndDispatchAsync(
            final Activity activity,
            final String moduleVersion,
            final String userNote,
            final String langCode) {
        final String effLang = UiStrings.resolveEffectiveLang(langCode);
        Toast.makeText(activity,
                UiStrings.get(effLang, UiStrings.K_BUG_COLLECTING),
                Toast.LENGTH_SHORT).show();

        final Context appCtx = activity.getApplicationContext();
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                final ReportPayload payload = buildReport(appCtx, moduleVersion, userNote);
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        GitHubBugReportDispatcher.dispatch(activity, payload, effLang);
                    }
                });
            }
        });
    }

    public static ReportPayload buildReport(Context ctx, String moduleVersion, String rawUserNote) {
        String model = safeText(Build.MODEL, "Unknown");
        String manufacturer = safeText(Build.MANUFACTURER, "Unknown");
        String device = safeText(Build.DEVICE, "Unknown");
        String release = safeText(Build.VERSION.RELEASE, String.valueOf(Build.VERSION.SDK_INT));
        int sdk = Build.VERSION.SDK_INT;

        String hwuiRenderer = safeText(RomDetector.getProp("debug.hwui.renderer", ""), "auto");
        String eglDriver = safeText(RomDetector.getProp("ro.hardware.egl", ""), "unknown");
        String sfBlur = safeText(RomDetector.getProp("ro.surface_flinger.supports_background_blur", ""), "unset");
        String sysUiVer = resolveTargetVersionInfo(ctx, "com.android.systemui");

        SharedPreferences sp = BlurPrefs.getPrefs(ctx);
        int routePref = sp.getInt(BlurPrefs.KEY_RENDER_ROUTE, BlurPrefs.ROUTE_AUTO);
        int effRoute = BlurPrefs.resolveEffectiveRenderRoute(routePref);
        String routeStr = (effRoute == BlurPrefs.ROUTE_DIRECT_SHADER)
                ? "RutaA_DirectSetInputShader"
                : "RutaB_RenderNodeEffect";
        boolean worldReadable = BlurPrefs.isWorldReadableActive(ctx);

        StringBuilder header = new StringBuilder();
        header.append("### Descripción del fallo / Bug Description\n");
        String cleanNote = sanitize(rawUserNote);
        header.append(cleanNote.isEmpty() ? "_Sin descripción adicional._" : cleanNote).append("\n\n");
        header.append("### Cabecera Técnica / Environment\n");
        header.append("- **Módulo:** ElKing BlurUI v").append(safeText(moduleVersion, "unknown")).append("\n");
        header.append("- **Android:** ").append(release).append(" (API ").append(sdk).append(")\n");
        header.append("- **Dispositivo:** ").append(manufacturer).append(" ").append(model)
                .append(" (`").append(device).append("`)\n");
        header.append("- **ROM:** ").append(sanitize(RomDetector.getSummary())).append("\n");
        header.append("- **SystemUI:** ").append(sysUiVer).append("\n");
        header.append("- **HWUI / EGL:** `debug.hwui.renderer=").append(hwuiRenderer)
                .append("`, `ro.hardware.egl=").append(eglDriver)
                .append("`, `sf_blur=").append(sfBlur).append("`\n");
        header.append("- **Ruta AGSL:** ").append(routeStr).append(" (pref=").append(routePref)
                .append(", XSharedPrefs=").append(worldReadable).append(")\n");

        List<String> diagLines = ElKingDiagLogger.getRecentEntries();
        List<String> rootLogLines = new ArrayList<>();
        String rootNote = captureFilteredLogsWithTimeout(rootLogLines);

        List<String> criticalLines = new ArrayList<>();
        List<String> otherLines = new ArrayList<>();
        for (String line : diagLines) {
            String sLine = sanitize(line);
            if (isCriticalLine(sLine)) criticalLines.add(sLine);
            else otherLines.add(sLine);
        }
        for (String line : rootLogLines) {
            String sLine = sanitize(line);
            if (isCriticalLine(sLine)) criticalLines.add(sLine);
            else otherLines.add(sLine);
        }

        StringBuilder full = new StringBuilder();
        full.append(header);
        full.append("\n### Trazas Diagnósticas / Filtered Logs\n");
        if (rootNote != null) {
            full.append("> ").append(rootNote).append("\n");
        }
        full.append("```text\n");
        int usedLines = countLines(full.toString());
        int budget = Math.max(20, MAX_FULL_LINES - usedLines - 2);
        int written = 0;
        for (String line : criticalLines) {
            if (written >= budget) break;
            full.append(line).append("\n");
            written++;
        }
        for (String line : otherLines) {
            if (written >= budget) break;
            full.append(line).append("\n");
            written++;
        }
        if (written == 0) {
            full.append("(Sin eventos filtrados recientes)\n");
        }
        full.append("```\n");

        String fullMarkdown = enforceMaxLines(full.toString(), MAX_FULL_LINES);
        String urlSafeBody = buildUrlSafeBody(header.toString(), rootNote, criticalLines, otherLines);
        String issueTitle = String.format(Locale.US, "[API %d] %s - Reporte Liquid Glass", sdk, model);

        return new ReportPayload(issueTitle, fullMarkdown, urlSafeBody, sdk, model, moduleVersion);
    }

    private static String buildUrlSafeBody(
            String header,
            String rootNote,
            List<String> criticalLines,
            List<String> otherLines) {
        StringBuilder sb = new StringBuilder();
        sb.append(header);
        sb.append("\n### Errores Críticos / Key Diagnostics\n");
        if (rootNote != null) {
            sb.append("> ").append(rootNote).append("\n");
        }
        sb.append("```text\n");
        int maxRawChars = 2200;
        for (String line : criticalLines) {
            if (sb.length() + line.length() + 16 > maxRawChars) break;
            sb.append(line).append("\n");
        }
        for (String line : otherLines) {
            if (sb.length() + line.length() + 16 > maxRawChars) break;
            sb.append(line).append("\n");
        }
        sb.append("```\n");
        sb.append("\n_(El reporte completo fue copiado al portapapeles; pégalo aquí si deseas añadir más detalle.)_");
        return sb.toString();
    }

    private static String captureFilteredLogsWithTimeout(List<String> out) {
        List<String> logcatLines = new ArrayList<>();
        String logcatNote = runRootTailCommand(
                "logcat -d -v time -s ElKingDiag:V LSPosed:W Xposed:W OpenGLRenderer:E AndroidRuntime:E",
                LOG_KEYWORDS,
                MAX_LOGCAT_LINES,
                false,
                logcatLines,
                "logcat");
        out.addAll(logcatLines);

        List<String> lspdLines = new ArrayList<>();
        String lspdNote = runRootTailCommand(
                "if [ -d /data/adb/lspd/log ]; then for f in /data/adb/lspd/log/modules_*.log; do [ -f \"$f\" ] && tail -n 400 \"$f\"; done; fi",
                LSPD_KEYWORDS,
                MAX_LSPOSD_LOG_LINES,
                true,
                lspdLines,
                "lspd");
        if (!lspdLines.isEmpty()) {
            out.add("--- /data/adb/lspd/log/modules_*.log ---");
            out.addAll(lspdLines);
        }

        if (logcatNote != null && lspdNote != null) {
            return logcatNote;
        }
        return logcatNote;
    }

    private static String runRootTailCommand(
            String shellCmd,
            final String[] filterKeywords,
            final int maxTailLines,
            final boolean requireKeywordMatch,
            List<String> out,
            final String label) {
        Process proc = null;
        try {
            proc = Runtime.getRuntime().exec(new String[]{
                    "su", "-c", shellCmd
            });
            final Process ref = proc;
            final ArrayDeque<String> tailRing = new ArrayDeque<>(maxTailLines);
            Thread readerThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    try (BufferedReader br = new BufferedReader(
                            new InputStreamReader(ref.getInputStream(), "UTF-8"))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (requireKeywordMatch && !matchesAnyKeyword(line, filterKeywords)) {
                                continue;
                            }
                            if (tailRing.size() >= maxTailLines) {
                                tailRing.removeFirst();
                            }
                            tailRing.addLast(line);
                        }
                    } catch (Throwable ignored) {}
                }
            }, "ElKingLogReader-" + label);
            readerThread.setDaemon(true);
            readerThread.start();

            boolean finished = proc.waitFor(LOGCAT_TIMEOUT_SEC, TimeUnit.SECONDS);
            if (!finished) {
                proc.destroyForcibly();
                readerThread.join(300L);
                out.addAll(tailRing);
                return "Timeout (4s) leyendo " + label + " root; se adjuntan líneas parciales.";
            }
            readerThread.join(400L);
            int code = proc.exitValue();
            out.addAll(tailRing);
            if (code != 0) {
                return "Permiso root no concedido o " + label + " restringido (exit=" + code + ").";
            }
            return null;
        } catch (Throwable t) {
            return "Sin acceso root para " + label + " (" + t.getClass().getSimpleName() + ").";
        } finally {
            if (proc != null) {
                try {
                    proc.destroy();
                } catch (Throwable ignored) {}
            }
        }
    }

    private static boolean matchesAnyKeyword(String line, String[] keywords) {
        if (line == null || line.isEmpty() || keywords == null) return false;
        for (String kw : keywords) {
            if (line.contains(kw)) return true;
        }
        return false;
    }

    private static boolean isCriticalLine(String line) {
        if (line == null) return false;
        return line.contains("ok=false")
                || line.contains("FAIL[")
                || line.contains("Error")
                || line.contains("Exception")
                || line.contains("SkSL")
                || line.contains("VerifyError");
    }

    public static String sanitize(String input) {
        if (input == null) return "";
        String s = input;
        s = EMAIL_PATTERN.matcher(s).replaceAll("[REDACTED_EMAIL]");
        s = USER_PATH_PATTERN.matcher(s).replaceAll("[REDACTED_PATH]");
        s = PHONE_PATTERN.matcher(s).replaceAll("[REDACTED_PHONE]");
        return s;
    }

    private static String resolveTargetVersionInfo(Context ctx, String pkg) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, 0);
            long vc = ApiCompat.getPackageVersionCode(pi);
            String vn = (pi.versionName != null) ? pi.versionName : "unknown";
            return vn + " (code=" + vc + ")";
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    private static String safeText(String val, String defVal) {
        if (val == null) return defVal;
        String t = val.trim();
        return t.isEmpty() ? defVal : t;
    }

    private static int countLines(String s) {
        if (s == null || s.isEmpty()) return 0;
        int n = 1;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '\n') n++;
        }
        return n;
    }

    private static String enforceMaxLines(String text, int maxLines) {
        String[] lines = text.split("\n", -1);
        if (lines.length <= maxLines) return text;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < maxLines - 1; i++) {
            sb.append(lines[i]).append("\n");
        }
        sb.append("```");
        return sb.toString();
    }
}

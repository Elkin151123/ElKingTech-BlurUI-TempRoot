package com.elkingtech.blurui.diag;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import com.elkingtech.blurui.UpdateChecker;
import com.elkingtech.blurui.i18n.UiStrings;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/**
 * Despachador híbrido de reportes de bugs hacia GitHub Issues:
 * - Modo por defecto (GITHUB_ISSUE_PROXY_URL vacío, sin requerir permiso INTERNET):
 *   copia el Markdown completo al portapapeles, construye la URL segura (<5000 chars)
 *   y abre el formulario de GitHub Issues en el navegador.
 * - Modo proxy opcional (si se configura GITHUB_ISSUE_PROXY_URL):
 *   envía JSON vía POST (timeout 6s) y cae al modo navegador si falla la red.
 */
public final class GitHubBugReportDispatcher {
    private static final String OWNER = extractOwner(UpdateChecker.REPO_SLUG);
    private static final String REPO = extractRepo(UpdateChecker.REPO_SLUG);
    private static final String GITHUB_ISSUE_PROXY_URL = "";
    private static final int MAX_ENCODED_URL_CHARS = 5000;
    private static final int PROXY_TIMEOUT_MS = 6000;

    private static final ExecutorService NET_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread th = new Thread(r, "ElKingIssueDispatcher");
        th.setDaemon(true);
        return th;
    });

    private GitHubBugReportDispatcher() {}

    public static void dispatch(
            final Activity activity,
            final DiagnosticReportExporter.ReportPayload payload,
            final boolean isEs) {
        dispatch(activity, payload, isEs ? UiStrings.LANG_ES : UiStrings.LANG_EN);
    }

    public static void dispatch(
            final Activity activity,
            final DiagnosticReportExporter.ReportPayload payload,
            final String langCode) {
        if (activity == null || payload == null || activity.isFinishing() || activity.isDestroyed()) return;
        final String effLang = UiStrings.resolveEffectiveLang(langCode);

        if (!GITHUB_ISSUE_PROXY_URL.isEmpty()) {
            final Handler mainHandler = new Handler(Looper.getMainLooper());
            NET_EXECUTOR.execute(new Runnable() {
                @Override
                public void run() {
                    final String createdUrl = tryPostToProxy(payload);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (createdUrl != null) {
                                String msg = createdUrl.startsWith("https://")
                                        ? UiStrings.fmt(effLang, UiStrings.K_GH_CREATED, createdUrl)
                                        : UiStrings.get(effLang, UiStrings.K_GH_SUBMITTED);
                                Toast.makeText(activity, msg, Toast.LENGTH_LONG).show();
                            } else {
                                openBrowserFallback(activity, payload, effLang);
                            }
                        }
                    });
                }
            });
            return;
        }

        openBrowserFallback(activity, payload, effLang);
    }

    private static String tryPostToProxy(DiagnosticReportExporter.ReportPayload payload) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(GITHUB_ISSUE_PROXY_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(PROXY_TIMEOUT_MS);
            conn.setReadTimeout(PROXY_TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            JSONObject json = new JSONObject();
            json.put("title", payload.issueTitle);
            json.put("body", payload.fullMarkdown);
            json.put("apiLevel", payload.apiLevel);
            json.put("model", payload.deviceModel);
            json.put("moduleVersion", payload.moduleVersion);

            byte[] bytes = json.toString().getBytes("UTF-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
                os.flush();
            }
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                String respText = readResponseText(conn.getInputStream());
                try {
                    JSONObject respJson = new JSONObject(respText);
                    String issueUrl = respJson.optString("url", "");
                    return !issueUrl.isEmpty() ? issueUrl : "OK";
                } catch (Throwable ignored) {
                    return "OK";
                }
            }
            return null;
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("gh_proxy_post", "Fallback a navegador", t);
            return null;
        } finally {
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {}
            }
        }
    }

    private static String readResponseText(InputStream is) {
        if (is == null) return "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static void openBrowserFallback(
            Activity activity,
            DiagnosticReportExporter.ReportPayload payload,
            String langCode) {
        String effLang = UiStrings.resolveEffectiveLang(langCode);
        copyToClipboard(activity, payload.fullMarkdown);
        Toast.makeText(activity,
                UiStrings.get(effLang, UiStrings.K_GH_COPIED),
                Toast.LENGTH_SHORT).show();

        String issueUrl = buildSafeIssueUrl(payload.issueTitle, payload.urlSafeBody);
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(issueUrl));
            activity.startActivity(intent);
        } catch (Throwable t) {
            ElKingDiagLogger.logFailureOnce("gh_browser_intent", issueUrl, t);
            Toast.makeText(activity,
                    UiStrings.get(effLang, UiStrings.K_GH_NO_BROWSER),
                    Toast.LENGTH_LONG).show();
        }
    }

    public static String buildSafeIssueUrl(String title, String body) {
        String safeTitle = (title != null) ? title : "Bug Report";
        String safeBody = (body != null) ? body : "";

        for (int limit = safeBody.length(); limit >= 0; ) {
            String candidateBody = (limit < safeBody.length())
                    ? (safeBody.substring(0, limit) + "\n...\n_(Full report copied to clipboard)_")
                    : safeBody;
            Uri uri = new Uri.Builder()
                    .scheme("https")
                    .authority("github.com")
                    .appendPath(OWNER)
                    .appendPath(REPO)
                    .appendPath("issues")
                    .appendPath("new")
                    .appendQueryParameter("title", safeTitle)
                    .appendQueryParameter("labels", "bug")
                    .appendQueryParameter("body", candidateBody)
                    .build();
            String url = uri.toString();
            if (url.length() <= MAX_ENCODED_URL_CHARS || limit == 0) {
                return url;
            }
            limit = Math.max(0, limit - 280);
        }
        return UpdateChecker.BUG_REPORT_URL;
    }

    private static void copyToClipboard(Context ctx, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("ElKingBlurUI_DiagReport", text));
            }
        } catch (Throwable ignored) {}
    }

    private static String extractOwner(String slug) {
        if (slug != null && slug.contains("/")) {
            return slug.substring(0, slug.indexOf('/'));
        }
        return "Elkin151123";
    }

    private static String extractRepo(String slug) {
        if (slug != null && slug.contains("/")) {
            return slug.substring(slug.indexOf('/') + 1);
        }
        return "ElKingTech-BlurUI-TempRoot";
    }
}

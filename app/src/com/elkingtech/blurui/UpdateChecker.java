package com.elkingtech.blurui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Non-blocking GitHub Releases update checker supporting stable and beta pre-releases.
 */
public final class UpdateChecker {
    public static final String REPO_SLUG = "Elkin151123/ElKingTech-BlurUI-TempRoot";
    public static final String BUG_REPORT_URL =
            "https://github.com/" + REPO_SLUG + "/issues/new?template=bug_report.yml";
    private static final String RELEASES_API =
            "https://api.github.com/repos/" + REPO_SLUG + "/releases?per_page=10";

    public static final class Result {
        public boolean hasUpdate;
        public String latestTag;
        public boolean isPrerelease;
        public String downloadUrl;
        public String releaseUrl;
        public String changelog;
        public String error;
    }

    public interface Callback {
        void onResult(Result result);
    }

    private UpdateChecker() {}

    public static void check(final Context ctx, final String currentVersion, final Callback cb) {
        if (cb == null) return;
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                final Result res = fetchLatest(currentVersion);
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(res);
                    }
                });
            }
        }, "ElKingUpdateChecker");
        worker.setDaemon(true);
        worker.start();
    }

    private static Result fetchLatest(String currentVersion) {
        Result res = new Result();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(RELEASES_API);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "ElKingTech-Updater");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                res.error = "HTTP " + code;
                return res;
            }

            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            br.close();

            JSONArray arr = new JSONArray(sb.toString());
            JSONObject bestObj = null;
            String bestTag = null;

            for (int i = 0; i < arr.length(); i++) {
                JSONObject rel = arr.optJSONObject(i);
                if (rel == null || rel.optBoolean("draft", false)) continue;
                String tag = rel.optString("tag_name", "").trim();
                if (tag.isEmpty()) continue;
                if (bestObj == null || compareVersions(tag, bestTag) > 0) {
                    bestObj = rel;
                    bestTag = tag;
                }
            }

            if (bestObj == null) {
                res.hasUpdate = false;
                res.latestTag = currentVersion;
                return res;
            }

            res.latestTag = bestTag;
            res.isPrerelease = bestObj.optBoolean("prerelease", false);
            res.releaseUrl = bestObj.optString("html_url", "https://github.com/" + REPO_SLUG + "/releases");
            res.downloadUrl = res.releaseUrl;

            JSONArray assets = bestObj.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) continue;
                    String name = asset.optString("name", "");
                    if (name.toLowerCase().endsWith(".apk")) {
                        String dl = asset.optString("browser_download_url", "");
                        if (!dl.isEmpty()) {
                            res.downloadUrl = dl;
                            break;
                        }
                    }
                }
            }

            String rawBody = bestObj.optString("body", "").replace("\r", "").trim();
            if (rawBody.length() > 260) {
                rawBody = rawBody.substring(0, 257).trim() + "...";
            }
            res.changelog = rawBody;
            res.hasUpdate = compareVersions(bestTag, currentVersion) > 0;
        } catch (Throwable t) {
            res.error = t.getClass().getSimpleName();
        } finally {
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {}
            }
        }
        return res;
    }

    public static int compareVersions(String a, String b) {
        String va = normalize(a);
        String vb = normalize(b);

        String[] partsA = va.split("-", 2);
        String[] partsB = vb.split("-", 2);

        String[] numsA = partsA[0].split("\\.");
        String[] numsB = partsB[0].split("\\.");
        int maxBase = Math.max(numsA.length, numsB.length);
        for (int i = 0; i < maxBase; i++) {
            int na = i < numsA.length ? parseIntSafe(numsA[i]) : 0;
            int nb = i < numsB.length ? parseIntSafe(numsB[i]) : 0;
            if (na != nb) return Integer.compare(na, nb);
        }

        boolean hasPreA = partsA.length > 1 && !partsA[1].isEmpty();
        boolean hasPreB = partsB.length > 1 && !partsB[1].isEmpty();
        if (!hasPreA && !hasPreB) return 0;
        if (!hasPreA) return 1;
        if (!hasPreB) return -1;

        String[] preA = partsA[1].split("\\.");
        String[] preB = partsB[1].split("\\.");
        int maxPre = Math.max(preA.length, preB.length);
        for (int i = 0; i < maxPre; i++) {
            if (i >= preA.length) return -1;
            if (i >= preB.length) return 1;
            String ta = preA[i];
            String tb = preB[i];
            boolean numA = isDigits(ta);
            boolean numB = isDigits(tb);
            if (numA && numB) {
                int cmp = Integer.compare(parseIntSafe(ta), parseIntSafe(tb));
                if (cmp != 0) return cmp;
            } else if (numA != numB) {
                return numA ? -1 : 1;
            } else {
                int cmp = ta.compareToIgnoreCase(tb);
                if (cmp != 0) return cmp;
            }
        }
        return 0;
    }

    private static String normalize(String v) {
        if (v == null) return "0";
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1).trim();
        }
        return s.isEmpty() ? "0" : s;
    }

    private static boolean isDigits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) return false;
        }
        return true;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Throwable ignored) {
            return 0;
        }
    }
}

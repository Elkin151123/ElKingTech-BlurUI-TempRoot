/**
 * Cloudflare Worker proxy opcional para crear GitHub Issues de ElKing BlurUI
 * sin incrustar tokens ni credenciales dentro del APK.
 *
 * Variables/Secretos requeridos en Cloudflare Workers:
 * - env.GH_TOKEN : Personal Access Token (scope public_repo / issues:write)
 * - env.GH_REPO  : "Elkin151123/ElKingTech-BlurUI-TempRoot"
 */
const MAX_PAYLOAD_BYTES = 65 * 1024;

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: corsHeaders(),
      });
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed" }, 405);
    }

    if (!env.GH_TOKEN || !env.GH_REPO) {
      return jsonResponse({ error: "Worker secrets GH_TOKEN / GH_REPO not configured" }, 500);
    }

    const contentLen = Number(request.headers.get("content-length") || "0");
    if (contentLen > MAX_PAYLOAD_BYTES) {
      return jsonResponse({ error: "Payload exceeds 65 KB limit" }, 413);
    }

    const rawBody = await request.text();
    if (new TextEncoder().encode(rawBody).length > MAX_PAYLOAD_BYTES) {
      return jsonResponse({ error: "Payload exceeds 65 KB limit" }, 413);
    }

    let payload;
    try {
      payload = JSON.parse(rawBody);
    } catch {
      return jsonResponse({ error: "Invalid JSON payload" }, 400);
    }

    const title = String(payload?.title || "").trim().slice(0, 140);
    const body = String(payload?.body || "").trim();
    const apiLevelNum = Number.parseInt(String(payload?.apiLevel || ""), 10);
    if (!title || !body || !Number.isFinite(apiLevelNum)) {
      return jsonResponse({ error: "Missing title, body, or apiLevel" }, 400);
    }

    const labels = ["bug", `android-${apiLevelNum}`];

    const ghResp = await fetch(`https://api.github.com/repos/${env.GH_REPO}/issues`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${env.GH_TOKEN}`,
        Accept: "application/vnd.github+json",
        "Content-Type": "application/json",
        "User-Agent": "ElKingTech-DiagWorker/1.0",
      },
      body: JSON.stringify({
        title,
        body,
        labels,
      }),
    });

    if (!ghResp.ok) {
      const errText = await ghResp.text();
      return jsonResponse({ error: "GitHub API error", status: ghResp.status, detail: errText.slice(0, 300) }, 502);
    }

    const created = await ghResp.json();
    return jsonResponse({ ok: true, number: created.number, url: created.html_url }, 201);
  },
};

function corsHeaders() {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type",
  };
}

function jsonResponse(obj, status) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...corsHeaders(),
    },
  });
}

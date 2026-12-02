const TTL_SECONDS = 120;
const PIN_PATTERN = /^\d{6}$/;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders() });
    }
    if (url.pathname === "/health" && request.method === "GET") {
      return json({ ok: true, service: "ALIN4K pairing" });
    }
    if (url.pathname.startsWith("/v1/official/")) {
      return proxyOfficialSubscription(request, env, url);
    }
    // Rate-limit both PIN creation and PIN submissions by the Cloudflare edge IP.
    // The CF-Connecting-IP header is added by Cloudflare, not trusted from clients.
    if (request.method === "POST" &&
        (url.pathname === "/v1/pairings" ||
         (url.pathname.startsWith("/v1/pairings/") && url.pathname.endsWith("/send")))) {
      const clientIp = request.headers.get("CF-Connecting-IP") || "unknown";
      const limiter = env.PAIRING_SESSIONS.get(env.PAIRING_SESSIONS.idFromName("rate:" + clientIp));
      const limitResponse = await limiter.fetch("https://pairing.internal/rate-check", { method: "POST" });
      if (limitResponse.status === 429) {
        return json({ error: "محاولات كثيرة. انتظر دقيقة ثم حاول مجدداً." }, 429);
      }
    }

    if (url.pathname === "/v1/pairings" && request.method === "POST") {
      for (let attempt = 0; attempt < 8; attempt++) {
        const pin = String(crypto.getRandomValues(new Uint32Array(1))[0] % 1000000).padStart(6, "0");
        const receiverToken = randomToken();
        const id = env.PAIRING_SESSIONS.idFromName(pin);
        const stub = env.PAIRING_SESSIONS.get(id);
        const result = await stub.fetch("https://pairing.internal/init", {
          method: "POST",
          headers: { "content-type": "application/json" },
          body: JSON.stringify({ receiverToken, expiresAt: Date.now() + TTL_SECONDS * 1000 })
        });
        if (result.status === 201) {
          const data = await result.json();
          return json({ pin, receiverToken, expiresAt: data.expiresAt }, 201);
        }
      }
      return json({ error: "تعذر إنشاء رمز الآن. حاول مجدداً." }, 503);
    }

    const match = url.pathname.match(/^\/v1\/pairings\/(\d{6})\/(send|status|accept|receive)$/);
    if (!match) return json({ error: "المسار غير موجود." }, 404);
    const [, pin, action] = match;
    if (!PIN_PATTERN.test(pin)) return json({ error: "رمز غير صالح." }, 400);
    const stub = env.PAIRING_SESSIONS.get(env.PAIRING_SESSIONS.idFromName(pin));
    return stub.fetch(new Request("https://pairing.internal/" + action, request));
  }
};

export class PairingSession {
  constructor(state) { this.state = state; }

  async alarm() {
    const session = await this.state.storage.get("session");
    if (!session || session.expiresAt <= Date.now()) await this.state.storage.delete("session");
  }

  async fetch(request) {
    const path = new URL(request.url).pathname;
    const now = Date.now();

    // A separate Durable Object ID per source IP provides a shared, cross-instance
    // limit for PIN submissions. Keep only timestamps, never the IP itself.
    if (path === "/rate-check" && request.method === "POST") {
      const attempts = (await this.state.storage.get("sendAttempts") || [])
        .filter(timestamp => timestamp > now - 60_000);
      if (attempts.length >= 8) {
        await this.state.storage.put("sendAttempts", attempts);
        return json({ error: "Too many attempts." }, 429);
      }
      attempts.push(now);
      await this.state.storage.put("sendAttempts", attempts);
      return json({ allowed: true });
    }

    let session = await this.state.storage.get("session");

    if (path === "/init" && request.method === "POST") {
      const input = await request.json();
      if (session && session.expiresAt > now) return json({ error: "رمز مستخدم." }, 409);
      session = {
        receiverToken: input.receiverToken,
        expiresAt: input.expiresAt,
        profile: null,
        accepted: false
      };
      await this.state.storage.put("session", session);
      await this.state.storage.setAlarm(session.expiresAt);
      return json({ expiresAt: session.expiresAt }, 201);
    }

    if (!session || session.expiresAt <= now) {
      await this.state.storage.delete("session");
      return json({ error: "انتهت صلاحية الرمز. أنشئ رمزاً جديداً." }, 410);
    }

    if (path === "/send" && request.method === "POST") {
      if (session.profile) return json({ error: "تم إرسال بيانات إلى هذا الرمز مسبقاً." }, 409);
      let profile;
      try { profile = await request.json(); } catch {
        return json({ error: "صيغة بيانات الاشتراك غير صحيحة." }, 400);
      }
      if (!profile || typeof profile !== "object" ||
          !["Xtream", "M3U"].includes(profile.type) ||
          typeof profile.serverUrl !== "string" || profile.serverUrl.length > 2048 ||
          !/^https?:\/\//i.test(profile.serverUrl) ||
          typeof profile.name !== "string" || profile.name.length > 100 ||
          (profile.type === "Xtream" &&
            (typeof profile.username !== "string" || !profile.username ||
             typeof profile.password !== "string" || !profile.password ||
             profile.username.length > 256 || profile.password.length > 512))) {
        return json({ error: "بيانات الاشتراك غير مكتملة أو غير صالحة." }, 400);
      }
      if (JSON.stringify(profile).length > 12000) return json({ error: "حجم البيانات كبير." }, 413);
      session.profile = profile;
      await this.state.storage.put("session", session);
      return json({ sent: true, message: "تم إرسال الطلب. ينتظر موافقة الجهاز المستقبل." });
    }

    const auth = request.headers.get("Authorization") || "";
    if (auth !== "Bearer " + session.receiverToken) return json({ error: "رمز الجهاز المستقبل غير صحيح." }, 401);

    if (path === "/status" && request.method === "GET") {
      return json({ pending: !!session.profile, accepted: session.accepted, expiresAt: session.expiresAt });
    }
    if (path === "/accept" && request.method === "POST") {
      if (!session.profile) return json({ error: "لا يوجد اشتراك بانتظار الموافقة." }, 409);
      session.accepted = true;
      await this.state.storage.put("session", session);
      return json({ accepted: true });
    }
    if (path === "/receive" && request.method === "GET") {
      if (!session.accepted || !session.profile) return json({ error: "يجب الموافقة على النقل أولاً." }, 403);
      const profile = session.profile;
      await this.state.storage.delete("session");
      return json(profile);
    }
    return json({ error: "العملية غير مدعومة." }, 404);
  }
}

async function proxyOfficialSubscription(request, env, url) {
  if (request.method !== "GET" && request.method !== "HEAD") {
    return json({ error: "Method not allowed." }, 405);
  }
  const providerUrl = env.OFFICIAL_PROVIDER_URL;
  const providerUser = env.OFFICIAL_PROVIDER_USERNAME;
  const providerPass = env.OFFICIAL_PROVIDER_PASSWORD;
  const clientToken = env.OFFICIAL_CLIENT_TOKEN;
  if (!providerUrl || !providerUser || !providerPass || !clientToken) {
    return json({ error: "الاشتراك الرسمي غير مهيأ على الخادم بعد." }, 503);
  }

  const prefix = "/v1/official";
  let upstream;
  if (url.pathname === prefix + "/player_api.php") {
    const suppliedUser = url.searchParams.get("username") || "";
    const suppliedPass = url.searchParams.get("password") || "";
    if (suppliedUser !== "alin4k" || suppliedPass !== clientToken) {
      return json({ error: "Unauthorized." }, 401);
    }
    try {
      upstream = new URL(providerUrl);
    } catch {
      return json({ error: "Official provider configuration is invalid." }, 503);
    }
    upstream.pathname = upstream.pathname.replace(/\/$/, "") + "/player_api.php";
    upstream.search = "";
    url.searchParams.forEach((value, key) => {
      if (key !== "username" && key !== "password") upstream.searchParams.set(key, value);
    });
    upstream.searchParams.set("username", providerUser);
    upstream.searchParams.set("password", providerPass);
  } else {
    const match = url.pathname.match(/^\/v1\/official\/(live|movie|series)\/([^/]+)\/([^/]+)\/([^/]+)$/);
    if (!match || match[2] !== "alin4k" || match[3] !== clientToken) {
      return json({ error: "Not found." }, 404);
    }
    try {
      upstream = new URL(providerUrl);
    } catch {
      return json({ error: "Official provider configuration is invalid." }, 503);
    }
    const [, kind, , , file] = match;
    upstream.pathname = upstream.pathname.replace(/\/$/, "") + "/" + kind + "/" +
      encodeURIComponent(providerUser) + "/" + encodeURIComponent(providerPass) + "/" + file;
    upstream.search = "";
  }

  let upstreamResponse;
  try {
    upstreamResponse = await fetch(upstream.toString(), {
      method: request.method,
      headers: { "User-Agent": "ALIN4K/4.1.5", "Accept": "*/*" },
      redirect: "follow",
      cf: { cacheTtl: 0, cacheEverything: false }
    });
  } catch {
    return json({ error: "تعذر الاتصال بمصدر الاشتراك الرسمي." }, 502);
  }

  if (url.pathname === prefix + "/player_api.php") {
    const body = await upstreamResponse.text();
    if (!upstreamResponse.ok) return json({ error: "تعذر تحميل بيانات الاشتراك الرسمي." }, 502);
    try {
      const data = JSON.parse(body);
      const providerHostname = new URL(providerUrl).hostname.toLowerCase();
      const sanitized = removeProviderUrls(data, providerHostname);
      return new Response(JSON.stringify(sanitized), {
        status: 200,
        headers: {
          "content-type": "application/json; charset=utf-8",
          "cache-control": "no-store",
          "access-control-allow-origin": "*"
        }
      });
    } catch {
      return json({ error: "استجابة مصدر الاشتراك غير صالحة." }, 502);
    }
  }

  const headers = new Headers();
  const contentType = upstreamResponse.headers.get("content-type");
  if (contentType) headers.set("content-type", contentType);
  headers.set("cache-control", "no-store");
  headers.set("access-control-allow-origin", "*");
  return new Response(upstreamResponse.body, { status: upstreamResponse.status, headers });
}

function removeProviderUrls(value, providerHostname) {
  if (typeof value === "string") {
    return providerHostname && value.toLowerCase().includes(providerHostname) ? "" : value;
  }
  if (Array.isArray(value)) return value.map(item => removeProviderUrls(item, providerHostname));
  if (!value || typeof value !== "object") return value;
  const clean = {};
  for (const [key, item] of Object.entries(value)) {
    if (["direct_source", "stream_url", "stream_url_hls", "url"].includes(key.toLowerCase())) continue;
    clean[key] = removeProviderUrls(item, providerHostname);
  }
  return clean;
}

function randomToken() {
  const bytes = crypto.getRandomValues(new Uint8Array(32));
  return Array.from(bytes, b => b.toString(16).padStart(2, "0")).join("");
}
function corsHeaders() {
  return { "access-control-allow-origin": "*", "access-control-allow-methods": "GET,POST,OPTIONS", "access-control-allow-headers": "content-type,authorization" };
}
function json(value, status = 200) {
  return new Response(JSON.stringify(value), { status, headers: { "content-type": "application/json; charset=utf-8", ...corsHeaders(), "cache-control": "no-store" } });
}

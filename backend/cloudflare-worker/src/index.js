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
      const profile = await request.json();
      if (!["Xtream", "M3U"].includes(profile.type) ||
          typeof profile.serverUrl !== "string" || !/^https?:\/\//i.test(profile.serverUrl) ||
          (profile.type === "Xtream" && (!profile.username || !profile.password))) {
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

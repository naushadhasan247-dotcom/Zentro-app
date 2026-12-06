import { RtcTokenBuilder } from "npm:agora-token@2.0.7";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return jsonResponse({ error: "Method not allowed" }, 405);

  const authorization = request.headers.get("Authorization");
  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const appCertificate = Deno.env.get("AGORA_APP_CERTIFICATE");
  if (!authorization?.startsWith("Bearer ") || !supabaseUrl || !anonKey) {
    return jsonResponse({ error: "A valid signed-in session is required" }, 401);
  }
  if (!appCertificate) return jsonResponse({ error: "Agora token service is not configured" }, 503);

  let authResponse: Response;
  try {
    authResponse = await fetch(`${supabaseUrl}/auth/v1/user`, {
      headers: { apikey: anonKey, Authorization: authorization },
    });
  } catch {
    return jsonResponse({ error: "Authentication service is temporarily unavailable" }, 502);
  }
  if (!authResponse.ok) return jsonResponse({ error: "Invalid or expired session" }, 401);

  let payload: { room_id?: unknown; uid?: unknown };
  try {
    payload = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON" }, 400);
  }
  if (
    typeof payload.room_id !== "string" ||
    !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(payload.room_id) ||
    typeof payload.uid !== "number" ||
    !Number.isInteger(payload.uid) ||
    payload.uid < 1 ||
    payload.uid > 0xffffffff
  ) {
    return jsonResponse({ error: "Invalid room or Agora user ID" }, 400);
  }

  const rpcHeaders = {
    apikey: anonKey,
    Authorization: authorization,
    "Content-Type": "application/json",
  };
  let membershipResponse: Response;
  try {
    membershipResponse = await fetch(`${supabaseUrl}/rest/v1/rpc/is_call_room_member`, {
      method: "POST",
      headers: rpcHeaders,
      body: JSON.stringify({ p_room_id: payload.room_id }),
    });
  } catch {
    return jsonResponse({ error: "Could not verify call-room authorization" }, 502);
  }
  if (!membershipResponse.ok) {
    return jsonResponse({ error: "Could not verify call-room authorization" }, 502);
  }
  if ((await membershipResponse.text()).trim() !== "true") {
    return jsonResponse({ error: "Calls require an authorized mutual-follow room" }, 403);
  }

  let configResponse: Response;
  try {
    configResponse = await fetch(
      `${supabaseUrl}/rest/v1/app_config?id=eq.1&select=calling_mode,agora_app_id`,
      { headers: { apikey: anonKey, Authorization: `Bearer ${anonKey}` } },
    );
  } catch {
    return jsonResponse({ error: "Could not load Agora configuration" }, 502);
  }
  if (!configResponse.ok) return jsonResponse({ error: "Could not load Agora configuration" }, 502);

  let config: Array<{ calling_mode?: unknown; agora_app_id?: unknown }>;
  try {
    config = await configResponse.json();
  } catch {
    return jsonResponse({ error: "Agora configuration returned invalid data" }, 502);
  }
  const appId = config[0]?.agora_app_id;
  const mode = config[0]?.calling_mode;
  if (mode !== "AGORA" && mode !== "AUTO") {
    return jsonResponse({ error: "Agora calling is disabled by the administrator" }, 403);
  }
  if (typeof appId !== "string" || !/^[a-fA-F0-9]{32}$/.test(appId)) {
    return jsonResponse({ error: "Agora App ID is not configured" }, 503);
  }

  try {
    const expiresInSeconds = 60 * 60;
    const token = RtcTokenBuilder.buildTokenWithUidAndPrivilege(
      appId,
      appCertificate,
      payload.room_id,
      payload.uid,
      expiresInSeconds,
      expiresInSeconds,
      expiresInSeconds,
      expiresInSeconds,
      expiresInSeconds,
    );
    return jsonResponse({ app_id: appId, token, expires_in: expiresInSeconds });
  } catch {
    return jsonResponse({ error: "Could not generate an Agora call token" }, 500);
  }
});

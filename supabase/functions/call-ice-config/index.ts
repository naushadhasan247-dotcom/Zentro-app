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

function toBase64(bytes: Uint8Array): string {
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary);
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return jsonResponse({ error: "Method not allowed" }, 405);

  const authorization = request.headers.get("Authorization");
  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  if (!authorization?.startsWith("Bearer ") || !supabaseUrl || !anonKey) {
    return jsonResponse({ error: "A valid signed-in session is required" }, 401);
  }

  let authResponse: Response;
  try {
    authResponse = await fetch(`${supabaseUrl}/auth/v1/user`, {
      headers: { apikey: anonKey, Authorization: authorization },
    });
  } catch {
    return jsonResponse({ error: "Authentication service is temporarily unavailable" }, 502);
  }
  if (!authResponse.ok) return jsonResponse({ error: "Invalid or expired session" }, 401);

  let payload: { room_id?: unknown };
  try {
    payload = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON" }, 400);
  }
  if (
    typeof payload.room_id !== "string" ||
    !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(payload.room_id)
  ) {
    return jsonResponse({ error: "Invalid call room" }, 400);
  }

  let membershipResponse: Response;
  try {
    membershipResponse = await fetch(`${supabaseUrl}/rest/v1/rpc/is_call_room_member`, {
      method: "POST",
      headers: {
        apikey: anonKey,
        Authorization: authorization,
        "Content-Type": "application/json",
      },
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

  const configuredStunUrls = (Deno.env.get("CALL_STUN_URLS") || Deno.env.get("CALL_STUN_URL") || "")
    .split(",")
    .map((url) => url.trim())
    .filter((url) => /^stuns?:[a-z0-9.-]+(?::\d+)?(?:\?[a-z0-9=&._-]+)?$/i.test(url));
  const stunUrls = [...new Set([
    "stun:stun.l.google.com:19302",
    "stun:stun1.l.google.com:19302",
    ...configuredStunUrls,
  ])];
  const iceServers: Array<Record<string, unknown>> = [{ urls: stunUrls }];
  const turnUrls = (Deno.env.get("TURN_URLS") || "")
    .split(",")
    .map((url) => url.trim())
    .filter((url) => /^turns?:[a-z0-9.-]+(?::\d+)?(?:\?[a-z0-9=&._-]+)?$/i.test(url));
  const sharedSecret = Deno.env.get("TURN_SHARED_SECRET");
  if (turnUrls.length > 0 && sharedSecret) {
    const expiresAt = Math.floor(Date.now() / 1000) + 60 * 60;
    const user = await authResponse.json() as { id?: string };
    if (!user.id) return jsonResponse({ error: "Authenticated user identity is missing" }, 401);
    const username = `${expiresAt}:${user.id}`;
    const key = await crypto.subtle.importKey(
      "raw",
      new TextEncoder().encode(sharedSecret),
      { name: "HMAC", hash: "SHA-1" },
      false,
      ["sign"],
    );
    const signature = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(username));
    iceServers.push({
      urls: turnUrls,
      username,
      credential: toBase64(new Uint8Array(signature)),
    });
  }

  return jsonResponse({
    ice_servers: iceServers,
    turn_configured: iceServers.length > 1,
  });
});

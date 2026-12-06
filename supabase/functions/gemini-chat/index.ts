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
  if (request.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (request.method !== "POST") return jsonResponse({ error: "Method not allowed" }, 405);

  const authorization = request.headers.get("Authorization");
  const apiKey = Deno.env.get("SUPABASE_ANON_KEY");
  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const geminiKey = Deno.env.get("GEMINI_API_KEY");
  if (!authorization?.startsWith("Bearer ") || !apiKey || !supabaseUrl) {
    return jsonResponse({ error: "Authentication required" }, 401);
  }
  if (!geminiKey) return jsonResponse({ error: "AI service is not configured" }, 503);

  const authResponse = await fetch(`${supabaseUrl}/auth/v1/user`, {
    headers: { apikey: apiKey, Authorization: authorization },
  });
  if (!authResponse.ok) return jsonResponse({ error: "Invalid or expired session" }, 401);

  let payload: { prompt?: unknown; history?: unknown };
  try {
    payload = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON" }, 400);
  }
  if (typeof payload.prompt !== "string" || !payload.prompt.trim() || payload.prompt.length > 4000) {
    return jsonResponse({ error: "Prompt must contain 1-4000 characters" }, 400);
  }
  const history = Array.isArray(payload.history) ? payload.history.slice(-6) : [];
  if (history.some((turn) =>
    typeof turn?.text !== "string" || turn.text.length > 4000 || typeof turn?.is_user !== "boolean"
  )) {
    return jsonResponse({ error: "Invalid conversation history" }, 400);
  }

  const contents = history.map((turn) => ({
    role: turn.is_user ? "user" : "model",
    parts: [{ text: turn.text }],
  }));
  contents.push({ role: "user", parts: [{ text: payload.prompt.trim() }] });

  const response = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(geminiKey)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        contents,
        systemInstruction: {
          parts: [{
            text: "You are a concise, helpful assistant in Zentro. Reply in the user's language.",
          }],
        },
        generationConfig: { temperature: 0.7, maxOutputTokens: 600 },
      }),
    },
  );
  if (!response.ok) return jsonResponse({ error: "AI provider request failed" }, 502);

  const result = await response.json();
  const text = result?.candidates?.[0]?.content?.parts
    ?.map((part: { text?: string }) => part.text ?? "")
    .join("")
    .trim();
  if (!text) return jsonResponse({ error: "AI provider returned no response" }, 502);
  return jsonResponse({ text });
});

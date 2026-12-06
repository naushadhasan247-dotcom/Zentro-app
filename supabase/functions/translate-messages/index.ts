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

const supportedLanguages = new Set(["en", "hi", "ur", "ar", "es", "fr"]);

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

  let payload: {
    messages?: unknown;
    target_language?: unknown;
    force?: unknown;
  };
  try {
    payload = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON" }, 400);
  }
  if (
    typeof payload.target_language !== "string" ||
    !supportedLanguages.has(payload.target_language)
  ) {
    return jsonResponse({ error: "Unsupported target language" }, 400);
  }
  if (!Array.isArray(payload.messages) || payload.messages.length < 1 || payload.messages.length > 25) {
    return jsonResponse({ error: "Provide between 1 and 25 messages" }, 400);
  }

  const messages = payload.messages as Array<{ message_id?: unknown; text?: unknown }>;
  if (messages.some((message) =>
    typeof message.message_id !== "string" || message.message_id.length < 1 ||
    message.message_id.length > 128 || typeof message.text !== "string" ||
    message.text.length < 1 || message.text.length > 4000
  )) {
    return jsonResponse({ error: "Invalid message id or text length" }, 400);
  }
  const uniqueById = new Map<string, { message_id: string; text: string }>();
  for (const message of messages) {
    const messageId = message.message_id as string;
    uniqueById.set(messageId, {
      message_id: messageId,
      text: (message.text as string).trim(),
    });
  }
  const uniqueMessages = [...uniqueById.values()];
  if (uniqueMessages.some((message) => !message.text)) {
    return jsonResponse({ error: "Message text cannot be blank" }, 400);
  }

  const rpcHeaders = {
    apikey: anonKey,
    Authorization: authorization,
    "Content-Type": "application/json",
  };
  let cachedResponse: Response;
  try {
    cachedResponse = await fetch(`${supabaseUrl}/rest/v1/rpc/get_my_message_translations`, {
      method: "POST",
      headers: rpcHeaders,
      body: JSON.stringify({
        p_message_ids: uniqueMessages.map((message) => message.message_id),
        p_target_language: payload.target_language,
      }),
    });
  } catch {
    return jsonResponse({ error: "Could not reach the translation cache" }, 502);
  }
  if (!cachedResponse.ok) return jsonResponse({ error: "Could not load saved translations" }, 502);
  let cachedRows: Array<{ message_id: string; translated_text: string }>;
  try {
    cachedRows = await cachedResponse.json();
  } catch {
    return jsonResponse({ error: "Translation cache returned invalid data" }, 502);
  }
  const translations = new Map<string, string>();
  if (payload.force !== true) {
    for (const row of cachedRows) translations.set(row.message_id, row.translated_text);
  }
  const missing = uniqueMessages.filter((message) => !translations.has(message.message_id));

  if (missing.length > 0) {
    const googleKey = Deno.env.get("GOOGLE_TRANSLATION_API_KEY");
    if (!googleKey) return jsonResponse({ error: "Translation service is not configured" }, 503);

    const url = new URL("https://translation.googleapis.com/language/translate/v2");
    url.searchParams.set("key", googleKey);
    const form = new URLSearchParams({ target: payload.target_language, format: "text" });
    missing.forEach((message) => form.append("q", message.text));
    let providerResponse: Response;
    try {
      providerResponse = await fetch(url, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: form.toString(),
      });
    } catch {
      return jsonResponse({ error: "Translation provider is temporarily unavailable" }, 502);
    }
    if (!providerResponse.ok) return jsonResponse({ error: "Translation provider request failed" }, 502);

    let providerBody: {
      data?: { translations?: Array<{ translatedText?: unknown }> };
    };
    try {
      providerBody = await providerResponse.json();
    } catch {
      return jsonResponse({ error: "Translation provider returned invalid data" }, 502);
    }
    const providerTranslations = providerBody?.data?.translations;
    if (!Array.isArray(providerTranslations) || providerTranslations.length !== missing.length) {
      return jsonResponse({ error: "Translation provider returned an incomplete response" }, 502);
    }

    const savedItems: Array<{ message_id: string; translated_text: string }> = [];
    for (const [index, message] of missing.entries()) {
      const translated = providerTranslations[index]?.translatedText;
      if (typeof translated !== "string" || !translated.trim()) {
        return jsonResponse({ error: "Translation provider returned invalid text" }, 502);
      }
      savedItems.push({ message_id: message.message_id, translated_text: translated });
    }

    let saveResponse: Response;
    try {
      saveResponse = await fetch(`${supabaseUrl}/rest/v1/rpc/save_my_message_translations`, {
        method: "POST",
        headers: rpcHeaders,
        body: JSON.stringify({
          p_translations: savedItems,
          p_target_language: payload.target_language,
        }),
      });
    } catch {
      return jsonResponse({ error: "Could not reach the translation cache" }, 502);
    }
    if (!saveResponse.ok) return jsonResponse({ error: "Could not save translations securely" }, 502);
    for (const item of savedItems) {
      translations.set(item.message_id, item.translated_text);
    }
  }

  return jsonResponse({
    translations: uniqueMessages.map((message) => ({
      message_id: message.message_id,
      translated_text: translations.get(message.message_id),
    })),
  });
});

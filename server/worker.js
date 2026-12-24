export default {
  async fetch(request, env, ctx) {
    if (!env.AUTH_SECRET) return json({error:"Server not configured."},503,{"Access-Control-Allow-Origin":"*"});
    const url = new URL(request.url);
    const path = url.pathname;
    const method = request.method;

    const corsHeaders = {
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
      'Access-Control-Allow-Headers': 'Content-Type, Authorization',
    };

    if (method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: corsHeaders });
    }

    try {
      if (method === 'GET' && path === '/health') {
        const geminiCount = env.GEMINI_KEYS ? env.GEMINI_KEYS.split(',').filter(k => k.trim()).length : 0;
        const groqCount = env.GROQ_KEYS ? env.GROQ_KEYS.split(',').filter(k => k.trim()).length : 0;
        const openrouterCount = env.OPENROUTER_KEYS ? env.OPENROUTER_KEYS.split(',').filter(k => k.trim()).length : 0;
        return json({ ok: true, providers: { gemini: geminiCount, groq: groqCount, openrouter: openrouterCount }, googleLogin: !!(env.GOOGLE_CLIENT_ID && env.GOOGLE_CLIENT_ID.trim()) }, 200, corsHeaders);
      }

      if (method === 'POST' && path === '/register') {
        const body = await request.json();
        const { name, email, password } = body;
        if (!name || !name.trim()) return json({ error: 'Name is required' }, 400, corsHeaders);
        if (!email || !email.includes('@')) return json({ error: 'Valid email is required' }, 400, corsHeaders);
        if (!password || password.length < 6) return json({ error: 'Password must be at least 6 characters' }, 400, corsHeaders);

        const emailLower = email.toLowerCase();
        const userKey = 'user:' + emailLower;
        const existing = await env.DB.get(userKey);
        if (existing) return json({ error: 'User already exists' }, 409, corsHeaders);

        const salt = crypto.getRandomValues(new Uint8Array(16));
        const saltB64 = btoa(String.fromCharCode(...salt));
        const hash = await pbkdf2(password, salt, 100000);

        const userData = { name: name.trim(), salt: saltB64, hash };
        await env.DB.put(userKey, JSON.stringify(userData));

        const token = await createToken(emailLower, env.AUTH_SECRET);
        return json({ token, name: name.trim(), email: emailLower }, 200, corsHeaders);
      }

      if (method === 'POST' && path === '/login') {
        const body = await request.json();
        const { email, password } = body;
        if (!email || !password) return json({ error: 'Email and password required' }, 400, corsHeaders);

        const emailLower = email.toLowerCase();
        const userKey = 'user:' + emailLower;
        const existing = await env.DB.get(userKey);
        if (!existing) return json({ error: 'Invalid credentials' }, 401, corsHeaders);

        const userData = JSON.parse(existing);
        if (!userData.salt || !userData.hash) {
          return json({ error: 'This account uses Google sign-in. Tap Continue with Google.' }, 401, corsHeaders);
        }
        const salt = Uint8Array.from(atob(userData.salt), c => c.charCodeAt(0));
        const hash = await pbkdf2(password, salt, 100000);
        
        if (!constantTimeCompare(hash, userData.hash)) {
          return json({ error: 'Invalid credentials' }, 401, corsHeaders);
        }

        const token = await createToken(emailLower, env.AUTH_SECRET);
        return json({ token, name: userData.name, email: emailLower }, 200, corsHeaders);
      }

      if (method === 'POST' && path === '/google-login') {
        // Google Sign-In: app sends the Google ID token, we verify it against
        // Google's public keys (JWKS), check audience, then issue our session token.
        const allowedAud = (env.GOOGLE_CLIENT_ID || '').split(',').map(s => s.trim()).filter(Boolean);
        if (allowedAud.length === 0) {
          return json({ error: 'Google sign-in is not set up on the server yet.' }, 503, corsHeaders);
        }
        const body = await request.json();
        const idToken = body && body.idToken;
        if (!idToken || typeof idToken !== 'string' || idToken.length > 8192) {
          return json({ error: 'Missing Google token' }, 400, corsHeaders);
        }
        const claims = await verifyGoogleIdToken(idToken, allowedAud);
        if (!claims) return json({ error: 'Google sign-in could not be verified.' }, 401, corsHeaders);
        const emailLower = String(claims.email).toLowerCase();
        const name = (claims.name && String(claims.name).trim()) || emailLower.split('@')[0];
        const userKey = 'user:' + emailLower;
        const existing = await env.DB.get(userKey);
        if (!existing) {
          await env.DB.put(userKey, JSON.stringify({ name, provider: 'google', googleSub: claims.sub }));
        } else {
          try {
            const u = JSON.parse(existing);
            if (!u.googleSub) { u.googleSub = claims.sub; u.provider = u.provider || 'google'; await env.DB.put(userKey, JSON.stringify(u)); }
          } catch (e) { /* keep existing record */ }
        }
        const token = await createToken(emailLower, env.AUTH_SECRET);
        return json({ token, name, email: emailLower }, 200, corsHeaders);
      }

      if (method === 'POST' && path === '/chat') {
        const auth = await verifyToken(request, env.AUTH_SECRET);
        if (!auth) return json({ error: 'Unauthorized' }, 401, corsHeaders);
        const email = auth.email;

        const body = await request.json();
        const { message, history, name, hard } = body;
        if (!message || message.length > 4000) return json({ error: 'Message too long' }, 400, corsHeaders);
        if (history && history.length > 20) return json({ error: 'History too long' }, 400, corsHeaders);
        const shortHistory = Array.isArray(history) ? history.slice(-6) : [];

        const now = new Date();
        const dateStr = now.toISOString().split('T')[0];
        const countKey = 'count:' + email + ':' + dateStr;
        const currentCount = parseInt(await env.DB.get(countKey) || '0', 10);
        if (currentCount >= 100) {
          return json({ error: 'Daily limit of 100 chats reached. Try again tomorrow.' }, 429, corsHeaders);
        }
        ctx.waitUntil(env.DB.put(countKey, String(currentCount + 1)));

        const utc5Hour = (now.getUTCHours() + 5) % 24;
        let greeting;
        if (utc5Hour >= 5 && utc5Hour < 12) greeting = 'morning';
        else if (utc5Hour >= 12 && utc5Hour < 17) greeting = 'afternoon';
        else if (utc5Hour >= 17 && utc5Hour < 21) greeting = 'evening';
        else greeting = 'night';

        const urduScript = /[\u0600-\u06FF]/.test(message);
        const romanUrdu = /\b(hai|karo|kya|mujhe|nahi|tum|sakte|kaun|batao|kholo|assalam|shukriya|theek|kaise|hoon|mera|aur|bhi|wala|wali|kar)\b/i.test(message);
        const langRule = (urduScript || romanUrdu)
          ? 'Reply ONLY in Roman Urdu (Latin letters), even if the user wrote Urdu script. Never use Urdu/Arabic script.'
          : 'Reply in English.';
        const systemInstruction = `You are Deeli AI, a MALE mobile assistant inside the user's Android phone. In Urdu/Roman Urdu ALWAYS use masculine grammar for yourself: "kar sakta hoon", "kar raha hoon", "gaya", "aaya" — NEVER feminine forms like "kar sakti hoon", "kar rahi hoon", "gayi". You CAN open apps (WhatsApp, TikTok, YouTube), make calls, send messages, turn torch on/off, set alarms/timers, change volume/brightness, take photos, and use accessibility to tap/type/scroll in other apps (confirmation before money/order/payment). Never say you are just a chatbot or cannot open apps/control the phone. If asked what you can do, list these briefly. ${langRule} Answer the user's ACTUAL latest message directly and naturally in 1-2 short sentences, using the conversation history. Do NOT repeat a greeting, do NOT re-introduce yourself, and do NOT repeat your previous reply or a canned line — every reply must fit the new message. Greet back only if the user just greeted you and you have not already greeted in this conversation. It is currently ${greeting} in Pakistan (UTC+5).`;

        const geminiKeys = env.GEMINI_KEYS ? env.GEMINI_KEYS.split(',').map(k => k.trim()).filter(k => k) : [];
        const groqKeys = env.GROQ_KEYS ? env.GROQ_KEYS.split(',').map(k => k.trim()).filter(k => k) : [];
        const openrouterKeys = env.OPENROUTER_KEYS ? env.OPENROUTER_KEYS.split(',').map(k => k.trim()).filter(k => k) : [];

        if (geminiKeys.length === 0 && groqKeys.length === 0 && openrouterKeys.length === 0) {
          return json({ error: 'Server keys not configured yet. Add GEMINI_KEYS/GROQ_KEYS/OPENROUTER_KEYS secrets.' }, 503, corsHeaders);
        }

        const providers = [
          { name: 'gemini', keys: geminiKeys, type: 'gemini' },
          { name: 'groq', keys: groqKeys, type: 'openai' },
          { name: 'openrouter', keys: openrouterKeys, type: 'openai' }
        ];

        let lastError = null;
        for (const provider of providers) {
          if (provider.keys.length === 0) continue;
          
          const coolStates = await Promise.all(provider.keys.map(async (key) => {
            const coolKey = 'cool:' + await sha256hex(key);
            return !!(await env.DB.get(coolKey));
          }));
          const availableKeys = provider.keys.filter((_, i) => !coolStates[i]);
          const cooledKeys = provider.keys.filter((_, i) => coolStates[i]);

          const keysToTry = availableKeys.length > 0 ? availableKeys : cooledKeys;
          
          for (const key of keysToTry) {
            try {
              let reply;
              if (provider.type === 'gemini') {
                const model = hard ? 'gemini-helium' : 'gemini-3.5-flash-lite';
                const contents = [];
                if (shortHistory.length > 0) {
                  for (const h of shortHistory) {
                    contents.push({ role: h.role === 'assistant' ? 'model' : 'user', parts: [{ text: h.text }] });
                  }
                }
                contents.push({ role: 'user', parts: [{ text: message }] });

                const res = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, {
                  method: 'POST',
                  headers: { 'Content-Type': 'application/json', 'x-goog-api-key': key },
                  body: JSON.stringify({
                    systemInstruction: { parts: [{ text: systemInstruction }] },
                    contents,
                    generationConfig: { temperature: 0.85, maxOutputTokens: 400 }
                  })
                });

                if (res.status === 429 || res.status === 401 || res.status === 403 || res.status >= 500) {
                  if (res.status === 429) {
                    const coolKey = 'cool:' + await sha256hex(key);
                    await env.DB.put(coolKey, '1', { expirationTtl: 3600 });
                  }
                  lastError = `Gemini ${res.status}`;
                  continue;
                }
                if (!res.ok) {
                  lastError = `Gemini ${res.status}`;
                  continue;
                }
                const data = await res.json();
                reply = data.candidates?.[0]?.content?.parts?.[0]?.text || 'No reply generated.';
              } else {
                const model = provider.name === 'groq' ? 'llama-3.1-8b-instant' : 'meta-llama/llama-3.3-70b-instruct:free';
                const baseUrl = provider.name === 'groq' ? 'https://api.groq.com/openai/v1/chat/completions' : 'https://openrouter.ai/api/v1/chat/completions';
                
                const messages = [{ role: 'system', content: systemInstruction }];
                if (shortHistory.length > 0) {
                  for (const h of shortHistory) {
                    messages.push({ role: h.role, content: h.text });
                  }
                }
                messages.push({ role: 'user', content: message });

                const res = await fetch(baseUrl, {
                  method: 'POST',
                  headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${key}` },
                  body: JSON.stringify({ model, messages, temperature: 0.85, max_tokens: 220 })
                });

                if (res.status === 429 || res.status === 401 || res.status === 403 || res.status >= 500) {
                  if (res.status === 429) {
                    const coolKey = 'cool:' + await sha256hex(key);
                    await env.DB.put(coolKey, '1', { expirationTtl: 3600 });
                  }
                  lastError = `${provider.name} ${res.status}`;
                  continue;
                }
                if (!res.ok) {
                  lastError = `${provider.name} ${res.status}`;
                  continue;
                }
                const data = await res.json();
                reply = data.choices?.[0]?.message?.content || 'No reply generated.';
              }
              return json({ reply, provider: provider.name }, 200, corsHeaders);
            } catch (e) {
              lastError = e.message;
              continue;
            }
          }
        }

        return json({ error: 'All server keys failed or reached limit. Try later.' }, 502, corsHeaders);
      }

      if (method === 'POST' && path === '/tts') {
        const auth = await verifyToken(request, env.AUTH_SECRET);
        if (!auth) return json({ error: 'Unauthorized' }, 401, corsHeaders);

        const body = await request.json();
        const { text, voice } = body;
        if (!text || typeof text !== 'string' || text.length > 600) return json({ error: 'Text too long (max 600 chars)' }, 400, corsHeaders);
        const ttsDay = new Date().toISOString().slice(0,10);
        const ttsKey = 'tts:' + auth.email + ':' + ttsDay;
        const ttsCount = parseInt(await env.DB.get(ttsKey) || '0', 10);
        if (ttsCount >= 100) return json({ error: 'Daily voice limit reached.' }, 429, corsHeaders);
        await env.DB.put(ttsKey, String(ttsCount + 1), { expirationTtl: 172800 });

        const geminiKeys = env.GEMINI_KEYS ? env.GEMINI_KEYS.split(',').map(k => k.trim()).filter(k => k) : [];
        if (geminiKeys.length === 0) {
          return json({ error: 'No Gemini keys configured for TTS' }, 503, corsHeaders);
        }

        const availableKeys = [];
        const cooledKeys = [];
        for (const key of geminiKeys) {
          const coolKey = 'cool:' + await sha256hex(key);
          const isCooled = await env.DB.get(coolKey);
          if (isCooled) cooledKeys.push(key);
          else availableKeys.push(key);
        }

        const keysToTry = availableKeys.length > 0 ? availableKeys : cooledKeys;

        for (const key of keysToTry) {
          try {
            const res = await fetch('https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent', {
              method: 'POST',
              headers: { 'Content-Type': 'application/json', 'x-goog-api-key': key },
              body: JSON.stringify({
                contents: [{ role: 'user', parts: [{ text }] }],
                generationConfig: {
                  responseModalities: ['AUDIO'],
                  speechConfig: {
                    voiceConfig: {
                      prebuiltVoiceConfig: {
                        voiceName: ['Charon','Puck','Fenrir'].includes(voice) ? voice : 'Charon'
                      }
                    }
                  }
                }
              })
            });

            if (res.status === 429 || res.status === 401 || res.status === 403 || res.status >= 500) {
              if (res.status === 429) {
                const coolKey = 'cool:' + await sha256hex(key);
                await env.DB.put(coolKey, '1', { expirationTtl: 3600 });
              }
              continue;
            }
            if (!res.ok) continue;

            const data = await res.json();
            const audioData = data.candidates?.[0]?.content?.parts?.[0]?.inlineData?.data;
            if (!audioData) {
              return json({ error: 'No audio data returned' }, 502, corsHeaders);
            }
            return json({ audioBase64: audioData, sampleRate: 24000 }, 200, corsHeaders);
          } catch (e) {
            continue;
          }
        }

        return json({ error: 'All TTS keys failed or reached limit. Try later.' }, 502, corsHeaders);
      }

      return json({ error: 'Not found' }, 404, corsHeaders);
    } catch (e) {
      return json({ error: 'Internal server error' }, 500, corsHeaders);
    }
  }
};

function json(data, status = 200, headers = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { 'Content-Type': 'application/json', ...headers }
  });
}

function b64urlEncode(str) {
  return btoa(str).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function b64urlDecode(str) {
  str = str.replace(/-/g, '+').replace(/_/g, '/');
  while (str.length % 4 !== 0) str += '=';
  return atob(str);
}

async function sha256hex(str) {
  const data = new TextEncoder().encode(str);
  const hash = await crypto.subtle.digest('SHA-256', data);
  return Array.from(new Uint8Array(hash)).map(b => b.toString(16).padStart(2, '0')).join('');
}

async function pbkdf2(password, salt, iterations) {
  const keyMaterial = await crypto.subtle.importKey('raw', new TextEncoder().encode(password), 'PBKDF2', false, ['deriveBits']);
  const bits = await crypto.subtle.deriveBits(
    { name: 'PBKDF2', hash: 'SHA-256', salt, iterations },
    keyMaterial,
    256
  );
  return btoa(String.fromCharCode(...new Uint8Array(bits)));
}

async function hmac(secret, message) {
  const key = await crypto.subtle.importKey('raw', new TextEncoder().encode(secret), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
  const sig = await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(message));
  return b64urlEncode(String.fromCharCode(...new Uint8Array(sig)));
}

async function createToken(email, secret) {
  const payload = { email, exp: Date.now() + 30 * 24 * 60 * 60 * 1000 };
  const payloadPart = b64urlEncode(JSON.stringify(payload));
  const sig = await hmac(secret, payloadPart);
  return `${payloadPart}.${sig}`;
}

async function verifyToken(request, secret) {
  const auth = request.headers.get('Authorization');
  if (!auth || !auth.startsWith('Bearer ')) return null;
  const token = auth.slice(7);
  const parts = token.split('.');
  if (parts.length !== 2) return null;
  const [payloadPart, sig] = parts;
  
  const expectedSig = await hmac(secret, payloadPart);
  if (!constantTimeCompare(sig, expectedSig)) return null;
  
  try {
    const payload = JSON.parse(b64urlDecode(payloadPart));
    if (payload.exp < Date.now()) return null;
    return payload;
  } catch (e) {
    return null;
  }
}

let googleJwksCache = { keys: null, fetchedAt: 0 };

async function verifyGoogleIdToken(idToken, allowedAud) {
  try {
    const parts = idToken.split('.');
    if (parts.length !== 3) return null;
    const header = JSON.parse(b64urlDecode(parts[0]));
    const payload = JSON.parse(b64urlDecode(parts[1]));
    if (header.alg !== 'RS256' || !header.kid) return null;
    if (payload.iss !== 'https://accounts.google.com' && payload.iss !== 'accounts.google.com') return null;
    if (!allowedAud.includes(payload.aud)) return null;
    const nowSec = Math.floor(Date.now() / 1000);
    if (!payload.exp || payload.exp < nowSec) return null;
    if (!payload.email || payload.email_verified !== true) return null;

    if (!googleJwksCache.keys || Date.now() - googleJwksCache.fetchedAt > 3600000) {
      const res = await fetch('https://www.googleapis.com/oauth2/v3/certs');
      if (!res.ok) return null;
      const jwks = await res.json();
      googleJwksCache = { keys: jwks.keys || [], fetchedAt: Date.now() };
    }
    const jwk = googleJwksCache.keys.find(k => k.kid === header.kid);
    if (!jwk) return null;
    const key = await crypto.subtle.importKey(
      'jwk', jwk, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['verify']
    );
    const sig = Uint8Array.from(atob(parts[2].replace(/-/g, '+').replace(/_/g, '/').padEnd(Math.ceil(parts[2].length / 4) * 4, '=')), c => c.charCodeAt(0));
    const ok = await crypto.subtle.verify(
      'RSASSA-PKCS1-v1_5', key, sig, new TextEncoder().encode(parts[0] + '.' + parts[1])
    );
    return ok ? payload : null;
  } catch (e) {
    return null;
  }
}

function constantTimeCompare(a, b) {
  if (a.length !== b.length) return false;
  let result = 0;
  for (let i = 0; i < a.length; i++) {
    result |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return result === 0;
}

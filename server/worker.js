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
        const hasGemini = !!(env.GEMINI_KEYS && env.GEMINI_KEYS.split(',').some(k => k.trim()));
        const hasGroq = !!(env.GROQ_KEYS && env.GROQ_KEYS.split(',').some(k => k.trim()));
        const hasOpenRouter = !!(env.OPENROUTER_KEYS && env.OPENROUTER_KEYS.split(',').some(k => k.trim()));
        return json({
          ok: true,
          version: '0.10.0',
          providers: { gemini: hasGemini, groq: hasGroq, openrouter: hasOpenRouter },
          googleLogin: !!(env.GOOGLE_CLIENT_ID && env.GOOGLE_CLIENT_ID.trim())
        }, 200, corsHeaders);
      }

      if (method === 'POST' && path === '/register') {
        const ip = request.headers.get('CF-Connecting-IP') || 'unknown';
        const regLimitKey = 'rl:reg:' + ip;
        const regCount = parseInt(await env.DB.get(regLimitKey) || '0', 10);
        if (regCount >= 10) return json({ error: 'Bohat zyada register koshishen. Thodi dair baad try karo.' }, 429, corsHeaders);
        ctx.waitUntil(env.DB.put(regLimitKey, String(regCount + 1), { expirationTtl: 3600 }));

        const body = await parseJsonBody(request);
        if (!body) return json({ error: 'Invalid JSON request' }, 400, corsHeaders);
        const { name, email, password } = body;
        if (!name || typeof name !== 'string' || !name.trim() || name.trim().length > 80) return json({ error: 'Name is required' }, 400, corsHeaders);
        if (!email || typeof email !== 'string' || !email.trim().includes('@') || email.trim().length > 200) return json({ error: 'Valid email is required' }, 400, corsHeaders);
        if (!password || typeof password !== 'string' || password.length < 6 || password.length > 200) return json({ error: 'Password must be at least 6 characters' }, 400, corsHeaders);

        const emailLower = email.trim().toLowerCase();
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
        const body = await parseJsonBody(request);
        if (!body) return json({ error: 'Invalid JSON request' }, 400, corsHeaders);
        const { email, password } = body;
        if (!email || typeof email !== 'string' || !password || typeof password !== 'string') {
          return json({ error: 'Email and password required' }, 400, corsHeaders);
        }

        const emailLower = email.trim().toLowerCase();
        const ip = request.headers.get('CF-Connecting-IP') || 'unknown';
        const loginLimitKey = 'rl:login:' + await sha256hex(ip + '|' + emailLower);
        const loginCount = parseInt(await env.DB.get(loginLimitKey) || '0', 10);
        if (loginCount >= 20) return json({ error: 'Bohat zyada login koshishen. 15 minute baad try karo.' }, 429, corsHeaders);
        ctx.waitUntil(env.DB.put(loginLimitKey, String(loginCount + 1), { expirationTtl: 900 }));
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
        const body = await parseJsonBody(request);
        if (!body) return json({ error: 'Invalid JSON request' }, 400, corsHeaders);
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

        const body = await parseJsonBody(request);
        if (!body) return json({ error: 'Invalid JSON request' }, 400, corsHeaders);
        const { message, history, name, hard } = body;
        if (!message || typeof message !== 'string' || !message.trim() || message.length > 4000) {
          return json({ error: 'Paigham khaali ya bohat lamba hai (max 4000 chars).' }, 400, corsHeaders);
        }
        if (history && (!Array.isArray(history) || history.length > 20)) {
          return json({ error: 'History too long' }, 400, corsHeaders);
        }
        const shortHistory = Array.isArray(history)
          ? history.slice(-6)
              .filter(h => h && typeof h.text === 'string' && h.text.trim())
              .map(h => ({ role: h.role === 'assistant' ? 'assistant' : 'user', text: h.text.slice(0, 2000) }))
          : [];

        const now = new Date();
        const dateStr = now.toISOString().split('T')[0];
        const countKey = 'count:' + email + ':' + dateStr;
        const currentCount = parseInt(await env.DB.get(countKey) || '0', 10);
        if (currentCount >= 100) {
          return json({ error: 'Aaj ki 100 chats ki limit poori ho gayi hai. Kal dobara koshish karo.' }, 429, corsHeaders);
        }
        ctx.waitUntil(env.DB.put(countKey, String(currentCount + 1), { expirationTtl: 172800 }));

        const utc5Hour = (now.getUTCHours() + 5) % 24;
        let greeting;
        if (utc5Hour >= 5 && utc5Hour < 12) greeting = 'morning';
        else if (utc5Hour >= 12 && utc5Hour < 17) greeting = 'afternoon';
        else if (utc5Hour >= 17 && utc5Hour < 21) greeting = 'evening';
        else greeting = 'night';

        const urduScript = /[\u0600-\u06FF]/.test(message);
        const romanUrdu = /\b(hai|karo|kya|mujhe|nahi|tum|sakte|kaun|batao|kholo|assalam|shukriya|theek|kaise|hoon|mera|aur|bhi|wala|wali|kar)\b/i.test(message);
        const langRule = (urduScript || romanUrdu)
          ? 'Reply ONLY in Roman Urdu (Latin letters), even if the user wrote Urdu script. Never use Urdu/Arabic or Devanagari script.'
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
        // Do daur: pehla fail ho (limit/429) to ruk kar aik dafa phir koshish.
        for (let pass = 0; pass < 2; pass++) {
          if (pass > 0) await sleep(1500);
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
                    await env.DB.put(coolKey, '1', { expirationTtl: 300 });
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
                    await env.DB.put(coolKey, '1', { expirationTtl: 300 });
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

        }
        return json({ error: 'Server ki saari keys abhi limit par hain. Thodi dair baad dobara koshish karo.' }, 502, corsHeaders);
      }

      if (method === 'POST' && path === '/tts') {
        const auth = await verifyToken(request, env.AUTH_SECRET);
        if (!auth) return json({ error: 'Unauthorized' }, 401, corsHeaders);

        const body = await parseJsonBody(request);
        if (!body) return json({ error: 'Invalid JSON request' }, 400, corsHeaders);
        const { text, voice, forceProvider } = body;
        if (!text || typeof text !== 'string' || text.length > 600) return json({ error: 'Text too long (max 600 chars)' }, 400, corsHeaders);
        const maleVoice = ['Charon','Puck','Fenrir'].includes(voice) ? voice : 'Charon';
        // Diagnostic: login wala user kisi aik provider ko force karke test
        // kar sakta hai (maslan Groq fallback). Limit aur auth wahi rehte hain.
        const forced = ['gemini','edge','groq'].includes(forceProvider) ? forceProvider : null;

        // Cache: aam jumlay (greeting, naam waghera) dobara banane ki zaroorat
        // nahi — limit bachta hai aur awaz foran aati hai.
        const cacheKey = 'ttscache:' + await sha256hex(maleVoice + '|' + text.trim().toLowerCase());
        const cached = forced ? null : await env.DB.get(cacheKey);
        if (cached) {
          return json({ audioBase64: cached, sampleRate: 24000, cached: true, provider: 'cache' }, 200, corsHeaders);
        }

        // Rozana limit sirf kamyab awaz par ginni jati hai, nakami par nahi.
        const ttsDay = new Date().toISOString().slice(0,10);
        const ttsKey = 'tts:' + auth.email + ':' + ttsDay;
        const ttsCount = parseInt(await env.DB.get(ttsKey) || '0', 10);
        if (ttsCount >= 300) return json({ error: 'Aaj ki awaz ki limit poori ho gayi hai, kal dobara chalegi.' }, 429, corsHeaders);

        const geminiKeys = env.GEMINI_KEYS ? env.GEMINI_KEYS.split(',').map(k => k.trim()).filter(k => k) : [];
        const groqKeys = env.GROQ_KEYS ? env.GROQ_KEYS.split(',').map(k => k.trim()).filter(k => k) : [];

        const ttsSuccess = (audioBase64, provider) => {
          ctx.waitUntil(env.DB.put(ttsKey, String(ttsCount + 1), { expirationTtl: 172800 }));
          if (audioBase64.length < 1500000) {
            ctx.waitUntil(env.DB.put(cacheKey, audioBase64, { expirationTtl: 2592000 }));
          }
          return json({ audioBase64, sampleRate: 24000, provider }, 200, corsHeaders);
        };

        // Awaz ki raftaar: Gemini Charon (~5.7s) aur Groq Troy (~2.2s)
        // dono mardana hain — race karwao, jo pehle aaye wahi chalao,
        // haarne wale ko abort kar do taake quota zaya na ho.
        const geminiOnce = async (model, signal) => {
          let retryable = false;
          const coolStates = await Promise.all(geminiKeys.map(async (k) => !!(await env.DB.get('cool:tts:' + await sha256hex(k)))));
          const avail = geminiKeys.filter((_, i) => !coolStates[i]);
          const order = avail.length > 0 ? avail : geminiKeys;
          for (const key of order) {
            try {
              const res = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'x-goog-api-key': key },
                signal,
                body: JSON.stringify({
                  contents: [{ role: 'user', parts: [{ text }] }],
                  generationConfig: {
                    responseModalities: ['AUDIO'],
                    speechConfig: {
                      voiceConfig: {
                        prebuiltVoiceConfig: { voiceName: maleVoice }
                      }
                    }
                  }
                })
              });
              if (res.status === 429) {
                retryable = true;
                ctx.waitUntil(env.DB.put('cool:tts:' + await sha256hex(key), '1', { expirationTtl: 180 }));
                continue;
              }
              if (res.status >= 500) { retryable = true; continue; }
              if (!res.ok) continue;
              const data = await res.json();
              const audioData = data.candidates?.[0]?.content?.parts?.[0]?.inlineData?.data;
              if (audioData) return { audio: audioData, retryable: false };
              retryable = true;
            } catch (e) {
              if (e && e.name === 'AbortError') throw e;
              retryable = true;
            }
          }
          return { audio: null, retryable };
        };

        let groqDetail = '';
        let raced = false;
        if (!forced && geminiKeys.length && groqKeys.length) {
          raced = true;
          const gCtrl = new AbortController();
          const qCtrl = new AbortController();
          try {
            const winner = await Promise.any([
              geminiOnce('gemini-2.5-flash-preview-tts', gCtrl.signal).then(r => {
                if (!r.audio) throw new Error('gemini no audio');
                qCtrl.abort();
                return { audio: r.audio, provider: 'gemini' };
              }),
              groqTtsPcm(groqKeys[0], text, qCtrl.signal).then(audio => {
                if (!audio) throw new Error('groq no audio');
                gCtrl.abort();
                return { audio, provider: 'groq' };
              })
            ]);
            return ttsSuccess(winner.audio, winner.provider);
          } catch (e) {
            groqDetail = 'race: dono fail';
          }
        }

        // Race na ho (forced test) ya dono fail hon to purana tartib:
        // Gemini backoff ke saath (free limit kam hai, 429 par rukna lazmi).
        if (!raced) {
          for (let attempt = 0; attempt < 3 && (!forced || forced === 'gemini'); attempt++) {
            const model = attempt === 2 ? 'gemini-2.5-pro-preview-tts' : 'gemini-2.5-flash-preview-tts';
            const r = await geminiOnce(model, undefined);
            if (r.audio) return ttsSuccess(r.audio, 'gemini');
            if (!r.retryable || attempt === 2) break;
            await sleep(attempt === 0 ? 1500 : 3000);
          }
        } else {
          // Race fail: aik aur koshish Pro TTS (alag quota) par, backoff ke baad.
          await sleep(1500);
          const r = await geminiOnce('gemini-2.5-pro-preview-tts', undefined);
          if (r.audio) return ttsSuccess(r.audio, 'gemini');
        }

        // Edge TTS Urdu mardana awaz (Asad) — muft, key nahi chahiye.
        if (env.DISABLE_EDGE_TTS !== '1' && (!forced || forced === 'edge')) try {
          const edgePcm = await edgeTtsPcm(text);
          if (edgePcm) return ttsSuccess(edgePcm, 'edge');
        } catch (e) {
          groqDetail += ' | edge: ' + (e && e.message ? e.message : 'error');
        }

        // Groq Orpheus mardana awaz (Troy). Race me pehli key fail ho chuki
        // ho to baqi keys azmao. Female/device awaz kabhi nahi.
        const groqTryKeys = forced === 'groq' ? groqKeys : (raced ? groqKeys.slice(1) : groqKeys);
        for (const key of (!forced || forced === 'groq') ? groqTryKeys : []) {
          try {
            const pcmBase64 = await groqTtsPcm(key, text);
            if (pcmBase64) return ttsSuccess(pcmBase64, 'groq');
            groqDetail += ' | groq: no audio';
          } catch (e) {
            groqDetail += ' | groq: ' + (e && e.message ? e.message : 'error');
            continue;
          }
        }

        return json({ error: 'Awaz abhi nahi ban saki, server limit par hai. Thodi dair baad dobara koshish karo.', detail: groqDetail }, 502, corsHeaders);
      }

      return json({ error: 'Not found' }, 404, corsHeaders);
    } catch (e) {
      return json({ error: 'Internal server error' }, 500, corsHeaders);
    }
  }
};

// Edge TTS (Microsoft read-aloud) Urdu mardana awaz Asad, raw PCM 24kHz.
// Muft fallback hai jab Gemini TTS limit par ho; key nahi chahiye.
async function edgeTtsPcm(text) {
  const trustedToken = '6A5AA1D4EAFF4E9FB37E23D68491D6F4';
  let ticks = BigInt(Date.now()) * 10000n + 116444736000000000n;
  ticks -= ticks % 3000000000n;
  const hashBuf = await crypto.subtle.digest(
    'SHA-256', new TextEncoder().encode(ticks.toString() + trustedToken));
  const gec = Array.from(new Uint8Array(hashBuf))
    .map(b => b.toString(16).padStart(2, '0')).join('').toUpperCase();
  const connId = crypto.randomUUID().replace(/-/g, '');
  const url = 'https://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1' +
    `?TrustedClientToken=${trustedToken}&Sec-MS-GEC=${gec}` +
    `&Sec-MS-GEC-Version=2-143.0.3650.75&ConnectionId=${connId}`;
  const resp = await fetch(url, {
    headers: {
      'Upgrade': 'websocket',
      'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0',
      'Origin': 'chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold',
      'Pragma': 'no-cache',
      'Cache-Control': 'no-cache',
      'Accept-Language': 'en-US,en;q=0.9',
      'Cookie': 'muid=' + crypto.randomUUID().replace(/-/g, '').toUpperCase() + ';'
    }
  });
  const ws = resp.webSocket;
  if (!ws) throw new Error('edge ws http ' + resp.status);
  ws.accept();

  const escaped = text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  const ts = new Date().toISOString();
  ws.send(`X-Timestamp:${ts}\r\nContent-Type:application/json; charset=utf-8\r\nPath:speech.config\r\n\r\n` +
    '{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":"false","wordBoundaryEnabled":"false"},"outputFormat":"raw-24khz-16bit-mono-pcm"}}}}');
  const ssml = `<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='ur-PK'>` +
    `<voice name='ur-PK-AsadNeural'><prosody pitch='+0Hz' rate='+0%' volume='+0%'>${escaped}</prosody></voice></speak>`;
  ws.send(`X-RequestId:${connId}\r\nContent-Type:application/ssml+xml\r\nX-Timestamp:${ts}Z\r\nPath:ssml\r\n\r\n${ssml}`);

  const parts = [];
  let total = 0;
  await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('edge timeout')), 15000);
    ws.addEventListener('message', (event) => {
      if (typeof event.data === 'string') {
        if (event.data.includes('Path:turn.end')) { clearTimeout(timer); resolve(); }
      } else {
        const buf = new Uint8Array(event.data);
        if (buf.length < 2) return;
        const headerLen = (buf[0] << 8) | buf[1];
        const header = new TextDecoder().decode(buf.subarray(2, 2 + headerLen));
        if (header.includes('Path:audio')) {
          const audio = buf.subarray(2 + headerLen);
          parts.push(audio);
          total += audio.length;
        }
      }
    });
    ws.addEventListener('close', () => { clearTimeout(timer); resolve(); });
    ws.addEventListener('error', () => { clearTimeout(timer); reject(new Error('edge ws error')); });
  });
  try { ws.close(); } catch (e) {}
  if (total === 0) return null;
  const merged = new Uint8Array(total);
  let offset = 0;
  for (const part of parts) { merged.set(part, offset); offset += part.length; }
  return bytesToBase64(merged);
}

function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms));
}

// Groq Orpheus mardana awaz (Troy). Input hadd chhoti hai, is liye jumlay
// tukron me bhej kar PCM jod dete hain. WAV header hata kar khaalis PCM
// (24kHz, 16-bit) wapas karte hain — app wahi chalati hai jo Gemini deta hai.
async function groqTtsPcm(apiKey, text, signal) {
  const chunks = [];
  let rest = text.trim();
  while (rest.length > 180) {
    let cut = rest.lastIndexOf('. ', 180);
    if (cut < 60) cut = rest.lastIndexOf(' ', 180);
    if (cut < 60) cut = 180;
    chunks.push(rest.substring(0, cut + 1).trim());
    rest = rest.substring(cut + 1).trim();
  }
  if (rest) chunks.push(rest);

  const pcmParts = [];
  let total = 0;
  for (const chunk of chunks) {
    const res = await fetch('https://api.groq.com/openai/v1/audio/speech', {
      method: 'POST',
      signal,
      headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${apiKey}` },
      body: JSON.stringify({
        model: 'canopylabs/orpheus-v1-english',
        voice: 'troy',
        input: chunk,
        response_format: 'wav',
        // App PCM ko 24kHz par chalati hai; Groq ka default 48kHz hai,
        // is liye sample_rate lazmi hai warna awaz aadhi raftaar par aayegi.
        sample_rate: 24000
      })
    });
    if (!res.ok) { const t = await res.text(); throw new Error(res.status + ' ' + t.slice(0, 180)); }
    const wav = new Uint8Array(await res.arrayBuffer());
    const pcm = wavDataChunk(wav);
    if (!pcm || pcm.length === 0) {
      const head = Array.from(wav.subarray(0, 16)).map(b => b.toString(16).padStart(2, '0')).join('');
      throw new Error('groq audio parse fail len=' + wav.length + ' type=' + (res.headers.get('content-type') || '?') + ' head=' + head);
    }
    pcmParts.push(pcm);
    total += pcm.length;
  }
  const merged = new Uint8Array(total);
  let offset = 0;
  for (const part of pcmParts) { merged.set(part, offset); offset += part.length; }
  return bytesToBase64(merged);
}

function wavDataChunk(wav) {
  // RIFF header (12 bytes) ke baad chunks: id(4) + size(4 LE) + data.
  let pos = 12;
  while (pos + 8 <= wav.length) {
    const id = String.fromCharCode(wav[pos], wav[pos + 1], wav[pos + 2], wav[pos + 3]);
    // Groq streamed WAV bhejta hai: RIFF/data size aksar 0xffffffff hota
    // hai. Unsigned parho aur file ki hadd par clamp karo, warna size
    // negative ban kar audio khaali nikalta hai.
    const size = (wav[pos + 4] | (wav[pos + 5] << 8) | (wav[pos + 6] << 16) | (wav[pos + 7] << 24)) >>> 0;
    if (id === 'data') {
      return wav.subarray(pos + 8, Math.min(wav.length, pos + 8 + size));
    }
    pos += 8 + size + (size % 2);
  }
  return null;
}

function bytesToBase64(bytes) {
  let binary = '';
  const step = 8192;
  for (let i = 0; i < bytes.length; i += step) {
    binary += String.fromCharCode(...bytes.subarray(i, i + step));
  }
  return btoa(binary);
}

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

async function parseJsonBody(request) {
  try {
    const raw = await request.text();
    if (!raw || raw.length > 65536) return null;
    const obj = JSON.parse(raw);
    return (obj && typeof obj === 'object' && !Array.isArray(obj)) ? obj : null;
  } catch (e) {
    return null;
  }
}

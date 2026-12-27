# Deeli AI — Android App

Adeel ki personal AI app. Naam **Deeli AI**, awaz **mardana**, jawab **Roman Urdu** me.
Dimagh muft wala: Gemini Helium (busy ho to baad ke version me Groq/OpenRouter fallback).

## v0.9.0 me kya hai

- **Agent Control & Receipts**: Start/Stop/Pause/Resume, step journal, verification diff (unchanged screen par `"uncertain"` warning), preview/confirm har step option, excluded apps list, prompt-injection guard, agent mode opt-in toggle, aur final Roman Urdu receipt summary
- **Richer Accessibility & New Actions**: Bounds, flags, short class, hints, deduplication, unique-target safety rule, `point`, `long_press`, `swipe_left`, `swipe_right`, `press_enter`, `open_settings`, `read_screen`
- **Overlay Control Panel & Highlight**: Bubble edge-snap + saved position, tap par control panel (Mic, Stop, Pause/Resume, Open app, status polling), aur target highlight ring (`showHighlight`)
- **AI Providers**: OpenAI (`gpt-4o-mini`, `gpt-4.1-mini`), Anthropic (`claude-haiku-4-5`), DeepSeek (`deepseek-chat`), aur Custom OpenAI-compatible server (Ollama/LM Studio) — multi-key fallback aur server mode agent routing ke sath
- **Local Phone Tools (no network)**: Safe calculator, unit conversion, world clock, device info (storage/uptime/Android/charging), maps search, calendar open, settings shortcuts, My Phrases (`phrase sikhao`), aur local email draft templates
- **Skills, Learned Routes & Settings**: Voice skills (`skill sikhao`), local learned routes (max 30), temporary chat mode, Light/Dark/System appearance, aur screenshot sharing opt-in preference

## v0.2 me kya hai

- Jawab Gemini TTS mardana insani awaz me (Charon; Settings me Puck/Fenrir bhi),
  fail ho to device ki mardana awaz fallback
- Myra jaisa dark navy + cyan glow theme, chamakta orb, feature cards
- Mobile control bol kar: app kholna, call, SMS, alarm/timer, torch, volume,
  brightness, photo, Wi-Fi/Bluetooth settings, home/back
- Accessibility agent: ijazat ke baad screen parh kar khud steps karta hai
  (maslan WhatsApp message bhejna); password field par kabhi nahi likhta,
  paisa/order ka aakhri button poochh kar dabata hai
- Lagatar mode: bolty jao, wo karta jaye; "bas" bolne par ruk jata hai
- Floating bubble: doosri app ke upar se bhi bula sakte ho
- Document scan: PDF/tasveer par sawal jawab; Study: flashcards

## v0.1 me kya tha

- Chat screen (likh kar baat)
- Mic button: Urdu (ur-PK) bol kar sawal, khud bhej deta hai
- Jawab mardana awaz me bolta hai (Awaz On/Off button top par)
- Settings: apni Gemini API key daalna — key phone ke andar Android Keystore se
  encrypted mehfooz hoti hai, kahin bahar nahi jati, chat me kabhi nahi bhejni
- Key na ho to app khud Settings khol kar mangti hai

## Key kahan se milegi

Google AI Studio (aistudio.google.com) se muft API key banti hai.
App ke liye alag project "Deeli AI" ki key banana behtar hai, taake app ki
muft limit doosre kaamon ki limit se alag rahe. Key sirf app ke Settings me
paste karni hai.

## Build kaise hoga

Local computer par Android SDK nahi hai, is liye APK **GitHub Actions** se banta hai:

1. Ye project GitHub repo me push hoga
2. `.github/workflows/build.yml` khud chalega (push par ya manually)
3. Workflow Gradle wrapper bana kar `./gradlew assembleDebug` chalata hai
4. APK `deeli-ai-debug-apk` artifact me milta hai — download karke phone me install

## Agle marhale

- **v0.2** — Mobile control: app kholna, call/message, alarm, torch, volume, brightness, photo
- **v0.3** — Accessibility: screen parhna, button dabana, likhna (paisa/order ka
  aakhri button Adeel se poochh kar)
- **v0.4** — Document/PDF sawal jawab + study flashcards/quiz

## Code route

Bara code muft model se draft hota hai (Helium pehle, busy ho to Groq Qwen),
Deeli check/test/fix karta hai. v0.1: Gradle/manifest/MainActivity Helium se,
SecureKeyStore/GeminiClient Groq Qwen se (Helium us waqt busy tha).

# Engineering report • 0.15.0

## What changed

The 0.14.0 archive contained provider clients, a worker server, cloud speech, account login, encrypted provider settings, an Android recognizer path and separate microphone services. This rebuild removes those clients, endpoints, login UI, service paths and credential writers. It retains the Android application ID, the keystore workflow, launcher artwork, the local command parser and compatible preference formats. The test APK uses the local fallback certificate. The owner's production certificate was unavailable here.

- **MainActivity and Controls** implement the Compose interface, drawer, animated Canvas orbitals, instrument cards, overlay guidance and sensor panel. The phone supplies battery, active transport, temperature, available RAM, light, tilt and magnetic heading when supported. The weather tile explicitly fetches Lahore temperature from Open-Meteo. Network indicates the transport, not verified Internet connectivity.
- **Migration and Memory** retain deeli_prefs, including names, memories, notes, skills, phrases, instructions and app lists. The migration removes account credentials and obsolete endpoint settings. Encrypted legacy history and reminder records remain stored separately, inaccessible in the new UI. New sessions keep 20 turns in memory. Old cloud voice choices and appearance do not carry over. App-private notes and imported text are not additionally encrypted.
- **Models** handles local file selection, explicit HTTPS downloads, free space, partial files, HTTP Range, SHA-256 verification and staged extraction. Hosts that ignore Range restart the download. Pause during extraction restarts extraction. Keep Deeli open. Model weights are never fetched during conversation.
- **Listening** uses one non-sticky Android microphone foreground service and a serialized recorder. One-shot stops when leaving. Continuous starts from its button and uses a notification plus optional movable overlay. The wake gate is opt-in inside Continuous. With the gate off, anyone within range can issue commands. There is no speaker identification. Stop ends a session. The 740 ms silence heuristic, Vosk endpoints, 3-second stalled-read check, 3-minute recycling and bounded retry limit are code settings. They are not guarantees of response time or permanent uptime. Playback uses acoustic echo cancellation where available, a sustained energy threshold and a text echo check. Noise, speaker feedback and initial clipped words can defeat interruption. Use the Stop control when needed.
- **CommandEngine, Controls and Brain** route local commands before model inference. Controls include exact percentage sliders, system panels, media and global navigation. Close means return Home. Android prevents unrestricted app termination, radios, locked-screen control and some background launches. Calls open the dialer. Messages require manual sending. Skills are stored instructions available for search. Phrases map to local commands. New reminders use Android inexact notifications. Weather, explicit map requests and handoff to other apps may use connectivity.
- **Brain and Library** rank local passages by keyword overlap. Scan supports a single text file or searchable PDF, capped at 12 MB, 60 pages and 400,000 characters. No image OCR. Study mode can pass excerpts to local Qwen and includes source text. A short conversation window is passed to the model. Neither model output nor document contents are dispatched as commands.
- **Agent** has no autonomous planning from screen content. It reads requested accessible labels or checks a specific task, with package restrictions, private-screen checks, a 14-step ceiling, duplicate-step rejection, verification and elapsed receipts. WhatsApp requires an exact unique contact, a matching conversation title and an empty identified text composer. The package handles the contact link. Manual Send is mandatory. Only a few known WhatsApp tabs and scrolling are supported. No arbitrary UI typing, orders, payment, file operations or uninstallation. Pause gates subsequent steps. Stop cannot undo an already dispatched Android action. A readout is not a semantic screen explanation.
- **Diagnostics** tests the selected recognizer with silence, captures mic levels, plays both voices, times generation, checks storage, overlay, battery and accessibility. Playback time ends at queueing, before acoustic output. Throughput includes prompt processing. No automated judgment of pronunciation or intelligibility.

## Pack inventory

Download lengths were checked against the fetched files and SHA-256 values in Models.kt. Installed payloads are the sum of archive member sizes or the intact task file. Filesystem overhead and runtime caches are additional.

| Model and file | Transfer bytes | Installed bytes |
|---|---:|---:|
| Vosk Hindi 0.22 • hi.zip | 44,458,845 | 82,084,166 |
| Vosk US English 0.15 • en.zip | 41,205,931 | 70,898,967 |
| Pratham medium INT8 • pratham.tar.bz2 | 20,987,965 | 36,573,561 |
| Priyamvada medium INT8 • priyamvada.tar.bz2 | 21,097,319 | 36,573,574 |
| Qwen2.5 0.5B Instruct INT8 • qwen.task | 546,660,344 | 546,660,344 |
| **All** | **674,410,404** | **772,790,612** |

Allow at least 1.6 GB free for online setup including model cache headroom, plus source files if importing. An extracted APK and compiled Android code consume further space. The exact XNNPACK cache size depends on device and runtime.

## Evidence and limitations

[Alpha Cephei](https://alphacephei.com/vosk/models) reports 20.89% IITM and 24.72% MUCS word error for Hindi and 9.85% LibriSpeech clean for English. These are different corpora. Neither establishes Urdu accuracy. The Hindi pack hears shared Hindustani vocabulary. Roman.kt and CommandEngine convert output to Latin script and map common Urdu and English commands. Urdu-script input outside the dictionary, names, mixed-language utterances, English replies from legacy handlers and short stop words remain imperfect.

The inspected [Urdu Piper training repository](https://huggingface.co/ArmanMunir/fetchly-urdu-tts-piper) did not establish a sufficiently licensed and tested pair for this build. The [mobile Urdu job](https://huggingface.co/abidlabs/urdu-piper-tts-mobile-job) contains training instructions. This does not prove Pakistani speech is impossible. The included [sherpa voice packs](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models) are two different Hindi Piper speakers, at 22,050 Hz, with Roman Urdu pronunciation rules. No system TTS fallback. Expect an Indian accent, errors on English, names and vowels, and variable prosody. Natural Pakistani delivery has not been established.

**Measured on a Linux AMD EPYC 9V74 host**, sherpa-onnx 1.12.26 with two synthesis threads and Python Vosk 0.3.45, one run each. Pratham initialization 1,475 ms, greeting synthesis 565 ms for 1.52 s. Priyamvada initialization 1,432 ms, greeting 657 ms for 2.07 s. Both emitted non-silent samples. Synthetic replay produced errors, including an empty result for one “bas”. See verification/host-speech.txt. The first experiment with desktop sherpa 2.0.4 failed with a missing frontend. The Android build pins 1.12.26. Output is chunked in groups of up to ten words and truncated after 520 characters. Continuous preloads the selected voice.

[Qwen's LiteRT model card](https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct) reports 29.97 decode tokens/s, 2.31 s first token and 1,363 MB RSS on a Galaxy S24 Ultra with four CPU threads and cache. The INT8 pack is ungated, has a MediaPipe task container and fits a smaller memory budget than the published 4,503 MB FP32 run. This is a conservative candidate, not a measured maximum. The Android adapter caps context at 512 tokens. It waits for the complete response, can hallucinate, and cannot be relied upon for complex reasoning or fluent Urdu. No P55 or emulator was attached. Actual Android inference, real-time controls, safety behavior across third-party layouts, upgrade, frame rate and the owner acceptance sequence remain unverified.

## P55 planning budget • estimates only

| Metric | Planning range and rationale |
|---|---|
| Cold UI | 1–3 s assuming lazy models and ordinary flash |
| Tap to listening | 0.15–0.6 s warm, 1–5 s cold with graph load |
| Local command | 30–300 ms after final transcript, excluding intents and permission prompts |
| Qwen | 3–8 tokens/s and 9–24 s to first token assuming 4–10× slower than the cited flagship. Full replies take longer. |
| First speech | 0.6–3 s warm, 2–9 s cold assuming 1–4× host synthesis and cold model loading. Subsecond delivery is unproven. |
| RAM | 350–850 MB speech and UI, 1.7–2.4 GB with Qwen, based on model RSS plus speech and buffers. Low memory can kill the process. |
| Battery and heat | For a nominal 5 Ah × 3.85 V pack, assumed extra 0.6–1.5 W listening uses about 3–8 percentage points per hour. Sustained inference at an assumed 2–4 W could use 10–21 points per hour and throttle. Temperature rise unknown. |
| APK | See verification/build.txt for the measured local release variant. |

No performance number in this section is a phone measurement. Follow PHONE.md to collect real results before relying on unattended control.

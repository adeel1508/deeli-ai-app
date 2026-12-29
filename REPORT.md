# Deeli AI 0.16.0 • Engineering and QA

## Release decision

This is an engineering test build. Physical acceptance remains open. No itel P55 appeared in ADB and this host has no KVM. No real airplane-mode recording, WhatsApp session, 60 fps result, speaker judgment, target-phone latency or stable-certificate update is claimed. The test signer is not the owner's production key. The package name, app name, data keys and GitHub signing variables are preserved. Version code 28 replaces 27. Use the same GitHub signing identity for an actual update.

## What changed since 0.15.0

* **Quantum.kt and MainActivity.kt** draw the hollow ring, nine interference paths, three tilted electron paths, outer ticks and sound-responsive waveform. A separate graphics layer isolates the orb. Phase updates are scheduled every 160 ms at rest and 32 ms while active. Scrolling has a separate 60 fps goal. Heading, grid, corner strokes, glass panels, drawer, navigation and action feedback share one palette. The account is local. Home contains battery, Lahore weather and active transport. Tap Weather to explicitly contact Open-Meteo. A transport does not guarantee Internet access.
* **Listening.kt and SpeechGate.kt** use one serialized AudioRecord owner, Vosk and a non-sticky microphone foreground service. A button launches each capture. The wake toggle only gates an already active Continuous session. One-shot ends on leaving the app. Task removal stops the service. Pause releases the recorder. A stalled read or prolonged all-zero input causes a rebuild with backoff. Permission loss ends capture. Playback suppresses recognition, samples 700 ms of echo, then requires roughly 140 ms above the higher of a noise floor and 1.8 times the moving baseline plus a margin. The recognizer also compares likely echoes. Initial syllables may be lost. Short speech during the guard can be missed. Barge-in needs an active Continuous mic. No speaker authentication exists. Nearby conversation can trigger commands when the gate is off. Stop, ruko, bas, chup and Bye Deeli act only if recognized. Use notification or panel Stop as a fallback.
* **Voice.kt** keeps one neural engine loaded and caches eight short PCM chunks in process, keyed by persona, rate and text. Each persona remembers a speed choice. Short chunks of up to ten words play in sequence. Spoken answers are bounded to 520 characters. There is no Android TTS or network fallback. Rate and local pronunciation handling do not establish natural Pakistani prosody.
* **Brain.kt, Roman.kt, CommandEngine.kt and Extras.kt** prioritize commands, bilingual phrase normalization, conversational facts and local passage retrieval, followed by MediaPipe inference. The model uses a 512-token context budget, sees at most two prior turns and does not dispatch actions. Displayed conversation is converted to Latin script. The Hindi recognizer and phonemizer internally require their native spelling. Recognition language is manually selected. Short mixed utterances, names, English responses from older handlers and grammatical agreement remain imperfect. Arguments are not a general natural-language planner. Retrieval ranks keyword overlap and can select unrelated passages. Qwen may fabricate answers. Neither tool use nor document reading requires a model login.
* **Models.kt and Study.kt** handle opt-in model files, SHA-256 verification before installation, download ranges, storage checks, staged extraction and imports. Hosts ignoring Range restart the file. Keep Deeli open. Partial local imports must be reselected. Scan replaces the current study text with one text document, searchable PDF or still image. Limit 12 MB, 60 PDF pages and 400,000 characters. A still image is decoded to a maximum dimension near 2048 px. No automatic OCR of scanned PDF pages. Flashcards blank out a long word in each sentence. Quiz grading uses exact text ignoring case. The source falls back to journal entries. Urdu OCR transliteration loses vowels and can degrade search.
* **Memory.kt and Migration.kt** preserve prior shared preferences, memories, journal, skills and phrases. Old account credentials are removed on first migration. Legacy encrypted account history and reminders are retained separately but inaccessible in the new UI. History storage is explicitly enabled, limited to 80 local exchanges and excludes direct screen reads. Current chat holds 20 turns. Notes and imported text reside in app-private storage without an additional encryption layer. Reminder scheduling is inexact and does not survive reboot. Reminders shows a request log, Notifications shows deliveries.
* **Diagnostics.kt** measures recorded mic amplitude, actual test overlay attachment, service connection, power exemption, free space, file presence, decoding of silence and PCM playback for each pack. It generates a short local Qwen answer, counts output tokens over total generation time and reports post-run process PSS and battery temperatures. These are not peak memory or CPU temperatures. Playback timing ends at AudioTrack.play, not acoustic onset. Spoken latency begins at the last detected loud mic frame. A PASS does not prove gender, accuracy or audibility. Missing optional packs show FAIL with guidance.

## Phone authority and limits

The accessibility callback ignores event text. A snapshot requires an explicit read request, enabling the switch and an eligible foreground app. Screen text is never executed. Navigation inspects nodes only to perform and verify requested steps. The eligible set includes standard WhatsApp, WhatsApp Business, Android Settings, Google YouTube, Google or Android Contacts, Google Photos, Google or Android Clock, Google Maps, Google or Android Calculator and Deeli. Owner allow/exclude rules can narrow it. Other packages, including banking and wallet packages, are excluded. Private or authentication fields stop the action. Accessibility metadata can be incomplete. Never use this on confidential screens.

The route runner accepts an explicit sequence of up to 14 navigation steps. It supports exact labels, long press, scroll, four swipe directions and typing in one identified, focused, empty search field. It checks for visible changes, unexpected app switches and repeated screen/action pairs. A visible change alone cannot establish intent. It records elapsed time and timestamped steps. Verified text-free routes are saved for manual replay. Teach routine saves a validated sequence. Preview is optional. Pause gates subsequent actions. Stop cannot reverse an already dispatched step. Only WhatsApp's exact identified composer accepts message content after matching a unique contact and visible title. No generic form filling, file manipulation, payments, orders, uninstall or automated Send. Final confirmation is the user's own tap in the destination app. Dialer, camera and calendar use system handoffs. Close returns Home after checking the foreground app. Android does not allow unrestricted force-stop or radio control. Screenshots are local Android actions behind an off-by-default switch. No upload or automatic sharing. No arbitrary coordinate taps.

The app directly opens HTTPS connections for an approved model download or tapped weather only. Maps and the package-bound WhatsApp contact link hand off explicit commands to third-party apps that may themselves use a network. This is a source inspection, not packet-capture evidence. No cloud conversation, login, paid plan or embedded credential is required.

## Model budget

These are exact transfer bytes. Installation requires extraction space and system caches. The model hashes and direct locations are in Models.kt. No weights are in the source or APK.

| Pack | Bytes | Purpose |
|---|---:|---|
| Vosk Hindi small 0.22 | 44,458,845 | Shared spoken Hindustani vocabulary, default |
| Vosk US English small 0.15 | 41,205,931 | Optional English listening |
| Pratham Piper medium INT8 | 20,987,965 | Male, Hindi India |
| Priyamvada Piper medium INT8 | 21,097,319 | Female, Hindi India |
| Qwen2.5 0.5B Instruct INT8 | 546,660,344 | Optional Mediapipe task |
| Tesseract fast English 4.1.0 | 4,113,088 | Optional still image text |
| Tesseract fast Urdu 4.1.0 | 1,398,718 | Optional Urdu still image text |
| **Total** | **679,922,210** | **778,302,418 bytes of model payload after extraction** |

Default listening plus male speech needs 65,446,810 download bytes. Both voices plus default listening need 86,544,129 bytes. Leave 1.6 GB free for all downloads, extraction and cache headroom, or about 2.5 GB for imports including originals. Command-only operation needs no model files.

[Alpha Cephei](https://alphacephei.com/vosk/models) reports 20.89% IITM and 24.72% MUCS word error on the Hindi model and 9.85% LibriSpeech clean on the English model. No measured Urdu accuracy can be inferred. [Pratham and Priyamvada](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models) are 22,050 Hz Hindi speakers trained by PravalX. These voices are not Pakistani Urdu. The [Urdu alternative reviewed](https://huggingface.co/ArmanMunir/fetchly-urdu-tts-piper) exposed one female ONNX file and no declared model license in repository metadata. That did not establish permission or a usable pair. See NOTICES.md for the noncommercial dataset terms and GPL considerations.

The [Qwen2.5 model card](https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct) reports 29.97 decode tokens/s, 2.31 s first token and 1,363 MB RSS for dynamic INT8 on a Galaxy S24 Ultra with four threads and cache. Those are published figures on different hardware. The [343,490,560-byte Qwen3 0.6B INT4 candidate](https://huggingface.co/litert-community/Qwen3-0.6B) uses a different architecture and LiteRT-LM container. Retained the original compatible task because equivalent quality and P55 performance were not demonstrated. No new model compression is claimed.

## Evidence

The previous host speech smoke run is included for reference. On a Linux AMD EPYC 9V74 with two synthesis threads and sherpa 1.12.26, male initialization took 1.475 s and the greeting took 0.565 s to synthesize. Female initialization took 1.432 s and synthesis took 0.657 s. These exclude recognition, actual phone playback and this version's interaction code. Synthetic Vosk replay missed one short stop utterance. Desktop Tesseract 5.5.0 with the two verified packs read the rendered greeting and all three telemetry labels. Icons also produced false positives. Android OCR and Urdu page accuracy have not been measured.

### Acceptance results

All 15 local Gradle tests passed, with no skips. See [test details](verification/unit-tests.xml) and [ordered device protocol](PHONE.md). A FAIL below means the required acceptance evidence is missing or the target is unmet.

| # | Result | Evidence and gap |
|---|---|---|
| 1 | FAIL pending phone | Robolectric with the airplane flag set passed varied greetings, multiplication and bilingual name recall in one process. A separate migration test preserved a fact, journal entry and female preference. The flag alone cannot isolate the device. Restart and both voices in flight mode remain untested. |
| 2 | FAIL pending phone | Echo threshold tests ran locally. A prior synthetic stop word was missed. Continuous across WhatsApp, interruption, voice stop, notification stop and swipe-away require a handset. |
| 3 | FAIL pending phone | Policy tests cover restrictions. No live WhatsApp navigation, receipt or mid-task cancellation was witnessed. Final Send stays manual. |
| 4 | FAIL pending phone | JVM normalization plus calculator median 67 µs, p95 127 µs, maximum 4,218 µs. This excludes Android dispatch. No measured P55 recognition, reply latency, frame time, RAM, thermal or token rate. |
| 5 | FAIL partial coverage | 13 pages reached selected controls on a 360 × 800 dp Android 14 simulation. No exhaustive check of populated lists, keyboard, large type or alternate dimensions. |
| 6 | PASS for layout only | [Home render](verification/home.png) shows the time greeting, one hollow ring, three electrons and a single bottom bar. The required three telemetry panels are present. Date, Memory, Music, Study and Journal cards are absent. |

The 720 × 1600 render has clear spacing and no visible overlaps. The simulator returned an unavailable battery value and a simulated mobile transport. Weather shows Fetch until requested. Navigation uses translucent shading without live backdrop blur. The still image cannot establish voice response, smooth motion or low idle power. The active orb cadence is about 31 updates/s. The full visual and performance target remains unverified.
## APK budget

The release variant carries a local test signature. Numbers are compressed ZIP entry sizes summed across packaged ARM libraries. Java and Kotlin code is shared in DEX and counted separately from native engines. A changed signing certificate or release build can shift the total.

| Engine or component | Bytes |
|---|---:|
| libandroidx.graphics.path.so | 8,450 |
| Vosk and JNA | 6,509,341 |
| OCR | 6,052,496 |
| Qwen inference | 9,209,253 |
| Sherpa neural voice | 12,922,771 |
| DEX, resources, signatures and container overhead | 3,774,817 |
| Total APK | 38,477,128 |

The native engines alone exceed 25 MB. Both ARM variants were retained to support different Android installations. Check the list of actual native libraries by ABI before relying on a specific engine on 32-bit Android. The source ZIP excludes models, APK files, signing material, build outputs and local caches.

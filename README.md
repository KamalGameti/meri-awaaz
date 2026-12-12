# Meri Awaaz — offline text-to-speech, apni awaaz me

Apni recording se banaya hua voice model, phone me **bina internet** chalne wala TTS app.

- Engine: [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Piper/VITS, ONNX Runtime — CPU pe fast)
- Model: Piper fine-tune (aapki awaaz) + ready-made Hindi/English models bhi chalte hain
- Hinglish: ek sentence me Hindi + English ho to app script ke hisaab se do model use karta hai
- Output: phone pe play + WAV share/save

APK ~15–20 MB (engine ke saath). Model alag se import hota hai (zip), isliye APK halka rehta hai.

---

## 1. Turant test karo (bina training)

Ready-made Hindi voice:

```bash
bash tools/ready_voice.sh vits-piper-hi_IN-priyamvada-medium.tar.bz2
# ya seedha URL:
bash tools/ready_voice.sh https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-hi_IN-priyamvada-medium.tar.bz2
```

Isse `vits-piper-hi_IN-priyamvada-medium.zip` banega → phone me copy → app me import → Bolo.

English ke liye: `vits-piper-en_US-amy-low.tar.bz2` (small, fast) ya `en_US-ryan-high` (better quality).

---

## 2. APK banao (GitHub Actions, free)

1. GitHub pe naya **private/public repo** banao.
2. Is folder ka content push karo (`meri-awaaz/` ke andar ka sab kuch root me).
3. Actions tab → **Build APK** → Run workflow (push pe khud bhi chal jayega).
4. ~5 min baad: run ke **Artifacts** me `meri-awaaz-apk` → download → unzip → `app-release.apk`.
5. Phone pe install (unknown sources allow karna padega).

Local machine pe build karna ho to:

```bash
mkdir -p app/libs
curl -L -o app/libs/sherpa-onnx.aar \
  https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-1.13.8.aar
gradle :app:assembleRelease     # JDK 17 + Android SDK 35
```

> Play Store pe daalna ho to `app/build.gradle.kts` me apna keystore lagao —
> debug key se sign kiya APK store accept nahi karega.

---

## 3. Apni awaaz train karo

👉 **`tools/train-piper.md`** — recording se ONNX export tak poora process.
👉 **`tools/record-lines.md`** — bolne ke liye Hindi/English/Hinglish lines.

Short version: 30–60 min saaf audio → Colab pe Piper fine-tune → `model.onnx` + `tokens.txt` + `espeak-ng-data` → `make_voice_zip.sh` → app me import.

---

## App kaise kaam karta hai

| File | Kaam |
|---|---|
| `MainActivity.kt` | UI, import, speak, share |
| `VoiceStore.kt` | zip import/unzip, voice folder manage |
| `Voice.kt` | model discovery (`*.onnx`, `tokens.txt`, `espeak-ng-data`), language detect (`*.onnx.json`) |
| `TtsEngine.kt` | sherpa-onnx `OfflineTts`, model cache, segment join, resample |
| `Segmenter.kt` | Devanagari vs Latin split (Hinglish) |

Voice folder `filesDir/voices/<name>/` me rehti hai, app uninstall pe delete ho jati hai.

---

## Limits (sach me)

- **Piper clone = fine-tune, zero-shot nahi.** 10 second ka sample kaafi nahi — 30–60 min chahiye. (Zero-shot chahiye to ZipVoice jaisa model, par phone pe slow aur quality kam.)
- **Ek model = ek language.** Hinglish ke liye 2 model import karo (Hindi + English) — app khud split karta hai.
- **Speed:** mid-range phone pe Piper medium real-time se tez chalta hai; high model thoda slow.
- **RAM:** model load pe ~150–300 MB. `largeHeap` on hai, 2 se zyada model ek saath load nahi hote.
- Numbers/emoji/English words Hindi model me galat bole ja sakte hain — text saaf likho.

---

## Aage kya add kar sakte hain

- Android ka **TTS engine service** (doosri apps me "Meri Awaaz" choose ho jaye)
- Text file / clipboard se padhna, long text queue
- Model ke andar speaker (multi-speaker Piper) choose karna
- ZipVoice (zero-shot clone) support — alag engine config

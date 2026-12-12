# Apni awaaz ka Piper model train karna

Target: 30–60 min saaf recording → fine-tuned Piper (VITS) model → `voice.zip` jo app me import ho jaye.
Total time: Colab free GPU pe ~3–6 ghante (recording ke alawa).

---

## Step 0 — kya chahiye

- Saaf recording: **30–60 min**, ek hi mic, ek hi room, bina background noise.
  - Format: WAV, **22050 Hz, mono, 16-bit**.
  - Har clip 2–10 second ka ho. Bich me saans/zabaan ki chatt ki awaaz mat rakho.
- Google account (Colab free T4).
- Text: jitna bologe utna hi likhna padega (transcript). `record-lines.md` me lines hain.

Quality ka seedha rule: **recording jitni saaf, clone utna accha.** Studio se kam nahi chalega, par chadar ke neeche phone se bhi kaam ho jata hai.

---

## Step 1 — recording

1. Phone/PC pe 22050 Hz mono record karo (Audacity → `Project Rate: 22050`, mono).
2. Har line alag file: `0001.wav`, `0002.wav` …
3. Background me fan/AC/pankha band. Mic muh se ~15 cm, thoda side.
4. Silences trim, normalise (Audacity: Effect → Normalize, -3 dB).

Folder aisa ho:

```
dataset/
  wav/0001.wav, 0002.wav, ...
  metadata.csv
```

`metadata.csv` — pipe se separated, bina header:

```
0001|नमस्ते, आज मैं आपसे कुछ बातें करना चाहता हूँ।
0002|Hello, this recording is used to train my own voice.
```

> Hinglish ke liye dono script ki lines recorded honi chahiye — Hindi model Hindi padhega, English model English.

---

## Step 2 — Colab me setup

Naya Colab notebook, GPU runtime (Runtime → Change runtime type → T4 GPU).

```python
!git clone https://github.com/rhasspy/piper
%cd piper
!pip install -e .
!pip install piper-phonemize onnxruntime
# training deps
!pip install pytorch-lightning==1.9.5 torchmetrics
```

> Piper kabhi kabhi API badalta hai. Agar `piper_train` na chale to
> https://github.com/rhasspy/piper/blob/master/TRAINING.md ke exact versions use karo.

Dataset upload:

```python
from google.colab import files
files.upload()          # dataset.zip
!unzip -q dataset.zip -d /content/data
```

---

## Step 3 — preprocess

```python
!python3 -m piper_train.preprocess \
  --language hi \
  --input-dir /content/data \
  --dataset-format ljspeech \
  --sample-rate 22050 \
  --default-voice hi \
  --output-dir /content/train
```

`/content/train` me `tokens.txt` aur `config.json` ban jayenge.

---

## Step 4 — fine-tune

Base checkpoint: apni language ka hi lo (Hindi ke liye `hi_IN` checkpoint best hai).
Checkpoints: https://huggingface.co/rhasspy/piper-checkpoints

```python
!wget -O base.ckpt "https://huggingface.co/rhasspy/piper-checkpoints/resolve/main/hi/hi_IN/pratham/medium/epoch=xxxx.ckpt"

!python3 -m piper_train \
  --dataset-dir /content/train \
  --accelerator gpu --devices 1 \
  --batch-size 16 --precision 16 \
  --resume_from_single_speaker_checkpoint /content/base.ckpt \
  --max_epochs 2000
```

- 30 min data → ~500–1500 step pe hi awaaz pehchanne lagti hai.
- Checkpoints `lightning_logs/` me milte hain. Beech ka bhi try karo — zyada steps = overfit/robotic.

---

## Step 5 — ONNX export

```python
!python3 -m piper_train.export_onnx \
  lightning_logs/version_0/checkpoints/epoch=----.ckpt \
  model.onnx

# config json (jo app language detect karne ke liye padhta hai)
!cp /content/train/config.json model.onnx.json
```

`model.onnx.json` me `"espeak": {"voice": "hi"}` hona chahiye — app isi se Hindi/English pehchanta hai.

---

## Step 6 — phoneme data + zip

`espeak-ng-data` piper repo se:

```bash
!cp -r /content/piper/src/python/piper_train/espeak-ng-data .
# agar upar wala path na mile:
# !cp -r /content/piper/espeak-ng-data .
```

Ab folder me ye 4 cheezein honi chahiye:

```
myvoice/
  model.onnx
  model.onnx.json
  tokens.txt
  espeak-ng-data/...
```

Zip banao (local machine pe):

```bash
bash tools/make_voice_zip.sh ./myvoice my-voice.zip
```

---

## Step 7 — app me

1. APK install karo.
2. `my-voice.zip` phone me copy karo (Downloads).
3. App → **Voice import (.zip)** → zip select.
4. Spinner me voice aa jayegi (`Hindi` tag ke saath).
5. Text likho → **Bolo**.

Do model (Hindi + English) import karoge to Hinglish sentence apne aap
sahi model pe switch karega.

---

## Common problems

| Problem | Fix |
|---|---|
| `tokens.txt nahi mila` | preprocess dobara chalao, `--output-dir` check karo |
| Model load hote hi crash | `tokens.txt` model ke saath same folder me rakho; `espeak-ng-data` bhi |
| Hindi bolta hai par English nahi | English model alag import karo (Piper `en_US`) — ek model ek language |
| Awaaz robotic | kam steps ka checkpoint lo, ya recording dobara (kam noise) |
| Bahut dheema | `TtsEngine.kt` me `numThreads` 2 → 4 karo |

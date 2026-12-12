#!/usr/bin/env bash
# Piper model folder -> app ke liye import zip
#
# Usage:
#   bash tools/make_voice_zip.sh ~/piper/myvoice  my-voice.zip
set -euo pipefail

SRC="${1:?usage: make_voice_zip.sh <voice-folder> [out.zip]}"
OUT="${2:-voice.zip}"

cd "$SRC"

ls ./*.onnx >/dev/null 2>&1 || { echo "ERROR: folder me *.onnx nahi mila"; exit 1; }
[ -f tokens.txt ] || { echo "ERROR: tokens.txt nahi mila"; exit 1; }
[ -d espeak-ng-data ] || echo "WARN: espeak-ng-data nahi mila (Hindi/English phonemes fail ho sakte hain)"

rm -f "$OUT"
zip -r "$OUT" . -i '*.onnx' '*.onnx.json' 'tokens.txt' 'espeak-ng-data/*' >/dev/null

echo "Ban gaya: $(pwd)/$OUT"
unzip -l "$OUT" | tail -n 5

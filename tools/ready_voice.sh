#!/usr/bin/env bash
# Ready-made Piper voice (sherpa-onnx tts-models release) ko app ke zip me badlo.
#
# Usage:
#   bash tools/ready_voice.sh vits-piper-hi_IN-priyamvada-medium.tar.bz2
#   bash tools/ready_voice.sh https://github.com/.../vits-piper-hi_IN-pratham-medium.tar.bz2
set -euo pipefail

IN="${1:?usage: ready_voice.sh <file.tar.bz2|url> [out.zip]}"
OUT="${2:-}"

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

if [[ "$IN" == http* ]]; then
  echo "Download: $IN"
  curl -fL --retry 3 -o "$work/voice.tar.bz2" "$IN"
  tar -xjf "$work/voice.tar.bz2" -C "$work"
else
  tar -xjf "$IN" -C "$work"
fi

dir="$(find "$work" -maxdepth 1 -mindepth 1 -type d | head -n 1)"
[ -n "$dir" ] || { echo "ERROR: tar ke andar folder nahi mila"; exit 1; }

name="$(basename "$dir")"
[ -n "$OUT" ] || OUT="$name.zip"

bash "$(dirname "$0")/make_voice_zip.sh" "$dir" "$OUT"

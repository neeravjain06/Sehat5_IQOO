#!/usr/bin/env bash
# Downloads the on-device models into app/src/main/assets/models/ (git-ignored). Safe to re-run.
#   pose_landmarker_lite.task         MediaPipe pose (Apache 2.0)
#   vosk-model-small-hi-0.22/         Vosk Hindi ASR (Apache 2.0)
set -euo pipefail

DIR="$(cd "$(dirname "$0")/.." && pwd)/app/src/main/assets/models"
mkdir -p "$DIR"

POSE="$DIR/pose_landmarker_lite.task"
if [ ! -s "$POSE" ]; then
  echo "Downloading pose model..."
  curl -fL --retry 3 -o "$POSE.part" \
    https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/latest/pose_landmarker_lite.task
  mv "$POSE.part" "$POSE"
fi

VOSK=vosk-model-small-hi-0.22
if [ ! -d "$DIR/$VOSK" ]; then
  echo "Downloading Vosk Hindi model..."
  tmp="$(mktemp -d)"
  trap 'rm -rf "$tmp"' EXIT
  curl -fL --retry 3 -o "$tmp/$VOSK.zip" "https://alphacephei.com/vosk/models/$VOSK.zip"
  unzip -q "$tmp/$VOSK.zip" -d "$tmp"
  mv "$tmp/$VOSK" "$DIR/$VOSK"
fi

# Vosk's StorageService.unpack() reads <model>/uuid to decide whether to re-unpack on the phone.
[ -s "$DIR/$VOSK/uuid" ] || echo "$VOSK" > "$DIR/$VOSK/uuid"

echo "Models ready in $DIR:"
ls -la "$DIR"

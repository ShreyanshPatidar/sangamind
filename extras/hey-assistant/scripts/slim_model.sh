#!/bin/sh
# Replaces the model's big general-English language model (graph/Gr.fst, ~23 MB) with an empty
# one. The app always runs Vosk with its own wake-phrase grammar, which takes Gr.fst's place, so
# Gr.fst is never used; Vosk only needs a valid file there to load the model.
# Keeps the change only if check_model.py proves the slim model hears the same as the full one.
set -e
MODEL="$1"
HERE="$(cd "$(dirname "$0")" && pwd)"
WORK="$(mktemp -d)"

# Test speech: every wake phrase, plus ordinary sentences that must not fire it.
mkdir -p "$WORK/wav"
for t in "hey claude" "okay claude" "hey gemini" "okay gemini" "hey jarvis" "okay jarvis" \
         "what is the weather today" "call my father" "the cloud is grey"; do
  espeak-ng -s 140 -w "$WORK/raw.wav" "$t"
  ffmpeg -loglevel error -y -i "$WORK/raw.wav" -ar 16000 -ac 1 -sample_fmt s16 "$WORK/wav/$t.wav"
done

echo "== full model"
python3 "$HERE/check_model.py" "$MODEL" "$WORK/wav" || { echo "full model fails the check; leaving it as is"; exit 0; }

# A plain FST with one final state and no arcs. (The original is an "ngram" FST, which the
# OpenFst tools can't read, but Vosk reads any registered FST type here.)
printf '0\n' > "$WORK/empty.txt"
fstcompile "$WORK/empty.txt" > "$WORK/Gr.fst"
python3 "$HERE/extract_words.py" "$MODEL/graph/Gr.fst" "$WORK/words.txt"
cp -r "$MODEL" "$WORK/slim"
cp "$WORK/Gr.fst" "$WORK/slim/graph/Gr.fst"
cp "$WORK/words.txt" "$WORK/slim/graph/words.txt"

echo "== slim model"
if python3 "$HERE/check_model.py" "$WORK/slim" "$WORK/wav"; then
  cp "$WORK/Gr.fst" "$MODEL/graph/Gr.fst"
  cp "$WORK/words.txt" "$MODEL/graph/words.txt"
  echo "slim model passed: Gr.fst replaced ($(wc -c < "$MODEL/graph/Gr.fst") bytes)"
else
  echo "slim model failed the check; keeping the full Gr.fst"
fi

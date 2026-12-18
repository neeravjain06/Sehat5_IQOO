# Checks that every grammar word exists in the Vosk Hindi model's vocabulary (TECH_STACK §7.6).
# Vosk silently ignores unknown grammar words, so a word missing here would never be recognised.
#   python3 -m venv /tmp/v && /tmp/v/bin/pip install vosk
#   /tmp/v/bin/python scripts/voice/vocab_check.py path/to/vosk-model-small-hi-0.22
# Keep the word lists in sync with core/voice/Grammars.kt. Last run 17 Dec 2026: all present.
import json, sys, os, contextlib
from vosk import Model, KaldiRecognizer, SetLogLevel
SetLogLevel(-1)
model = Model(sys.argv[1])
groups = {
  "recall targets": ["फूल", "दरवाज़ा", "दरवाजा", "चावल"],
  "recall distractors": ["पत्ता", "खिड़की", "खिडकी", "दाल", "पेड़", "पेड", "कुर्सी", "रोटी"],
  "yes/no": ["हाँ", "हां", "हा", "जी", "नहीं", "नही", "ना"],
  "months": ["जनवरी","फ़रवरी","फरवरी","मार्च","अप्रैल","मई","जून","जुलाई","अगस्त","सितंबर","सितम्बर","अक्टूबर","अक्तूबर","नवंबर","नवम्बर","दिसंबर","दिसम्बर"],
  "weekdays": ["सोमवार","मंगलवार","बुधवार","गुरुवार","बृहस्पतिवार","वीरवार","शुक्रवार","शनिवार","रविवार","इतवार"],
  "places": ["घर","अस्पताल","क्लिनिक","बाज़ार","बाजार","मंदिर","रिश्तेदार"],
  "stop (P1)": ["रुको","रोको","बस","स्टॉप","रुकिए"],
  "digits": ["एक","दो","तीन","चार","पांच","पाँच","छह","छः","छे","सात","आठ","नौ"],
}
# A word is in the vocabulary if a grammar containing only it yields a recogniser without the
# "missing in vocabulary" warning. Vosk prints that warning on stderr at log level >= 0, so we
# turn logging on for the probe and capture fd 2.
SetLogLevel(0)
r, w = os.pipe()
saved = os.dup(2); os.dup2(w, 2)
results = {}
for g, words in groups.items():
    for wd in words:
        os.write(2, f"@@{wd}\n".encode())
        KaldiRecognizer(model, 16000, json.dumps([wd, "[unk]"], ensure_ascii=False))
os.dup2(saved, 2); os.close(w)
log = os.read(r, 10_000_000).decode(errors="replace")
missing = set()
cur = None
for line in log.splitlines():
    if line.startswith("@@"): cur = line[2:]
    elif "missing" in line.lower() or "ignoring word" in line.lower(): missing.add(cur)
for g, words in groups.items():
    ok = [x for x in words if x not in missing]; bad = [x for x in words if x in missing]
    print(f"{g}:\n   in vocab: {' '.join(ok)}\n   MISSING : {' '.join(bad) or '-'}")

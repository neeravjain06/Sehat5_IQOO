# Speaks helper requests with the macOS Hindi voice, runs them through Vosk with the helper's grammar
# (read from GuideWords.kt) and prints what was heard. Synthetic speech: it checks the words, not accuracy on elders.
#   python scripts/voice/guide_probe.py path/to/vosk-model-small-hi-0.22 /tmp/audio-out
import json, os, re, subprocess, sys, wave
from vosk import Model, KaldiRecognizer, SetLogLevel
SetLogLevel(-1)
src = open(os.path.join(os.path.dirname(__file__), "../../app/src/main/java/com/team1032/sehat5/ui/guide/GuideWords.kt")).read()
src = re.sub(r"/\*.*?\*/|//[^\n]*", "", src, flags=re.S)
grammar = list(dict.fromkeys(re.findall(r'"([\u0900-\u097F]+)"', src))) + ["[unk]"]
model = Model(sys.argv[1]); out = sys.argv[2]; os.makedirs(out, exist_ok=True)
bad = [w for w in grammar[:-1] if model.vosk_model_find_word(w) < 0]
print("not in vocabulary:", bad or "none")
said = ["जाँच करनी है", "मेरी दवा", "दवाइयाँ", "दवाई देखनी है", "गोली", "मेरे नतीजे", "रिपोर्ट दिखाओ", "परिवार को फ़ोन करो", "बेटे को फ़ोन करो", "बेटी को फ़ोन",
        "दवा की तारीख़", "एक्सपायरी", "दवा का समय", "याद दिलाने का समय", "डॉक्टर", "डॉक्टर के लिए पन्ना", "सेटिंग", "सेटिंग्स", "दूसरे की जाँच", "सूची",
        "डॉक्टर को फ़ोन करो", "आज मौसम अच्छा है", "खाना बन गया क्या", "चाय पीनी है", "टीवी बंद करो"]   # the last four are not commands
for i, s in enumerate(said):
    a, w = f"{out}/{i}.aiff", f"{out}/{i}.wav"
    subprocess.run(["say", "-v", "Lekha", "-r", "150", "-o", a, s], check=True)
    subprocess.run(["afconvert", "-f", "WAVE", "-d", "LEI16@16000", "-c", "1", a, w], check=True)
    rec = KaldiRecognizer(model, 16000, json.dumps(grammar, ensure_ascii=False)); rec.SetWords(True)
    with wave.open(w, "rb") as f:
        while d := f.readframes(4000): rec.AcceptWaveform(d)
    r = json.loads(rec.FinalResult()).get("result", [])
    kept = " ".join(x["word"] for x in r if x["word"] != "[unk]" and x["conf"] >= 0.6)   # VoskAsr.MIN_CONF
    print(f"{s:24} -> {kept or '(nothing)':26} {[(x['word'], round(x['conf'], 2)) for x in r]}")

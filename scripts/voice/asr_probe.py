# Speaks test phrases with the macOS Hindi voice (Lekha), runs them through Vosk with the app's
# grammars and prints what was heard with per-word confidence. Synthetic speech, so it checks the
# grammars and the confidence gate, not accuracy on elders (that is the PRD §5.4 acceptance run).
#   /tmp/v/bin/python scripts/voice/asr_probe.py path/to/vosk-model-small-hi-0.22 /tmp/audio-out
# macOS-only (uses `say` and `afconvert`). Results 17 Dec 2026 are in SYNC.md and Grammars.kt.
import json, sys, wave, subprocess, os
from vosk import Model, KaldiRecognizer, SetLogLevel
SetLogLevel(-1)
model = Model(sys.argv[1]); out = sys.argv[2]
recall = ["फूल","दरवाज़ा","चावल","पत्ता","खिड़की","दाल","पेड़","कुर्सी","रोटी","मुझे","याद","नहीं","पता","भूल","गया","गई","और","[unk]"]
yesno = ["हां","जी","नहीं","ना","[unk]"]
tests = [("recall", recall, w) for w in ["फूल","दरवाज़ा","चावल","रोटी"]] + \
        [("recall", recall, "फूल, दरवाज़ा और चावल")] + \
        [("yesno", yesno, w) for w in ["हाँ","नहीं"]] + \
        [("recall", recall, "मुझे याद नहीं"), ("recall", recall, "भूल गई"), ("recall", recall, "पता नहीं, फूल था शायद"),
         ("yesno", yesno, "हाँ जी"), ("yesno", yesno, "नहीं नहीं")]          # off-grammar speech should come back [unk] or low conf
for i,(name, g, said) in enumerate(tests):
    aiff = f"{out}/{i}.aiff"; wav = f"{out}/{i}.wav"
    subprocess.run(["say","-v","Lekha","-r","150","-o",aiff,said], check=True)
    subprocess.run(["afconvert","-f","WAVE","-d","LEI16@16000","-c","1",aiff,wav], check=True)
    rec = KaldiRecognizer(model, 16000, json.dumps(g, ensure_ascii=False)); rec.SetWords(True)
    wf = wave.open(wav, "rb")
    while True:
        d = wf.readframes(4000)
        if not d: break
        rec.AcceptWaveform(d)
    r = json.loads(rec.FinalResult())
    words = [(w["word"], round(w["conf"],2)) for w in r.get("result",[])]
    print(f"{name:6} said: {said:22} -> heard: {r.get('text',''):22} {words}")

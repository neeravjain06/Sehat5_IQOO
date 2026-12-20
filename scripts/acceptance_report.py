#!/usr/bin/env python3
"""Turn real phone runs into the README acceptance and performance tables (PRD §5, §7, §8).

    python3 scripts/acceptance_report.py                      # print markdown
    python3 scripts/acceptance_report.py --out docs/RESULTS.md
    python3 scripts/acceptance_report.py --apk app/build/outputs/apk/release/app-release.apk

Reads only what is in acceptance/ (see acceptance/README.md). Standard library only, no network.
A table whose CSV has no rows prints "not run yet": numbers are never filled in for you.
"""
import argparse
import csv
import json
import os
import statistics as st
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
THERMAL = ["NONE", "LIGHT", "MODERATE", "SEVERE", "CRITICAL", "EMERGENCY", "SHUTDOWN"]


def rows(name):
    path = os.path.join(ROOT, "acceptance", name)
    if not os.path.exists(path):
        return []
    with open(path, newline="", encoding="utf-8") as f:
        return [r for r in csv.DictReader(f) if any((v or "").strip() for v in r.values())]


def yes(v):
    return (v or "").strip().lower() in ("y", "yes", "1", "true", "pass")


def num(v):
    v = (v or "").strip()
    return float(v) if v else None


def verdict(ok):
    return "**PASS**" if ok else "**FAIL**"


def fmt(x, d=1):
    return "–" if x is None else f"{x:.{d}f}"


def chair_rise():
    rs = rows("chair_rise.csv")
    out = ["### Chair rise (PRD §5.2)"]
    if not rs:
        return out + ["Not run yet."]
    n = len(rs)
    count_ok = sum(1 for r in rs if r["app_reps"].strip() == r["true_reps"].strip())
    errs = [num(r["app_t_stand5_s"]) - num(r["stopwatch_t_stand5_s"]) for r in rs
            if num(r["app_t_stand5_s"]) is not None and num(r["stopwatch_t_stand5_s"]) is not None]
    time_ok = sum(1 for e in errs if abs(e) <= 0.5)
    need = -(-9 * n // 10)  # 9 of 10, scaled to the runs done
    out += [
        "| Check | Target | Result | |",
        "|---|---|---|---|",
        f"| Rep count right | ≥ 9 of 10 | {count_ok} of {n} | {verdict(count_ok >= need)} |",
        f"| t_stand5 within ±0.5 s of a stopwatch | ≥ 9 of 10 | {time_ok} of {len(errs)} | {verdict(time_ok >= need)} |",
    ]
    if errs:
        out.append(f"| Error vs stopwatch | | mean {fmt(st.mean(errs), 2)} s, worst {fmt(max(errs, key=abs), 2)} s | |")
    phones = sorted({r.get("phone", "").strip() for r in rs} - {""})
    if phones:
        out.append(f"\nPhones: {', '.join(phones)}.")
    return out


def din():
    rs = rows("din.csv")
    out = ["### Hearing, digits in noise (PRD §5.3)"]
    if not rs:
        return out + ["Not run yet."]
    out += ["| Person | Runs | SRT per run (dB) | Spread from own mean | Longest run | |", "|---|---|---|---|---|---|"]
    by = {}
    for r in rs:
        by.setdefault(r["person"].strip(), []).append(r)
    all_ok = True
    for person, rr in by.items():
        srts = [num(r["srt_db"]) for r in rr if num(r["srt_db"]) is not None]
        durs = [num(r["duration_s"]) for r in rr if num(r["duration_s"]) is not None]
        m = st.mean(srts) if srts else None
        spread = max(abs(s - m) for s in srts) if srts else None
        ok = spread is not None and spread <= 2.0 and len(srts) >= 3 and (not durs or max(durs) <= 120)
        all_ok &= ok
        out.append(f"| {person} | {len(srts)} | {', '.join(fmt(s) for s in srts)} | ±{fmt(spread)} dB | "
                   f"{fmt(max(durs) if durs else None, 0)} s | {verdict(ok)} |")
    out.append(f"\nTarget: each person's SRT within ±2 dB over 3 runs, and 2 minutes or less. Overall: {verdict(all_ok)}. "
               "Hearing is shown to users as a trend, never as a grade.")
    return out


def recall():
    rs = rows("recall.csv")
    out = ["### Memory recall by voice (PRD §5.4)"]
    if not rs:
        return out + ["Not run yet."]
    n, ok = len(rs), sum(1 for r in rs if yes(r["all_words_recognised"]))
    speakers = len({r["speaker"].strip() for r in rs})
    return out + [f"Recognised correctly in **{ok} of {n}** attempts ({speakers} Hindi speakers, quiet room). "
                  f"Target ≥ 9 of 10: {verdict(ok >= -(-9 * n // 10))}."]


def grip():
    rs = rows("grip.csv")
    out = ["### Grip index, experimental (PRD §5.6)"]
    if not rs:
        return out + ["Not run yet. Grip runs unscored until this passes."]
    n, ok = len(rs), sum(1 for r in rs if yes(r["told_apart"]))
    passed = ok >= -(-9 * n // 10)
    tail = "" if passed else " Grip stays in the check as an experimental step, unscored: its rows never reach results or alerts."
    return out + [f"Firm and light squeezes told apart in **{ok} of {n}** trials. Target ≥ 9 of 10: {verdict(passed)}.{tail}"]


def checks():
    rs = rows("checks.csv")
    out = ["### Full check: time and usability (PRD §4, §8)"]
    if not rs:
        return out + ["Not run yet."]
    mins = [num(r["minutes"]) for r in rs if num(r["minutes"]) is not None]
    outsiders = [r for r in rs if not yes(r["team_member"])]
    unaided = [r for r in outsiders if not yes(r["needed_help"])]
    ages = [num(r["age"]) for r in outsiders if num(r["age"]) is not None]
    med = st.median(mins) if mins else None
    out += [
        "| Check | Target | Result | |",
        "|---|---|---|---|",
        f"| Median full-check time | ≤ 5.5 min | {fmt(med, 2)} min over {len(mins)} checks | {verdict(med is not None and med <= 5.5)} |",
        f"| Non-team people finishing without help | ≥ 3 | {len(unaided)} of {len(outsiders)}"
        + (f" (aged {fmt(min(ages), 0)}" + (f"–{fmt(max(ages), 0)}" if max(ages) > min(ages) else "") + ")" if ages else "") + f" | {verdict(len(unaided) >= 3)} |",
    ]
    confusing = [r["confusing_step"].strip() for r in outsiders if r.get("confusing_step", "").strip()]
    if confusing:
        out.append("\nWhere people got stuck: " + "; ".join(confusing) + ".")
    return out


def perf():
    out = ["### Performance per phone (PRD §7, from Settings → Phone performance → share)"]
    phones = rows("phones.csv")
    if not phones:
        return out + ["Not run yet."]
    out += ["| Phone | Class | Airplane | Check | Battery | Thermal (max) | Peak memory | Pose FPS mean (min) | Pose ms | ASR ms |",
            "|---|---|---|---|---|---|---|---|---|---|"]
    notes = []
    for p in phones:
        path = os.path.join(ROOT, "acceptance", "perf", p["file"].strip())
        try:
            with open(path, encoding="utf-8") as f:
                s = json.load(f)["summary"]
        except (OSError, ValueError, KeyError) as e:
            notes.append(f"{p['phone']}: could not read {p['file']} ({e.__class__.__name__}).")
            continue
        budget = p["class"].strip().lower() == "budget"
        fps_target = 8 if budget else 15
        th = s.get("maxThermal")
        th_name = THERMAL[th] if isinstance(th, int) and 0 <= th < len(THERMAL) else "–"
        fails = []
        if (s.get("batteryDropPct") or 0) > 3: fails.append("battery > 3%")
        if isinstance(th, int) and th > 1: fails.append("thermal above LIGHT")
        if (s.get("peakPssMb") or 0) > 700: fails.append("memory > 700 MB")
        if s.get("fpsMean") is not None and s["fpsMean"] < fps_target: fails.append(f"FPS < {fps_target}")
        if fails:
            notes.append(f"{p['phone']}: misses target on " + ", ".join(fails) + ".")
        check = s.get("checkS")
        out.append(
            f"| {p['phone']} ({p.get('ram_gb', '?')} GB, Android {p.get('android', '?')}) | {p['class']} | "
            f"{'yes' if yes(p.get('airplane')) else 'no'} | {fmt(check / 60 if check else None)} min | "
            f"{fmt(s.get('batteryDropPct'))}% | {th_name} | {fmt(s.get('peakPssMb'), 0)} MB | "
            f"{fmt(s.get('fpsMean'))} ({fmt(s.get('fpsMin'))}) | {fmt(s.get('inferMsMean'), 0)} | {fmt(s.get('asrMsMean'), 0)} |")
    out.append("\nTargets: battery ≤ 3% per check, thermal LIGHT or below, peak memory ≤ 700 MB, "
               "pose ≥ 15 FPS (mid-range) or ≥ 8 FPS (budget).")
    return out + notes


def apk(path):
    if not path:
        return []
    mb = os.path.getsize(path) / 1_000_000
    return ["### APK", f"`{os.path.basename(path)}`: **{mb:.1f} MB** (target ≤ 120 MB): {verdict(mb <= 120)}."]


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--out", help="write markdown here instead of printing it")
    ap.add_argument("--apk", help="APK whose size to report")
    a = ap.parse_args()
    parts = [chair_rise(), din(), recall(), grip(), checks(), perf(), apk(a.apk)]
    md = "## Acceptance and performance results\n\nGenerated by `scripts/acceptance_report.py` from `acceptance/`.\n\n" \
         + "\n\n".join("\n".join(p) for p in parts if p) + "\n"
    if a.out:
        with open(a.out, "w", encoding="utf-8") as f:
            f.write(md)
        print(f"wrote {a.out}")
    else:
        sys.stdout.write(md)


if __name__ == "__main__":
    main()

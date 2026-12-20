# Acceptance runs

Raw results from real phones. `scripts/acceptance_report.py` turns them into the tables in `docs/RESULTS.md`. Write down what happened, one row per run, failures included. Never copy a number from somewhere else.

| File | One row per | Columns to fill |
|---|---|---|
| `chair_rise.csv` | chair-rise run (10) | `app_reps` and `app_t_stand5_s` from the results screen; `true_reps` and `stopwatch_t_stand5_s` from a person with a stopwatch (stop at the 5th full stand) |
| `din.csv` | hearing run (3 per person) | `srt_db` from the export (`din_srt_db`), `duration_s` = hearing step time in the perf JSON, `earphones` = wired / bt / none |
| `recall.csv` | recall attempt (10), Hindi speakers, quiet room | `all_words_recognised` = yes if all 3 said words were heard right without tapping |
| `grip.csv` | GripTrialActivity round (10) | `told_apart` = yes if firm and light were told apart |
| `checks.csv` | full check | `team_member` yes/no, `age`, `minutes` (start to results), `needed_help` yes/no, `confusing_step`, `consent` = yes (verbal consent, no name stored) |
| `phones.csv` | phone | `class` = mid or budget, `airplane` yes/no, `file` = the JSON in `perf/` |

**Perf JSON:** after a full check, open Settings → Phone performance → share, and save the text as `perf/<phone>.json`.

Testers: use initials or "P1", "P2" only. No names, faces or recordings in this folder.

```bash
python3 scripts/acceptance_report.py --apk app/build/outputs/apk/release/app-release.apk --out docs/RESULTS.md
```

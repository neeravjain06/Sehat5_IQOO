# Sehat5: Privacy (DPDP), Safety and Claims, final

This is an engineering checklist, not legal advice. Pitch line: *"Private by design, ready for India's DPDP rules before they fully apply."*

## 1. DPDP Act 2023 and DPDP Rules 2025
The rules were notified on 14 Nov 2025, with obligations phasing in over 18 months. Sehat5 implements the core duties now.

| Duty | How Sehat5 meets it | Where |
|---|---|---|
| Notice before consent | A standalone screen before any data is collected, in Hindi or English, spoken and shown. It lists each data item with its purpose: profile (to personalise scoring), test results (to track change), up to 2 contacts (to send alerts the person approves). It explains how to withdraw, delete, export and raise a concern | `ui/consent` |
| Valid consent | A clear affirmative action (a "मैं सहमत हूँ / I agree" button or spoken हाँ). Nothing is pre-ticked. Optional sharing (family or ASHA alerts) has its own toggle | `ui/consent` |
| Easy withdrawal | Settings → Withdraw consent, in 2 taps or fewer. It stops collection and offers deletion | `ui/settings` |
| Erasure | Settings → Delete all my data wipes the DB, the key and the preferences at once, with a spoken confirmation | `core/data` |
| Access | Settings → Your data shows, live, how many items of each kind are held, where (encrypted, this phone), what is never kept, the permissions the installed app holds, and that it has no internet permission (read from the package at runtime). Settings → Export my data gives a readable copy (JSON) of everything held | `core/data`, `ui/settings` |
| Purpose limitation and minimisation | No camera frames, audio, location or contact list are stored, only derived numbers, answers and the contacts typed in. Height and weight are optional | all sensing |
| Security safeguards | Encrypted DB (SQLCipher with a Keystore-wrapped key), no backup or cloud export, `INTERNET` removed, no data-collecting SDKs | `core/data`, manifest |
| Retention | Kept until the user deletes it, with an optional auto-delete after 24 months (P1). Demo data is wiped when demo mode is turned off | `core/data` |
| Persons with disability | Only a **lawful guardian** (legally appointed) consents on someone's behalf. A family member who is simply helping is not automatically a lawful guardian. In that case the elder consents themselves while the helper reads the notice aloud. The onboarding question "Do you have a legally appointed guardian?" decides the path, and the guardian's name is recorded | `ui/consent` |
| ASHA mode | The ASHA reads the notice aloud to each elder and records consent per person (spoken हाँ plus a tap). Data stays on the ASHA's phone. In a real rollout the health department would be the data fiduciary, which the About screen notes | `ui/asha` |
| Grievance | The About screen lists a privacy contact (the team email for the prototype) | `ui/settings` |
| Sharing alerts | Every alert is previewed and sent by the user through the share sheet. There is no server, so nothing is sent silently | `alerts` |
| Family link (added 19 Dec) | The elder opts in on a separate notice (unticked box) before a code is made. The code is a 128-bit key shown once; update files are AES-GCM sealed with it and sent by the elder through the share sheet, still with no server. The family phone shows its own notice, keeps an encrypted copy, never schedules reminders, and can remove the elder or delete everything. Removing the link or making a new code stops new files opening. The key is never exported; links are counted in Your data. **ASHA phones (20 Dec):** the same code and file can also go to the elder's ASHA; the elder's notice and tick-box say "family or my ASHA". The ASHA reads her own notice before typing the code, her phone keeps an encrypted copy beside her other people (her own visit checks stay separate and only those count on her impact card), and she can remove the person and their copy. A withdrawal made on her phone blocks further imports until the person agrees again | `link`, `ui/link`, `ui/asha` |

## 2. Medical-claims boundary
- Sehat5 is a **screening and wellness aid**. It never names a disease or gives a diagnosis, and it always points to a doctor or the ASHA for anything flagged.
- **Never write:** "diagnoses", "detects dementia/depression/hearing loss", "medical device", "clinically proven/validated".
- **Write instead:** "screening check", "needs attention", "below your usual", "see a doctor".
- Credit WHO in the About screen and README: "based on WHO ICOPE Step 1 screening (adapted)".
- Research-stage parts (grip index, leg power from pose) are labelled "Experimental", with sources in the README.
- **Doctor sheet (added 18 Dec):** a one-page PDF (English or Hindi) of the ICOPE Step 1 results over time, the medicine names and a suggested ICOPE Step 2 assessment, worded for a clinician. It is built only when the user taps it, written to the private cache folder that delete-all clears, and leaves the phone only if the user picks an app in the share sheet (same as SMS alerts and the JSON export). It carries "Screening aid, not a diagnosis" on every page and a "Demo data" watermark for demo people. Hearing is never printed as a number (rule 5).
- **Medicines (added 18 Dec):** Sehat5 stores only the names and times the family enters, reminds at those times, and reads the printed expiry date off a strip. It does not check doses, interactions or suitability, and never tells anyone to start, stop or change a medicine. With 5 or more medicines a day it suggests asking the doctor for a medicine review (an ICOPE follow-up, falls-risk context). Camera frames of strips or prescriptions are read in memory and never stored.
- A commercial launch would need a regulatory review before making any claim beyond wellness and screening.

## 3. Physical safety
- **Chair rise:**
  - armless chair against a wall, clear non-slip floor, arms crossed
  - able to stand without arms (otherwise skip)
  - helper present in ASHA mode
  - a STOP button is always visible, plus voice stop (P1)
  - the test auto-ends after 10 s with no progress
  - stop if there's pain, dizziness or breathlessness (spoken in the safety gate)
- **Grip:** seated only; stop on any discomfort.
- **Walk-and-count (P2):** a clear path of 4 m or more, a helper present, optional.
- **Stop semantics:**
  - A deliberate stop or skip is `NOT_DONE` and never counts as decline.
  - Not being able to finish 5 rises is recorded honestly as "not completed" (an ICOPE flag), without any push to retry.
  - Two `NOT_DONE` in a row show WATCH ("we couldn't measure this twice; consider asking the ASHA or a doctor").
- **Mood:** a yes gets a supportive message, plus Tele-MANAS 14416 (free, 24×7), and never a label.

## 4. Honest demo and data
- Demo data always shows a "Demo data" banner, and is never presented as a real person.
- Filming a real elder needs their consent first. Show only what they agree to, and offer to delete the footage afterwards.
- Every statistic in the video, deck or README has a source in the README.

## 5. Open source and originality
- All app code is written during the Cup (Dec 16 onward). The commit history shows this, so commit often.
- Keep the repo private while building, and make it public (or share access) at submission if the portal asks for it.
- `THIRD_PARTY.md` lists:
  - MediaPipe (Apache 2.0), Vosk with its Hindi model (Apache 2.0) and JNA
  - CameraX, Room and SQLCipher (check its licence)
  - Domine and Atkinson Hyperlegible Next (OFL)
  - Gemma 3 (Gemma Terms of Use), if used at the final
  - any adapted sample code, with its source

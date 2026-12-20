# Sehat5 Round 2 video: shot list, shoot plan and script

Target 2:20 to 2:50 (PRD §10). Voiceover in Hinglish; the app stays in Hindi (its default) with English subtitles. A team member does the physical tests and is labelled as one on screen. Grip is not in the video (experimental, off by default). We have no budget phone, so the video does not claim one.

Film from `main` at `0b629d7` or later (reskin, helper bear and SOS merged). Raw footage lives outside the repo in `~/Desktop/PROJECTS/Sehat5_submission/demo_video/` (`raw/` = originals, `edit_30fps/` = constant 30 fps copies for the editor). Never commit footage.

## Fix before the final phone shoot
1. **"TEAM EMAIL TBD"** shows as the privacy contact on the consent screen and at the bottom of Settings (`privacy_contact`). It is visible in the E1 consent clip. Put the real team email in, then re-record E1 (5 minutes on the emulator).
2. **Age must be 40 to 120** to finish onboarding (`OnboardingViewModel.profileValid`), so a student can't enter his real age. Sahil is on camera with the profile "sahil", age 40. Keep the "Team member demonstrating" caption on screen in every P1 shot, and don't present his Results as an elder's.
3. Home's next-check card breaks "आज" over two lines ("आ / ज") when no check has been done. It shows on a fresh install (P1 setup). Neerav's UI: one-line fix, or avoid that frame.
4. Your data lists "SEND_SMS" and "CALL_PHONE" as raw names, not Hindi labels (came in with SOS). Minor; avoid that frame or fix.
5. Amma's Results show "इस हफ़्ते दवा ली: 21 में से 0 बार" (took 0 of 21 doses this week). Cut around it in the edit.

## Grip trial (20 Dec, 15:08)
OnePlus 9 Pro, seated, 10 rounds: **0 of 10 told apart, FAIL**. Rows in `acceptance/grip.csv`; grip stays off and out of the video.

## Shots done on the emulator (20 Dec, 14:40 to 14:55)
| ID | File | Length | What it shows |
|---|---|---|---|
| E1 | `E1_launch_consent.mp4` | 1:21 | Launch logo → sunrise → language → role (बुज़ुर्ग) → who agrees → consent: what we keep, never kept, your rights, **unticked** alert box → मैं सहमत हूँ. Re-record after fix 1 |
| E2 | `E2_demo_amma.mp4` | 1:16 | Settings → डेमो डेटा → Home "नमस्ते, Amma" with the lemon banner → Results: उठना-बैठना ध्यान दें, "आपका सामान्य 11.0 s · इस बार 14.6 s", 7-check trend, all 6 capacities, "यह जाँच में मदद है, निदान नहीं" |
| E3 | `E3_tell_family.mp4` | 0:30 | "भेजने से पहले देख लें" preview starting "[डेमो, असली व्यक्ति नहीं]", SMS to Raju (demo) / दूसरा ऐप (WhatsApp…) |
| E4 | `E4_doctor_pdf.mp4` + `E4_doctor_sheet_demo.pdf` | 0:57 | Language choice → English doctor sheet in print preview with the DEMO DATA watermark. The PDF file itself is in `raw/` for a sharp close-up |
| E5 | `E5_your_data_delete.mp4` | 1:08 | आपका डेटा: "यह ऐप इंटरनेट इस्तेमाल नहीं कर सकता", live counts, encrypted, never kept, permissions → मेरा सारा डेटा मिटाएँ → सब कुछ मिटाएँ → back to the language screen |
| E6 | `E6_asha_referrals.mp4` | 1:02 | ASHA mode Home → रेफ़रल सूची: impact card (zeros, "डेमो वाले लोग गिने नहीं जाते"), Amma's row, referral preview with her medicines |
| E7 | `E7_home_meds.mp4` | 0:41 | Amma's Home: today's medicines, tap "ले ली", helper bear sheet → "जाँच करनी है" → it points at the start button |
| E8 | `E8_check_stop.mp4` | 2:03 | Check start (mic permission) → step 1 quiet room → step 2 three words (पेड़, खिड़की, दाल) → step 3 safety gate → **रोकें** → "रोक दिया… नहीं हुआ के रूप में सेव". Backup for P2 |

The emulator has no usable camera, so nothing past the safety gate can come from it.

## Shots that need people and the real phone
| ID | Shot | Phone | Who | Recorded by |
|---|---|---|---|---|
| P1 | Full live check in airplane mode + DND: room → words → gate → chair rise (skeleton, count, time, leg power) → digits in noise on earphones → mood, weight, vision by voice → recall. 2 takes | Sahil's OnePlus 9 Pro on a stand | Sahil does it, Neerav films | Phone's own screen recorder with internal audio + a second phone filming him side-on |
| P2 | STOP during the chair rise: helper taps रोकें → Stopped screen | same | Sahil taps | same (E8 is the backup) |
| P3 | Still in airplane mode: pull down quick settings (airplane icon) → Settings → फ़ोन का प्रदर्शन (FPS, battery, heat, memory) | 9 Pro, and the 7T if possible | Sahil (7T: Neerav) | phone recorder |
| P4 | Airplane off. Demo on → नतीजे → परिवार को बताएँ → दूसरा ऐप → WhatsApp → send to Neerav. Neerav's phone films it arriving | 9 Pro + Neerav's phone | both | scrcpy on USB (`scrcpy --record=P4.mkv --audio-dup --video-bit-rate=16M`) + Neerav's recorder |
| P5 | Desk close-ups: हां heard by voice, digit pad in the hearing test | 9 Pro on USB | Sahil | scrcpy |

### Shoot runsheet (~60 min, in this order)
1. **Setup:** release APK (`app-release.apk`, built from `main`) installed fresh. Onboarded as "sahil", age 40, "बुज़ुर्ग खुद सहमति दे रहे हैं" (done 20 Dec 15:11). **Demo mode off**, or the live check is saved for Amma. Battery > 50%, brightness high, DND on, airplane on, earphones charged, quiet room, light from the front.
2. **Chair rig:** armless chair against a wall. Phone on a stand 2.5 to 3 m away, side-on, at hip height, whole body inside the green frame. Second phone on a tripod, filming the person and the phone together.
3. P1 take 1 and take 2. Arms crossed, no rush; stop if anything feels off.
4. P2 straight after, same rig.
5. P3 while still in airplane mode.
6. Airplane off → P4 → then turn demo mode off (this removes the demo data).
7. P5 at the desk.

## Voiceover (Hinglish, Sahil + Neerav), for the 2:43 cut

Fits the current cut (`build/sehat5_video.mp4`, 2:43). One line = one file.

**How to record**
- Phone voice memo, quiet room (no fan), phone about 15 cm from your mouth, same spot for every line.
- Name each file by its ID and your name, e.g. `S08_neerav.m4a`. Leave 1 second of silence before and after.
- Read calmly; don't rush to fit the time. If a line runs long, the video waits for it.
- Two takes of a line are fine; I'll use the second unless you say otherwise.

| ID | Starts | Time | Who | Line |
|---|---|---|---|---|
| S00 | 0:00 | 4 s | Sahil | Sehat5. Catch the decline, not the fall. |
| S01 | 0:04 | 6 s | Sahil | Kamzori girne se mahino pehle shuru hoti hai. India mein saath saal se upar, lagbhag pandrah crore log hain. |
| S02 | 0:10 | 6 s | Sahil | Sehat5 Hindi mein bolkar guide karta hai. Jawab awaaz se, ya ek tap se. Typing kabhi nahi. |
| S03 | 0:17 | 7 s | Sahil | Data lene se pehle saaf notice aur consent: kya rakhte hain, aur kya kabhi nahi rakhte. |
| S04 | 0:24 | 7 s | Sahil | Paanch minute, aath steps. WHO ICOPE ki chhe cheezein, sirf phone ke apne sensors se. |
| S05 | 0:32 | 5 s | Sahil | Yaad ke liye har baar teen naye shabd, jo aakhir mein poochhe jaate hain. |
| S06 | 0:37 | 4 s | Neerav | Physical test se pehle safety gate. STOP hamesha screen par. |
| S07 | 0:41 | 6 s | Neerav | Phone dhaai meter door, side mein. Frame hara hua, matlab sab set. |
| S08 | 0:47 | 18 s | Neerav | Yahan hamari team ke Sahil paanch baar kursi se uth rahe hain. Camera phone par hi ginti aur time karta hai. Chaudah second se zyada laga, to WHO flag. Published Alcázar formula se leg power bhi. Aur camera ki koi photo ya video kabhi save nahi hoti. |
| S09 | 1:05 | 11 s | Neerav | Sunne ke liye digits-in-noise: shor ke beech teen ank, dus round. Result hamesha apne usual ke saath trend mein dikhta hai, grade nahi. |
| S10 | 1:16 | 10 s | Neerav | Phir mood, bhookh aur weekly weight, nazar, aur teen shabd, mahina aur din. Low mood par Tele-MANAS helpline bhi dikhti hai. |
| S11 | 1:26 | 7 s | Sahil | Result aapke apne usual se compare hota hai. Ek bura din, pattern nahi hota. |
| S12 | 1:33 | 12 s | Sahil | Yeh demo data hai: Amma, bahattar saal. Unka usual gyarah second tha, ab saadhe chaudah. Ek hafte se zyada se aisa hai. Aisa lagaataar badlaav hi alert banata hai. |
| S13 | 1:45 | 6 s | Sahil | Family ko message user khud padhta hai, aur khud bhejta hai: SMS ya WhatsApp se. |
| S14 | 1:52 | 5 s | Sahil | Doctor ke liye ek page ki sheet, Hindi ya English mein. |
| S15 | 1:57 | 7 s | Sahil | ASHA mode: ek phone par poore gaon ke buzurg, har ek ki apni consent, aur referral list. |
| S16 | 2:04 | 9 s | Neerav | Dawaiyon ke naam aur time ek baar daalo; phir bolkar yaad dilaya jaata hai. Sehat5 dawai ki salaah kabhi nahi deta. |
| S17 | 2:13 | 15 s | Neerav | Sab kuch phone par hi rehta hai. App ke paas internet permission hi nahi hai, data encrypted hai, aur camera, awaaz ya location kabhi save nahi hote. Dekho kya rakha hai, copy lo, ya sab delete karo: do tap mein. |
| S18 | 2:28 | 7 s | Neerav | Helper kabhi bhi STOP daba sakta hai. Rukna 'not done' save hota hai, decline nahi. |
| S19a | 2:36 | 4 s | Sahil | Sehat5: screening aid, diagnosis nahi. Catch the decline, not the fall. |
| S19b | 2:40 | 2 s | Neerav | Team Agentic Chaos. |

**Say it like this**
- Sehat5 = "Sehat Five". ICOPE = "eye-cope". ASHA = "aa-sha". Alcázar = "al-kaa-zar". Tele-MANAS = "tele-mun-us".
- Numbers in Hindi as written: "chaudah second", "saadhe chaudah", "bahattar saal".

Totals: Sahil 12 files (S00–S05, S11–S15, S19a), Neerav 9 files (S06–S10, S16–S18, S19b).

### Wording checks (COMPLIANCE.md, CLAUDE.md rules 4 and 5)
- No condition is named, and nothing says "diagnose" or "detect". The script uses decline, flag, usual and doctor.
- No price is quoted (₹99 is an untested hypothesis, PRD §9). Only "monthly plan" and "about ₹0 per check".
- Every number has a source on screen. Demo shots always show the lemon banner. The teammate is labelled. Hearing is never shown as a grade. Grip is absent.

## Edit notes
- 16:9, 1080p. Phone footage sits in a plain phone outline on glacier #EAF3F9 or navy #0F2340; titles in Domine.
- English subtitles for the voiceover and for the app's Hindi voice.
- Music low under the voiceover, ducked further under the app's voice.
- Record the voiceover last, against the cut, in a quiet room. A phone voice memo held 15 cm from the mouth is fine.
- Read the script aloud with a stopwatch: if it runs past 2:50, trim section 4 or 6 first.

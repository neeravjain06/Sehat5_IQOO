# Sehat5 Round 2 video: shot list, shoot plan and script

Target 2:20 to 2:50 (PRD §10). Voiceover in Hinglish; the app stays in Hindi (its default) with English subtitles. A team member does the physical tests and is labelled as one on screen. Grip is not in the video (experimental, off by default). We have no budget phone, so the video does not claim one.

Film from `main` at `0b629d7` or later (reskin, helper bear and SOS merged). Raw footage lives outside the repo in `~/Desktop/PROJECTS/Sehat5_video/` (`raw/` = originals, `edit_30fps/` = constant 30 fps copies for the editor). Never commit footage.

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

## Script (Hinglish voiceover, about 2:35)
Calm pace. The app's Hindi voice plays low under the voiceover and gets English subtitles. **Bold** = text on screen.

**1. Hook, 0:00 to 0:20.** Visual: a chair, the phone on a table, E1 launch.
> "Ghar ke buzurg aksar tab doctor tak pahunchte hain jab woh gir chuke hote hain. Par decline girne se mahino pehle shuru ho jaata hai: kursi se uthna dheema, yaad thodi kam, shor mein sunna mushkil. India mein saath saal se upar ke 14.9 crore log hain, aur 2050 tak 34.7 crore honge."

**149 million Indians are 60+ → 347 million by 2050** · *Source: UNFPA & IIPS, India Ageing Report 2023*

**2. What it is, 0:20 to 0:35.** Visual: E7 Home → "जाँच शुरू करें", quick cuts of the 8 steps (E8 + P1).
> "Yeh hai Sehat5. WHO ka ICOPE Step 1 screen, sirf phone ke apne sensors se. Paanch minute, Hindi mein bol ke guide karta hai, aur bina internet ke. Chhe cheezein dekhta hai: chalna, yaad, sunna, dekhna, mood aur vitality."

**Based on WHO ICOPE Step 1 (2019), adapted**

**3. Chair rise, 0:35 to 1:05.** Visual: P1 split screen, person left, phone screen right (gate → skeleton and count → result).
> "Physical test se pehle safety gate: kursi deewar se lagi hai? Bina haath ke sahare uth sakte hain? Phir camera paanch baar uthna ginta hai aur time karta hai. Yahan hamari team ke Sahil dikha rahe hain. Chaudah second se zyada laga to WHO flag. Aur published Alcázar formula se leg power bhi, sirf ek phone se. Camera ki koi photo ya video kabhi save nahi hoti."

**Team member demonstrating** · **WHO flag: 5 rises > 14 s** · *Alcázar et al., Experimental Gerontology 2018*

**4. Memory and hearing, 1:05 to 1:30.** Visual: E8 three words, P1 digits in noise, recall by voice (P5).
> "Yaad ke liye har baar teen naye shabd: ek paudha, ek ghar ki cheez, ek khaana. Baad mein bol ke yaad karna hai; Hindi voice recognition phone par hi, offline chalti hai. Sunne ke liye digits-in-noise test: shor ke beech Hindi ginti, earphones par. Kahin typing nahi. Har sawaal bola jaata hai, aur caption bhi hota hai."

**5. Amma's alert, 1:30 to 1:55.** Visual: E2 (banner in shot), E3 preview, P4 WhatsApp arriving, E4 doctor sheet.
> "Ek bura din alert nahi hota. Sehat5 har insaan ko uske apne 'usual' se compare karta hai. Yeh demo data hai: 'Amma, 72'. Pichle das din se kursi se uthna dheema hua hai, to family ke liye message banta hai. User use khud padhta hai, aur khud bhejta hai. Doctor ko dikhane ke liye ek page ka PDF bhi."

**Demo data, not a real person**

**6. Offline and performance, 1:55 to 2:10.** Visual: P3 airplane icon, फ़ोन का प्रदर्शन, E5 "यह ऐप इंटरनेट इस्तेमाल नहीं कर सकता".
> "Poora check airplane mode mein chalta hai. App ke paas internet ki permission hi nahi hai. Aur yeh raha performance log: FPS, battery, garmi aur memory, har check ke saath."

Show only numbers that are actually on screen in P3. Say "aur 2019 ke OnePlus 7T par bhi" only if Neerav films it on the 7T.

**7. Privacy and safety, 2:10 to 2:22.** Visual: E1 consent with the unticked box, E5 your data → delete, P2 (or E8) STOP.
> "Data lene se pehle consent. Sab kuch phone par encrypted. Kya rakha hai dekho, copy lo, ya sab kuch delete karo: do tap mein. Aur helper ke liye STOP button hamesha screen par. Rukna 'not done' save hota hai, decline nahi. Dobara karne ka koi pressure nahi."

**DPDP Act 2023 · encrypted on the phone · no internet permission**

**8. Business and close, 2:22 to 2:40.** Visual: E6 referral list, then the end card.
> "Families ke liye ek monthly plan. Aur ASHA workers ke liye: ek phone par poore gaon ke buzurg, referral list ke saath. Har check ka kharcha lagbhag zero: na extra hardware, na cloud. Sehat5: screening aid, diagnosis nahi. Catch the decline, not the fall."

End card: **Sehat5 · Team Agentic Chaos (1032) · iQOO Builders Cup 2026** · **Screening aid, not a diagnosis.**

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

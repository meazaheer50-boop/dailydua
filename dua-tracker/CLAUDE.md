# Daily Dua: context for the next chat

**The app is called Tamam (تمام, "complete") since version 1.6 (27 Dec 2026).** The name under the icon is "Tamām" since 1.8 (Arabic in 1.6 and 1.7); the icon itself is the Arabic word. English sentences say "Tamām", with the bar on the second a (his wish, 28 Dec); links and file names stay `tamam`. The package `com.dailydua.tracker`, the signing key, `DailyDua.apk`, the download link and the `Documents/DailyDua` backup folder keep their old names on purpose, so people's data and updates carry on. Icon: a gold crescent with the word in it, the two dots of the ta drawn as stars (Zaheer's choice; keep the letters readable as ta, meem, alif, meem). The repository is called `tamam` since the same evening (it was `dailydua`, and `snoring-cat` before that). github.com links redirect, github.io links do not: the page moved to https://meazaheer50-boop.github.io/tamam/dua/. Never create a new repository called `dailydua` or `snoring-cat`: phones with 1.6 or older ask the old address for updates.

Read this before changing anything. Last updated 25 Dec 2026.

## The project

Zaheer's Android app of duas, adhkar and selected surahs. He shares the APK with friends.
Repo `meazaheer50-boop/dailydua` (called `snoring-cat` until 27 Dec 2026; a session attached under the old name keeps using it; never create a new repo called snoring-cat, or the redirect that version 1.3 may rely on stops), branch **`dua-tracker`**, folder `dua-tracker/`, package `com.dailydua.tracker`.
Kotlin 2.0.20, Compose (BOM 2024.09.03), Material 3, media3, DataStore, minSdk 26, targetSdk 35.

**How he works:** short messages, often with a phone screenshot. He wants the change built, tested and the
`DailyDua.apk` file sent in the chat, with a short, honest summary. His phone is a Huawei Nova 10.

## What he asked for (do not undo)

- Liquid glass look; faith-themed backgrounds. Aurora, Fajr, Ink, Tawaf and Candle were removed on request.
- Opening: a plain page where a pen writes the salam, slow and minimalist, with a switch in Settings.
- Quran pages in **both** styles, Clean (default) and Lined, with a switch. Pages or Text is remembered.
- Page view of a short surah shows only that surah. Heart in the bottom bar. Brightness button: light, mid, dark.
- Zikr counts with volume down, also with the screen off.
- Backup is local, automatic, and restores without prompting.
- Benefits is a clear button, lighter than Start reading.
- First run says that not all 114 surahs are included.

## Code map (`app/src/main/java/com/dailydua/tracker/`)

| File | What it does |
|---|---|
| `data/Dua.kt` | `Dua` model, the daily duas and the audio readers. `SampleDuas.all` joins everything. |
| `data/Adhkar.kt`, `LifeDuas.kt`, `MoreDuas.kt` | The library. **`LifeDuas.kt` is generated: edit `tools/build_duas.py`.** |
| `data/<Name>Data.kt` | Timed lines for each recitation. |
| `data/Mushaf.kt` | Surahs in the Quran tab: page counts for both styles, benefits. |
| `data/DuaRepository.kt` | DataStore: settings, progress, reminders, last page and last verse, backup JSON. |
| `platform/AutoBackup.kt` | Local automatic backup and restore. |
| `data/IslamicDate.kt` | Islamic date for Mauritius (see the section on it), with a day adjustment. |
| `data/PrayerTimes.kt`, `ui/PrayerCard.kt` | Start of each prayer in Mauritius, and the card on Today. |
| `playback/ZikrCounter.kt` | Shared counts and the screen-off counting service. |
| `ui/DuaSheet.kt` | Dua sheet and tap counter. Buttons must stay visible for long duas. |
| `ui/QuranScreen.kt` | Surah cards and the reader (pages and text). |
| `ui/DuaReaderScreen.kt` | Reader that follows the audio line by line. |
| `ui/Components.kt`, `BackgroundStyles.kt` | Glass components, backgrounds, tab bar. |
| `app/src/androidTest/.../ScreenTour.kt` | The UI tour. Extend it with every feature. |

Adding a surah: follow `ADDING_SURAHS.md`.

## Religious text: rules

- **Never type Arabic from memory.** Quran comes from the `quran-json` npm package (Tanzil Uthmani). Hadith comes from
  `github.com/fawazahmed0/hadith-api` (`editions/ara-<book>.min.json`), or Hisnul Muslim (`github.com/wafaaelmaandy/Hisn-Muslim-Json`).
- Show the reference, and say so when scholars differ on the grade.
- SRT files or captions are for timing only, never for wording.
- State of the checks: all hadith adhkar compared with the collections. Qunoot and Khatm were typed by ear or from captions and
  only partly corrected. The English and transliterations are not checked by a scholar.
  Seven Khatm lines were corrected from meaning and should be heard: 5:46, 7:18, 7:44, 12:09, 14:05, 14:37, 14:50.

## Build and test (compile in the sandbox, test and release on GitHub Actions)

- `dua-android.yml` builds on push and updates the pre-release `dua-tracker-latest` with `DailyDua.apk`.
- `dua-ui-test.yml` runs the tour on an emulator and pushes screenshots to branch `dua-ui-shots`.
- After pushing: `sh dua-tracker/tools/check_ci.sh <folder>`. About 9 minutes. Look at the screenshots, not only the result.
- `gh release` commands are blocked. Fetch the APK with:
  `id=$(gh api repos/meazaheer50-boop/snoring-cat/releases/tags/dua-tracker-latest --jq '.assets[]|select(.name=="DailyDua.apk")|.id')`
  then `gh api -H "Accept: application/octet-stream" repos/meazaheer50-boop/snoring-cat/releases/assets/$id > DailyDua.apk`
- Signing uses repo secrets `DUA_KEYSTORE_B64` and `DUA_KEYSTORE_PASSWORD`. Never commit keys. A new key would stop updates installing.
- Commit as `Claude <noreply@anthropic.com>`. No force-push. A "push negotiation failed" warning is harmless.
- Put `[skip ci]` in the message for documentation-only commits.

## Lessons

- **Screen-off volume keys:** Android 13+ gives them to a remote-volume media session only when casting. The service plays
  silence, reads the media volume every 40 ms, counts each step down and puts the volume back. Volume broadcasts arrive
  late and merged on a busy phone, so do not rely on them. The tour presses the key as root (`tools/press_volume.sh`).
- Sheet text takes `weight(1f, fill = false)`; a fixed height pushed Close off his screen.
- The text view saves a verse, not a scroll offset, so it survives size changes.
- Clear focus after a search, or the first Back press is swallowed.
- Use `hide_error_dialogs` in the emulator, or launcher pop-ups fail the tour.

## Waiting on Zaheer

1. Audio for more surahs (As-Sajdah was suggested). Al-Fatihah, Al-Falaq, Al-Kafirun and Al-Baqarah 285-286 were added 25 Dec 2026.
2. Whether he wants notifications at prayer times (the times themselves are in since 27 Dec 2026).
3. Whether screen-off counting works on his Huawei.

Ideas offered, not yet chosen: Ramadan section (about 8 Feb 2027), home screen widget,
sharing a dua as a picture, qibla.

## iPhone version and shared code (26 Dec 2026)

- `../dua-ios` builds the same app for iPhone from these files; read its `README.md` before editing. Android-only code
  lives in the `platform` package here (`Platform.kt`, `PlatformUi.kt`, `AutoBackup`, `ZikrCounterService`, `SalamIntro`...).
- `data/Day.kt` replaces `java.time.LocalDate`; the UI tour checks it against the phone's calendar.
- The Silk background was removed at his request (too close to Dunes). Dunes is the default, also for anyone who had Silk.
- Both apps can be compiled in the sandbox: the Android SDK installs from dl.google.com with `sdkmanager`.
- Backgrounds were redrawn on 26 Dec 2026 at his request: all designs live in `ui/Backdrops.kt` (class `Backdrop`), the list in
  `ui/BackgroundStyles.kt`. Dome and Embers were removed; Night sky, Mountain, Madinah, Al-Quds, Mushaf, Tilework and Sakura (his idea) added.
  Settings shows a picture of each (`BackdropPreview`). Shapes that do not move go through `BackdropCache`.
  Designs he has turned down, do not bring back: Ripple, Fireflies, Aurora, Fajr, Ink, Tawaf, Candle, Silk, Dome, Embers.

## Motion and solid glass (26 Dec 2026)

- Zaheer asked for motion in every background and for cards and buttons that are less transparent. Every design must visibly change within about 1.5 s; the test phone has animations off, so motion is checked by comparing drawn frames.
- `glassSurface` draws a solid `frost` under its tint so text reads over any picture. On `GlassVariant.EMERALD` in the dark theme use `c.ink` for text, not `c.onBrand` (dark on dark).

## Playing without stutter (26 Dec 2026)

- `PlayerHub.state` ticks four times a second. Screens use `rememberPlayer()` (no position); only the seek bar and the time text follow the position. Read animated values inside draw or `graphicsLayer`, not while composing.
- The UI test uses the plain Android image (`target: default`). On 26 Dec Google's services in the `google_apis` image overloaded the emulator: even a build that had passed twice then hung. If the tour stops, look at `live_tail.txt` and `host.txt` on `dua-ui-shots`.

## Designs and smooth navigation (26 Dec 2026, evening)

- Removed Veil and Contour (do not bring back). Added Classic crescent (`hilal0`, the first Crescent) and Plain (nothing drawn). The waves in both Crescents must move without the player.
- He noticed that navigation had become less smooth. The background is now kept as a finished picture (offscreen layer), stands still while screens change or a reader covers it (`GlassBackground(hold)`), and moves at half rate on 90/120 Hz. A glass surface has one animation, not five. Settings previews are drawn once, after the page has slid in.
- `dua-perf.yml` measures tab switching against an older commit; run it before and after anything that touches the glass or the background.
- Tried and measured slower: drawing the sliding tab as one offscreen picture. Do not add it back.

## Download link and update notice (27 Dec 2026)
- **Link to share:** https://meazaheer50-boop.github.io/tamam/dua/ (branch `main`, folder `dua/`, published by `pages.yml`). Its button is the fixed link to the APK in release `dua-tracker-latest`.
- **Telling people about a new version:** `dua-tracker/update.json` holds `release`, `version`, `notes` and `url`. CI publishes it as `latest.json` beside the APK. The app (`platform/Updates.kt`, `ui/UpdateNotice.kt`) reads it on opening and at most every 3 hours; a higher `release` than its own shows a card on Today, a gold dot on Settings and a row under "About the app".
- **Raise `release` by 1, set `version`, and write short plain `notes` (the first shows on the card) only when people should be told.** Leave the file alone for small pushes, so nobody gets a notice for every build.
- The version name and `BuildConfig.RELEASE` come from the same file. INTERNET permission is only for this check. Copies older than 1.3 have no check and must be updated by hand once.
- The iPhone version has an empty `Updates` (it cannot install from a link).

- `announce` in `update.json`: while `false`, CI publishes `latest.json` with the release number one lower, so nobody gets a notice. When Zaheer says to notify everyone, set it to `true` and push. For the next version, raise `release` and set it back to `false` until he says so.

## Prayer times and Islamic date for Mauritius (27 Dec 2026)
- He wants Mauritius only, start times only, and everything automatic. All worked out on the phone, no internet.
- Times: sun over Port Louis; sehri ends at 18 degrees minus 2 min; Fajr 10 min after that; Zohr noon + 6; Asr Shafi'i by default since 1.9, his wish (Hanafi, which the mosque uses, by a switch in Settings); Maghrib sunset + 2; Esha 17 degrees + 2. This gives exactly the start times on jummahmasjid.org for 27 Dec 2026, and sehri/iftar of 29 Nov 2026. Not checked on other days of the year.
- He asked whether to get the mosque's permission, so their timetable (namaztimes.jummahmasjid.org) was NOT opened in his browser or copied. Do not copy it without their yes.
- Islamic date: month starts Muharram to Rajab 1448 from the Mauritius Hilaal Committee; later ones to 2037 from Yallop's crescent rule at Port Louis (threshold 0.03 fits all seven). The setting moves it -2..+2 under a new key, `hijri_adjust_mu`.
- UI test: `wm size` kills the emulator (all versions tried); use `wm density`. The emulator version is pinned.

## Posters, notices, hiding prayer times (27 Dec 2026, version 1.5)
- Zaheer expects the update notice whenever a version brings something new: test with `announce: false`, then set it to `true`. Small fixes: leave `update.json` alone.
- The update card also sits at the top of Settings (there without "Later").
- "Prayer times" switch in Settings hides the card on Today and the Asr choice.
- **Poster without a new app:** on branch `main`, put a picture (jpg/png/webp, under 4 MB, portrait such as 1080x1350) in `dua/` and fill `dua/poster.json`: a new `id`, `picture` (file name only), `text` (what it says, for screen readers), `from` and `until` (yyyy-mm-dd, Mauritius). Push to `main`; Pages publishes in about a minute. Phones with 1.5 or newer show it once, when the app opens. Empty `id` means no poster. Show Zaheer the picture and get his yes before publishing, because it reaches everyone. `poster-test.json` is only for the UI test; keep it.
- Islamic date table ends 31 Dec 2036; after that it falls back to the Saudi calendar. Prayer times have no end.

## Posters he sends himself (28 Dec 2026)
- His own page: https://meazaheer50-boop.github.io/tamam/poster/ (branch `main`, `poster/index.html`). It shows what is in the app, sends a photo with dates, changes dates, removes. Needs a fine-grained GitHub key of his, limited to this repository with Issues: Read and write, kept in his browser. That key cannot touch code or releases; never widen it (contents access could change the app).
- How it works: the page opens an issue, puts the photo in the comments as base64 pieces, then renames the issue to "[Poster] ...". `poster.yml` (owner's messages only) runs `.github/poster/poster.py`, updates `dua/poster.json`, starts `pages.yml`, answers in the issue and deletes the pieces. Two issue forms do the same by hand: /issues/new/choose.
- Posters reach only version 1.7 or newer. Each phone shows a poster once. He removed all posters on 28 Dec; ask before sending one, and check first whether he has sent one himself.

## French version (live since 2.0, 28 Dec 2026)
- He has nobody to check translations, so French meanings must come from trusted published sources, copied exactly, never translated by us.
- Quran (32 duas and all surahs): Hamidullah, `quran_fr.json` in npm `quran-json` (from Tanzil). Check Tanzil's and QuranEnc.com's terms first.
- Hadith duas: 1) HadeethEnc.com API (`language=fr`, no key; terms: text unchanged, credit HadeethEnc.com, no bad ads, app use allowed). `french/search.py` found French for about 32 of 61; check each match by eye, it only compares words. 2) "Les Invocations quotidiennes et la Roqya légiférée" (d1.islamhouse.com/data/fr/ih_books/single/fr-doaa-walrruqyt-alshareia.pdf). 3) "La citadelle du musulman", chapters 1-22 on IslamHouse (b.islamhouse.com/fr/audios/169380; translated by Terghînî and Leenen, revised by Ismael Mahmûd Al-Lakhamî).
- Do not copy: Al-Jeraissy's Anthologie (all rights reserved), hisnulmuslim.com (Tawhid's book).

### How it is built
- `data/Lang.kt`: `t("English", "Français")` everywhere on screen; `Lang.french` follows the phone unless "en"/"fr" is chosen in Settings (key `language`). `SampleDuas.all` and `Mushaf.all` give the French ones by themselves. Any new text needs both languages.
- `data/FrenchData.kt` is made by `french/build.py` from `french/duas.py`, `khatm.txt`, `qunoot.txt`; it stops being right if a published text differs from its source by one letter (it lists problems). Sources live outside the repository.
- Khatm and Qunoot: our own French, he said to translate them directly; the note in the app says no scholar has read it. One Khatm line about "usurping Jews" is left without French on purpose; he was told.
- Every dua has a published French text since 2.1; the last 10 came from IslamWeb.net, two IslamHouse books and Al-Albani's Sahîh al-Adhkâr. The two Janazah duas for a child still have none.
- The open hadith-api collection (fawazahmed0) has French too, but its translator is unknown: only for comparing.
- Test app beside the real one: `gradle :app:assembleRelease -PtestApp=FR` (id `.test`, own backup file, no update notices). `FrenchTour` walks through in French after `ScreenTour`.
- `update.json` may have `notes_fr`.

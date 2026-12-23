# Changelog

All notable changes to Rhapsode are listed here, newest first.

## v0.4.0

### Better Matching
- Only Topic, VEVO and the artist's own channels count as official. Other uploads are marked **Unverified** and are never better than LOW.
- Titles are compared more strictly, so "Boy In Luv" is no longer picked for "Boy With Luv".
- The right version now comes first. Japanese, live and acapella versions, "(Taylor's Version)" re-recordings and fan edits no longer beat the original.
- Each search checks 50 results, at no extra quota cost.
- New extra search for songs filed under a title in another script, such as Korean.

### App Improvements
- New **splash screen**: the gold Rhapsode logo on the dark background while the app opens.
- Playlist and album **covers** from Spotify, in both no-login and login mode. Tap a cover to open it in Spotify.
- New **Rescan** button (↻) to search a playlist again. Matches made under older rules are searched again automatically.
- Each match now shows **Topic**, **Official** or **Unverified**.

### Fixes
- Fixed a crash when a playlist contains the same song twice.
- Status bar icons are now readable on the dark theme.
- The YouTube API key no longer appears in debug logs.

---

## v0.3.1

### Fixes & Improvements
- **Matching accuracy** (`TitleNormalizer.kt`): language tags (Japanese, Korean, Chinese, English, Spanish) now need an explicit `ver`, `ver.` or `version`, so titles with words like `Eng/Rom/Han` or `KBS` are no longer penalised by mistake.
- **Scorer cleanup** (`MatchScorer.kt`): removed debug `println` logs and simplified how the best result is picked.
- README updated to match the scoring rules.

---

## v0.3.0

### New Look: Dark "Listening Room" Theme
- New app-wide dark theme (`Theme.kt`): near-black background, laurel-gold accent, coral highlights, and consistent typography across all screens.
- New **Rhapsode logo**: two beamed notes with curled heads, drawn as a vector (`RhapsodeLogo.kt`).
- New **app icon**: gold logo on a dark background as an adaptive launcher icon, with support for Android 13+ themed icons.

### Redesigned Screens
- **Paste link screen** (`PasteLinkScreen.kt`): logo and title, new tagline "Your playlist, just accessed locally", numbered steps, a built-in **Paste** button in the link field, a full-width **Scan playlist** button, and a simpler "Log in with Spotify instead" option.
- **Playlist screen** (`TrackMatchScreen.kt`): header card with playlist name, "X tracks · Y matched" count and a progress bar; each song shown as a card with a coloured tile; colour-coded confidence pills (**HIGH** / **MEDIUM** / **LOW** · Topic / Audio / cached); restyled action icons.
- Removed the inline "why this match" scoring details for a cleaner list.

### Fixes & Improvements
- Corrected app version info (`versionCode = 2`, `versionName = "0.3.0"`), so Android recognises this build as an update.
- `abiFilters` set to `arm64-v8a` only for a smaller APK on physical phones.

---

## v0.2.0

### MP3 Audio Downloads
- Added per-track on-device **Download** button on matched Spotify playlist tracks (`TrackMatchScreen`).
- Extracts and converts YouTube audio directly to MP3 (`--audio-format mp3`, `--audio-quality 0`) using `youtubedl-android` and `FFmpeg`.
- Saves downloaded tracks cleanly to **`Music/Rhapsode/`** via Android Scoped Storage (`MediaStore`).
- Added live download state feedback in the UI: circular progress indicator, completed checkmark, and error/retry state.

### Fixes & Improvements
- Initialized `YoutubeDL` and `FFmpeg` at app startup in `RhapsodeApp.kt` with a thread-safe fallback in `AudioDownloader.kt`.
- Added automatic `yt-dlp` self-update (`UpdateChannel.STABLE`) on first download to resolve YouTube HTTP `403 Forbidden` / SABR streaming errors.
- Configured `abiFilters` for `arm64-v8a` and `x86_64` compatibility across physical Android devices and emulators.

### Notes
- The **first download** after installing takes a few extra seconds while `yt-dlp` updates itself in the background.
- Downloaded files are saved to your device's **`Music/Rhapsode/`** folder and will appear in your default music player.
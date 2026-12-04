# Testing

## Automatic (CI, on every pull request and push to `main`)

| Check | Command | Catches |
|---|---|---|
| Script tests | `python3 -m unittest discover -s scripts/tests` | Version maths, keystore-secret decoding, the emulator tests' screen reader |
| Unit tests | `./gradlew testDebugUnitTest` | Logic bugs in plain-Kotlin classes (`app/src/test/`) |
| Lint | `./gradlew lintDebug` | Android API misuse, missing translations, accessibility, hard-coded text, … (errors fail the build) |
| Debug build | `./gradlew assembleDebug` | Compile errors; produces the APK to test on the phone |
| Release build | `./gradlew assembleRelease` | Problems caused by R8 minification / resource shrinking |
| Emulator tests (by hand only) | `scripts/emulator-flows.sh` (own workflow, see below) | The real app on an Android emulator: the screens that need no sign-in, rotation, theme, largest text, Dutch, no crash |

Reports (test results, lint HTML) are attached to every CI run as the `reports` artifact, also
when the run fails.

Run all of it locally before pushing:
```sh
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
python3 -m unittest discover -s scripts/tests
```

### Writing unit tests
- Every logic change gets a test. Put logic in plain Kotlin classes (no Android types) and test
  them with JUnit in `app/src/test/kotlin/`, mirroring the package. See `GeneratorTest`.
- Services are faked behind their interfaces (`FakeMusic`, `FakeCatalog`, `FakePlayer` in the
  tests), so generation and queueing run without network. MusicBrainz (`mb_*`) and ListenBrainz
  (`lb_*`) parsing reads answers shaped like the documented ones from
  `app/src/test/resources/fixtures/`. `BrainzMusicTest` checks caching and name-to-ID matching.
  `ListenHistoryTest` pages through a made-up play history (first read, new plays only, resuming
  after a network error, another username).
  Tests use made-up usernames only. `BrainzHttpTest` fakes HTTP with an OkHttp
  interceptor to check the User-Agent, the token and waiting on rate limits.
- Test names describe behaviour in words: `` fun `tap stops at the maximum`() ``.
- No instrumented/UI tests (AndroidX Test, Compose UI tests). What needs a device goes in the
  emulator tests below.

## Emulator tests

Unit tests run on the JVM; some bugs only show on a real phone (a gesture on a slow frame, a
screen that loses its state when the phone turns). For those, `.github/workflows/emulator.yml`
("Emulator tests") starts an Android 14 emulator (Pixel 6). It runs **only when started**:
Actions → Emulator tests → Run workflow on a branch, or a Claude Code session starts it when a
change needs a device (see `CLAUDE.md`). A run takes 10 to 15 minutes. It installs the debug APK and runs
`scripts/emulator-flows.sh`, which taps through the app with `adb` and checks what is on screen with
`uiautomator` (`scripts/emulator_ui.py`, tested in `scripts/tests/`). It checks:

- the start screen of a fresh install ("Connect Spotify" and its explanation), "Open settings"
  opening the Spotify page, going back, and turning the phone to landscape and back;
- Settings: the list shows its five rows; on the Spotify page the setup steps fold away and open
  again; on the Playlist page the order (the "Mood curve" hint goes away with "Best match", and
  the choice is still there after restarting the app), the ReccoBeats switch, and the page staying
  open when the phone turns; Back returns to the list and then the start screen; the "API calls
  and cache" page; a Client ID that isn't 32 letters and numbers is refused, also after turning
  the phone;
- the theme: Light, System (following the phone's dark mode, switched on and off) and Dark;
- the largest font size (the start screen and Settings still work) and Dutch as the app's language;
- no crash or freeze in the log, and the app still runs at the end.

Every step keeps a screenshot (and what uiautomator saw), and the Settings flow a video. Results:
the job summary, the `emulator-results` artifact, and the branch `emulator-results/<branch>`
(README.md with every check, `shots/`, `video/`, `logcat.txt`), which can be read on GitHub without
downloading anything. These branches are overwritten on every run; delete old ones whenever you like.

**Not covered yet:** everything behind the Spotify sign-in: the generator (sliders, genres,
artists, length), the preview, the playlist screen and the notification. The emulator has no
Spotify account and the app needs the internet and Spotify to get that far. A possible later step is
a debug-only demo mode with made-up data (Planner has one: `src/debug/`, switched on by a file the
script writes); it was left out on purpose, so no app code changed. Until then those screens are
checked by hand (see "Player on the phone" below).

To add a check, put it under "App flows" in `scripts/emulator-flows.sh`. The helpers above it
(`check_tap`, `check_text`, `pref` for a DataStore value, `rotate`, `rec_start`/`rec_stop`) work for
every app; the flows add `check_gone`, `scroll_to` and `check_scroll_tap` for Settings. Add a flow
for every fix a person can see.

To run them yourself, start an emulator (Android Studio → Device Manager), then from the
repository root:

```sh
./gradlew assembleDebug
bash scripts/emulator-flows.sh
```

The emulator on GitHub's runners is slow and sometimes stalls. When a check fails, look at its
screenshot first: a screen that was still loading is a timing problem in the script (give
`check_text` more seconds), not a bug in the app.

## Manual (on the phone)

What automation can't check: how it looks and feels on a real device. For each pull request (before or after it is merged: merging only waits for green CI),
install the debug APK (see README, "Testing a pull request") and follow the steps in the pull request
description. In addition, check every now and then (always before a release). The emulator
tests' screenshots already show the theme, rotation, Dutch and the largest text of the screens
without a sign-in on an emulator; these checks are about how it looks on your own phone:

- [ ] The app starts, and the changed screen looks right.
- [ ] **Dark mode**: switch the phone's dark theme on/off. Text stays readable.
- [ ] **Rotation** (if auto-rotate is on): the screen still works and keeps its state (sliders, picked genres).
- [ ] **Language**: Settings → System → Languages → App languages → this app → Nederlands.
      All text is translated.
- [ ] **Large text**: Settings → Display → Font size at maximum. Nothing is cut off.
- [ ] **Back** gesture/button behaves as expected.
- [ ] After a release: install the release APK over the previous release. It updates without
      losing data.
- [ ] **Backup** (once the app stores settings): change a setting, Settings → search "Backup" →
      Back up now, uninstall, install the same APK again. The setting is back.

## Player on the phone (needs Spotify Premium and the Spotify app)

- [ ] **Setup:** with no keys, the start screen asks to connect. Settings → Spotify → the steps show
      the redirect URI, package name and SHA-1 with copy buttons. Connect Spotify signs in and shows
      "Signed in as …".
- [ ] **Look:** a fresh install starts dark, with the "player" wordmark and the four
      bars of the icon in the app bar. Settings › Appearance › Light switches to the light colours.
- [ ] **Settings:** the gear opens a short list (Spotify, ListenBrainz, Playlist, Appearance, API
      calls and cache), each row with an icon, on rounded tiles. Each row opens its own page with a
      large bold title and a round Back button. Turn the phone on a page: the page stays. Back
      returns to the list, Back again to the start screen.
- [ ] **Generate:** pick 2 artists and 1 genre, 250 tracks (the + and − buttons step by 50 above
      100, by 10 below). The generating screen shows the morphing shape, the wavy bar and the
      steps ticking off; with an empty cache the preview appears in a few minutes, the second time
      (same input) in seconds. Cancel goes back to the generator.
- [ ] **Preview:** swipe a track left, it disappears; Undo brings it back. Regenerate gives a
      different set.
- [ ] **Playlist:** Send to Spotify. The sheet suggests a name such as "Upbeat Indie & Jazz · 22 Nov";
      the dice and the chips offer other names; change it. Send. The notification reads "Finding tracks on Spotify: x of 250", then a new
      private playlist with your name appears in Spotify with every track at once and starts
      playing (or opens in Spotify to press play).
- [ ] **Empty name:** clear the name field. Send is greyed out until you type something.
- [ ] **A second set** makes a second playlist; the first one keeps its tracks.
- [ ] **Debug:** Settings → API calls and cache lists the calls; Spotify searches only appear as
      tracks get added.

## Reading a crash from a release build
Release builds are minified, so stack traces show short names like `a.b.c`. Download
`<app>-<version>-mapping.txt` from the matching GitHub Release and decode the trace with R8's
`retrace` (Android SDK `cmdline-tools/latest/bin/retrace`):
```sh
retrace <app>-<version>-mapping.txt stacktrace.txt
```
Or ask Claude Code to do it: give it the stack trace and the version.

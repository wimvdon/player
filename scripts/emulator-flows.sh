#!/bin/bash
# The emulator tests (docs/testing.md, "Emulator tests"): installs the debug APK on a running
# emulator and walks through the app the way a person does, keeping a screenshot of every step and
# a video. Run from the repository root with one emulator attached:
#
#   bash scripts/emulator-flows.sh [path/to/app-debug.apk] [out-dir]
#
# Results land in out-dir (default emulator-out): results.tsv, README.md, shots/*.png and *.xml
# (the screen as uiautomator sees it), video/*.mp4 and logcat.txt. Exits 1 when a check failed or
# the app crashed.
#
# The helpers at the top work for every app. The part under "App flows" is Player's own: add a flow
# for every fix a person can see.

set -u
APK=${1:-$(ls app/build/outputs/apk/debug/*.apk | head -1)}
OUT=${2:-emulator-out}
# The debug build's package: appId in app/build.gradle.kts plus ".debug".
PKG="$(sed -n 's/^val appId = "\(.*\)"$/\1/p' app/build.gradle.kts).debug"
UI="python3 scripts/emulator_ui.py"

mkdir -p "$OUT/shots" "$OUT/video"
: > "$OUT/results.tsv"
FLOW=start

log() { echo "[$(date +%H:%M:%S)] $*"; }

# result STATUS STEP DETAIL [SCREENSHOT]
result() {
  printf '%s\t%s\t%s\t%s\t%s\n' "$1" "$FLOW" "$2" "$3" "${4:-}" >> "$OUT/results.tsv"
  log "$1 [$FLOW] $2: $3"
}

dump() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui.xml" > /dev/null 2>&1
}

# shot NAME: the screen and what uiautomator sees, as shots/NAME.png and shots/NAME.xml.
shot() {
  adb exec-out screencap -p > "$OUT/shots/$1.png"
  dump
  cp "$OUT/ui.xml" "$OUT/shots/$1.xml"
}

# tap LABEL [--contains]: taps the item with this text or description; false when it isn't there.
tap() {
  dump
  local at
  at=$($UI find "$OUT/ui.xml" "$@") || return 1
  adb shell input tap $at
  sleep 1.5
}

# check_tap STEP LABEL [--contains]
check_tap() {
  local step=$1; shift
  if tap "$@"; then
    shot "$FLOW-$step"
    result OK "$step" "tapped $1" "$FLOW-$step.png"
  else
    shot "$FLOW-$step-missing"
    result FAIL "$step" "not on screen: $1" "$FLOW-$step-missing.png"
  fi
}

# check_text STEP TEXT [SECONDS]: the text is on screen, within SECONDS (default 5); says how long it took.
check_text() {
  local start=$SECONDS limit=${3:-5}
  while :; do
    dump
    if $UI find "$OUT/ui.xml" "$2" --contains > /dev/null; then
      shot "$FLOW-$1"
      result OK "$1" "shows $2 after $((SECONDS - start)) s" "$FLOW-$1.png"
      return
    fi
    [ $((SECONDS - start)) -ge "$limit" ] && break
    sleep 0.5
  done
  shot "$FLOW-$1"
  result FAIL "$1" "doesn't show $2 within $limit s" "$FLOW-$1.png"
}

# pref FILE KEY: a string the app keeps in files/datastore/FILE (a Preferences DataStore).
pref() {
  adb exec-out run-as "$PKG" cat "files/datastore/$1" > "$OUT/prefs.pb" 2> /dev/null
  $UI pref "$OUT/prefs.pb" "$2"
}

back() { adb shell input keyevent KEYCODE_BACK; sleep 1.2; }

# start_app: (re)starts the app from scratch, as tapping its icon after it was closed.
start_app() {
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACT" > /dev/null
  sleep 3
}

# rotate 0|1: portrait (0) or landscape (1).
rotate() {
  adb shell settings put system accelerometer_rotation 0
  adb shell settings put system user_rotation "$1"
  sleep 3
}

rec_start() {
  adb shell screenrecord --bit-rate 6000000 --time-limit 170 "/sdcard/$1.mp4" &
  REC_PID=$!
  sleep 1
}

rec_stop() {
  adb shell pkill -INT screenrecord
  wait "$REC_PID" 2> /dev/null
  sleep 2
  adb pull "/sdcard/$1.mp4" "$OUT/video/" > /dev/null 2>&1
}

log "Installing $APK ($PKG)"
adb shell settings put global hide_error_dialogs 1
adb shell settings put global anr_show_background 0
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
# A fixed clock in the status bar, so screenshots only differ where the app does.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter > /dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0930 > /dev/null
adb install -r -g "$APK" || { result FAIL install "adb install failed"; exit 1; }
ACT=$(adb shell cmd package resolve-activity --brief "$PKG" | tail -1 | tr -d '\r')
adb logcat -c

# ================================================================== App flows
# Player's own checks. Everything here works without signing in to Spotify: the emulator has no
# account, so the screens behind the sign-in (generator form, preview, playlist) are not covered
# yet (docs/testing.md, "Emulator tests").

# check_gone STEP TEXT [SECONDS]: the text is no longer on screen, within SECONDS (default 5).
check_gone() {
  local start=$SECONDS limit=${3:-5}
  while :; do
    dump
    if ! $UI find "$OUT/ui.xml" "$2" --contains > /dev/null; then
      shot "$FLOW-$1"
      result OK "$1" "no longer shows $2 after $((SECONDS - start)) s" "$FLOW-$1.png"
      return
    fi
    [ $((SECONDS - start)) -ge "$limit" ] && break
    sleep 0.5
  done
  shot "$FLOW-$1"
  result FAIL "$1" "still shows $2 after $limit s" "$FLOW-$1.png"
}

# scroll_to LABEL [--contains]: scrolls the list up until the item is on screen (above y = 1500).
scroll_to() {
  local i at
  for i in $(seq 1 24); do
    dump
    if at=$($UI find "$OUT/ui.xml" "$@") && [ "${at#* }" -lt 1500 ]; then
      return 0
    fi
    # Slow, short swipes: no fling, so the item stops where we can see it.
    adb shell input swipe 540 1700 540 1200 700
    sleep 1
  done
  return 1
}

# check_scroll_tap STEP LABEL [--contains]: scrolls to the item, then check_tap.
check_scroll_tap() {
  scroll_to "${@:2}"
  check_tap "$@"
}

# open_settings: from the start screen to Settings, with the top bar's gear icon.
open_settings() {
  start_app
  check_tap open-settings "Settings"
}

# open_settings_page NAME: Settings is a short list; this opens the page behind one of its rows.
open_settings_page() {
  open_settings
  check_tap open-page "$1"
}

# ------------------------------------------------------------------ start (not signed in)
# A fresh install has no Spotify key yet: the start screen asks to connect.
FLOW=start
start_app
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null
check_text opens "Connect Spotify" 30
check_text explains "Player works with your own free Spotify developer key"
# "Open settings" goes straight to the Spotify page, and Back returns to the start screen.
check_tap open-settings "Open settings"
check_text settings "Set up your Spotify app" 10
back
check_text back-on-start "Connect Spotify"
# Turning the phone keeps the screen.
rotate 1
check_text landscape "Connect Spotify"
rotate 0
check_text portrait "Connect Spotify"

# ------------------------------------------------------------------ settings
FLOW=settings
rec_start settings
# The list of pages, each row with what it opens.
open_settings
check_text list-spotify "Spotify" 10
check_text list-listenbrainz "ListenBrainz"
check_text list-playlist "Playlist"
check_text list-appearance "Appearance"
check_text list-debug "API calls and cache"
check_tap spotify-page "Spotify"
check_text title "Client ID" 10
check_text steps-open "1. Sign in to the Spotify developer dashboard"
# The steps fold away and open again.
check_tap fold "Set up your Spotify app" --contains
check_gone steps-hidden "1. Sign in to the Spotify developer dashboard"
check_tap unfold "Set up your Spotify app" --contains
check_text steps-back "1. Sign in to the Spotify developer dashboard"
# Back on the list, the Playlist page. The order: the hint belongs to "Mood curve" only, and the
# choice is remembered.
back
check_tap playlist-page "Playlist"
check_text order-curve-hint "Starts and ends calmer"
check_tap best-match "Best match"
check_gone order-hint-gone "Starts and ends calmer"
rec_stop settings
start_app
check_tap reopen "Settings"
check_tap reopen-playlist "Playlist"
check_gone order-remembered "Starts and ends calmer" 10
check_tap mood-curve "Mood curve"
check_text order-curve-back "Starts and ends calmer"
# A switch.
check_scroll_tap reccobeats-off "Tempo and energy from ReccoBeats" --contains
check_tap reccobeats-on "Tempo and energy from ReccoBeats" --contains
# Turning the phone keeps the page.
rotate 1
check_text landscape-keeps-page "Best match" 10
rotate 0
check_text portrait-keeps-page "Best match" 10
# Back to the list, then to the start screen.
back
check_text back-to-list "API calls and cache" 10
back
check_text back-to-start "Connect Spotify" 10

# ------------------------------------------------------------------ API calls and cache
FLOW=debug
open_settings
check_scroll_tap open "API calls and cache" --contains
check_text quota "Spotify calls are allowed." 10
check_text calls "Calls since the app started"
check_text cache "Cache"
back
check_text back-in-settings "Appearance" 10

# ------------------------------------------------------------------ a typed Client ID, and rotation
# A Client ID that isn't 32 letters and numbers is refused on the spot, also after turning the phone.
FLOW=client-id
open_settings_page "Spotify"
check_tap focus "Client ID"
adb shell input text "abc"
sleep 1
check_text invalid "Should be 32 letters and numbers." 10
rotate 1
check_text landscape-keeps-error "Should be 32 letters and numbers." 10
check_text landscape-still-settings "Client ID"
rotate 0
check_text portrait-keeps-error "Should be 32 letters and numbers." 10

# ------------------------------------------------------------------ light, system and dark theme
# Player starts dark whatever the phone does. "System" follows the phone's dark mode.
FLOW=theme
open_settings_page "Appearance"
check_scroll_tap light "Light"
check_text light-applied "Appearance"
check_tap system "System"
adb shell cmd uimode night no
sleep 3
check_text system-light "Appearance"
adb shell cmd uimode night yes
sleep 3
check_text system-dark "Appearance"
adb shell cmd uimode night no
sleep 2
check_tap dark "Dark"
check_text dark-applied "Appearance"

# ------------------------------------------------------------------ largest text
# Nothing may fall off the screen with the biggest font size: the buttons stay reachable.
FLOW=large-text
adb shell settings put system font_scale 2.0
start_app
check_text opens "Connect Spotify" 20
check_tap open-settings "Open settings"
check_text settings "Client ID" 10
back
check_tap open-list "Settings"
check_scroll_tap open-appearance "Appearance"
check_scroll_tap theme-light "Light"
check_tap theme-dark "Dark"
adb shell settings put system font_scale 1.0

# ------------------------------------------------------------------ Dutch
# The app's own language setting (Settings > System > Languages > App languages).
FLOW=dutch
adb shell cmd locale set-app-locales "$PKG" --locales nl-NL
start_app
check_text opens "Koppel Spotify" 20
check_text explains "Player werkt met je eigen gratis Spotify-ontwikkelaarssleutel"
check_tap open-settings "Instellingen"
check_tap open-spotify "Spotify"
check_text settings "Je Spotify-app instellen" 10
back
check_scroll_tap open-debug "API-oproepen en cache" --contains
check_text quota "Spotify-oproepen zijn toegestaan." 10
check_text calls "Oproepen sinds de start van de app"
adb shell cmd locale set-app-locales "$PKG" --locales ""

# ================================================================== End of the app flows

# ------------------------------------------------------------------ crashes
FLOW=health
adb logcat -d > "$OUT/logcat.txt"
if grep -E "FATAL EXCEPTION|ANR in $PKG" "$OUT/logcat.txt" > "$OUT/crashes.txt"; then
  result FAIL crashes "the app crashed or froze: see crashes.txt"
else
  result OK crashes "no crash or freeze in logcat"
fi
if adb shell pidof "$PKG" > /dev/null; then
  result OK running "the app still runs"
else
  result FAIL running "the app is gone"
fi

$UI report "$OUT/results.tsv" > "$OUT/README.md"
rm -f "$OUT/ui.xml" "$OUT/prefs.pb"
if grep -q "^FAIL" "$OUT/results.tsv"; then
  log "Some checks failed"
  exit 1
fi
log "All checks passed"

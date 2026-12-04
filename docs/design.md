# Design of Player

This app's own design choices. They apply to this app only (see CLAUDE.md, "Decisions stay in this repository"). Everything not covered here follows Material 3 (the material-design-3-ui skill).

**Player**: builds a set of tracks from ListenBrainz and MusicBrainz data and plays it in a Spotify
playlist. It is a playful app: Material 3 Expressive ideas (bold type, shapes that
react, a morphing loader, a wavy progress bar), dark by default like Spotify.

- **Icon:** three rounded bars lying on their side, of uneven length like a level meter (and a
  playlist's rows), close together (3.5dp apart). Gradient `#FFA23A` → `#F0243A` → `#A0105E`
  (orange, red, magenta), on the plain white background. The themed icon and the status bar icon are
  the same three bars, and the wordmark shows them as its logo (`ic_logo_bars`), bare and without a
  plate. The loading animation still starts from the nine-lobed "cookie" (`logic/Blob.kt`), which was
  the icon until 2026-11-22.
- **Theme:** Dark is the default (`ThemeMode.DARK`); System and Light stay in Settings ›
  Appearance. The window background is the dark surface, so the default start has no flash.
- **Colour:** a hand-tuned scheme around the icon's middle stop `#F0243A`, not a generated tonal
  scheme: warm near-black surfaces (`#150F0E` up to `#3A2F2C`), one vivid red as `primary`
  for what you press (`#FF5260` in dark, `#BB1B28` in light), and amber (`tertiary`, `#FFC05C`) only
  where mood is drawn (the mood line and the Mood bar).
- **Type:** Roboto Flex (bundled in `res/font`, SIL Open Font Licence in
  `assets/licenses/`) wide and black for Display and Headline Large: the question on the
  generator, the set's title, the generating title, the counters. Everything else stays Roboto,
  including app bar titles and Settings' large app bar (Headline Medium).
- **Wordmark:** the generator's app bar shows "player" in the widest, boldest Roboto Flex next to
  the icon's three bars (`Wordmark`, `BarsLogo`). This is the one app bar title that isn't Title Large: it is the brand
  on the start screen. Child pages keep the normal app bar title.
- **Expressive pieces** (`ui/common/Expressive.kt`): a thick slider with a thin upright handle
  (mood, familiarity), a number stepper with buttons that round off while pressed (length), filter
  chips that round off when selected, a large Generate FAB that squishes when pressed, a morphing
  loader and a wavy progress bar while generating, the mood line on the preview, and a spinning
  record while the playlist fills. All decorative motion stops when the phone's animations are
  off.
- **Signature element:** chart rows in the preview: a rank number, the cover (or the artist's
  first letter), title and artist, and two short bars on the right for mood (amber) and how new
  the track is (red) (`ScoreMeter`). The bars always have a text label and the row a full
  screen-reader description, so the colour never carries meaning on its own. Above the rows, a
  cover collage, the set's title and the mood line show the whole set at a glance.
- **Send:** a bottom sheet (not a dialog) with the suggested name, a dice that rolls through
  other names (`PlaylistName.alternatives`) and two of them as chips.
- **Structure:** one top-level screen (the generator, settings in its top app bar), so no
  navigation bar. Preview, Playlist, Settings and "API calls and cache" are child pages. Generate is
  the screen's one FAB. While a set is generated, the generator shows the generating screen in
  its place (with Cancel).

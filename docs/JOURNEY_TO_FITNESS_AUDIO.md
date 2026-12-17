# Journey to Fitness: audio and music licensing

All audio is bundled in the APK and played locally. Nothing is streamed and no network access is needed.

## Licence check (verified 17 Dec 2026)

Pixabay's FAQ lists "incorporation into a greater work (e.g. adding it to a book, app, game)" as
permitted use. The Pixabay Content License prohibits selling or distributing content "on a
Standalone basis", meaning without creative effort applied. Music bundled as the soundtrack of
this game is part of a larger work, not a standalone file for sale. Attribution is optional; the
game credits the artists on its start screen anyway.

Each track page was checked individually:

| # | Requested track | Result | Page | Content ID | Notes |
|---|---|---|---|---|---|
| 1 | Mobile Casual Video Game Music, Ivan_Luzan | Approved, Pixabay Content License | [link](https://pixabay.com/music/upbeat-mobile-casual-video-game-music-158301/) | Registered | Gameplay |
| 2 | Groovequake, Psychronic | Approved, Pixabay Content License | [link](https://pixabay.com/music/video-games-groovequake-267565/) | No | Gameplay. Marked "AI generated" on Pixabay |
| 3 | Robot Game, Keyframe_Audio | Approved, Pixabay Content License | [link](https://pixabay.com/music/dance-robot-game-134743/) | Registered | Gameplay |
| 4 | Music for Arcade Style Game, lucadialessandro | Approved, Pixabay Content License | [link](https://pixabay.com/music/video-games-music-for-arcade-style-game-146875/) | No | **Finish-line celebration track** |
| 5 | Upbeat Energy, Sonican | **Excluded: not found on Pixabay** | — | — | No Sonican track with this title exists, so its licence can't be verified |
| 5a | Replacement: Upbeat Music Loop No.2 - Uplifting Momentum, Sonican | Approved, Pixabay Content License | [link](https://pixabay.com/music/funk-upbeat-music-loop-no2-uplifting-momentum-507958/) | Registered | Gameplay (funk, built as a loop) |

**What "Content ID registered" means for this app:** it doesn't restrict use inside the app. It
only means a gameplay video uploaded to YouTube may receive an automatic claim. Claims like this can
be disputed by citing the Pixabay licence, or avoided by recording with music off. Groovequake and
the celebration track are not registered.

The licence lives in `app/src/main/assets/game/music/tracks.json`. A unit test fails the build if a
music file is bundled without a verified entry, or if the audio code references a network URL.

## Adding the music files

The tracks are not committed yet because they must be downloaded from Pixabay by a person (the build
environment cannot reach pixabay.com). Download the MP3 from each approved page above, put them in one
folder, then run:

```
python3 tools/game_assets/import_music.py ~/Downloads/pixabay-tracks
```

The script matches files by their Pixabay number, trims encoder padding and silence, normalises
loudness to about -16 LUFS, and writes gapless OGG loops into `assets/game/music/`. Until then the
game uses its built-in generated loops (`sounds/music.ogg` and `sounds/celebration.ogg`), so it is
always playable.

## Audio system

* **Music:** gapless looping (two chained players). Each new run moves to the next gameplay track.
  Menus play the gameplay music at a softer level, and the pause menu ducks it.
* **Finish line:** a fanfare stinger, then a 1.2 s crossfade from the gameplay track into the
  dedicated celebration track, which loops during the dance and on the results screen.
* **Volumes:** separate Music and Effects sliders, plus Sound on/off and Music on/off. They are
  saved in the game's own save file, never with fitness data.
* **Lifecycle:** everything pauses when the app goes to the background and resumes on return.
* **Effects:**
  * Healthy pickup: two alternating chimes whose pitch rises with the streak, plus streak fanfares at 3, 6 and 9.
  * Combo: a sparkle sound.
  * Unhealthy pickup: one of four playful cartoon sounds (boing, squish, honk, wobble), never the same one twice in a row.
  * Movement: separate swipe, jump and slide sounds.
  * All effects are synthesised by `tools/game_assets/sfx.py` and `build_all.py`, so they carry no third-party licence.

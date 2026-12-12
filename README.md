# Music Player

A modern, premium Android music player built with Jetpack Compose and Media3.

## Features

- Light, airy design with soft cards, a green gradient accent and a dark player deck
- Spring-based animations and micro-interactions (press feedback, sliding tab pill, bouncing heart, live equalizer, waveform scrubber)
- Library tabs: **All**, **Folders**, **Favorite**, **Recent**
- Sort by **alphabet** or **date added** (tap again to reverse)
- Instant search across title, artist and album with a live result counter
- Audio only: video files are never listed
- Background playback with a media notification and lock-screen controls (Media3 MediaSession)
- Player background takes its colours from the song's cover
- **Save as card**: turns any song into a 1080x1920 story card and saves it to the gallery (Pictures/Music Player)
- Player: swipe the cover for next/previous, double-tap to like, tap for lyrics (.lrc), queue sheet with drag-to-reorder, quick sleep timer
- Story cards with four looks (preview, save to gallery or share)
- Fast scroll handle with letter/month bubble, smart Persian/English search, bulk delete, duplicate finder
- Optional cover-coloured library background and tinted notification
- English UI, light mode only

## Download

Grab the latest APK from the [Releases](../../releases) page.

## Build

```bash
./gradlew assembleRelease
```

Requires JDK 17 and the Android SDK (compileSdk 35). Min SDK 26.

CI builds every push and pull request; pushing a tag like `v1.0.0` publishes a release with the APK attached.

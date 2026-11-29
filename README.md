# Hexarhythm

A personal Android music player built with Kotlin, Jetpack Compose, and AndroidX Media3.

## Project status

The initial Android foundation is being established. Planned milestones:

- Compose-based dark music discovery interface
- Search and catalog provider integration
- Media3 playback and queue management
- Background playback and media controls
- Crossfade where supported by the audio provider and its terms
- Local audio imports
- Cloud APK builds through GitHub Actions

## Build

The Android app is built with Gradle. A GitHub Actions workflow will build debug APKs for testing.

## Privacy and licensing

Catalog and playback integrations will use sources that permit the intended use. The app will not extract or rip audio from Spotify or other services that prohibit it.

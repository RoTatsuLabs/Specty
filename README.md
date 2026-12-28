<p align="center">
  <img src="docs/icon.svg" alt="Specty app icon" width="96" />
</p>

<h1 align="center">Specty</h1>

<p align="center">
  An open-source audio analyzer for Android, built with Material 3 Expressive.
</p>

<p align="center">
  <a href="https://github.com/RoTatsuLabs/Specty/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/RoTatsuLabs/Specty?label=release&color=3D6BFF"></a>
  <a href="https://github.com/RoTatsuLabs/Specty/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/RoTatsuLabs/Specty/total?label=downloads&color=3D6BFF"></a>
  <a href="https://github.com/RoTatsuLabs/Specty/actions/workflows/quality.yml"><img alt="Code Quality" src="https://github.com/RoTatsuLabs/Specty/actions/workflows/quality.yml/badge.svg"></a>
  <a href="LICENSE"><img alt="License: GPL v3" src="https://img.shields.io/badge/license-GPLv3-FF4F87.svg"></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white">
</p>

<p align="center">
  <a href="https://github.com/RoTatsuLabs/Specty/releases/latest"><strong>Download</strong></a>
  &nbsp;·&nbsp;
  <a href="CHANGELOG.md"><strong>Changelog</strong></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/RoTatsuLabs/Specty/issues"><strong>Report a problem</strong></a>
</p>

<p align="center">
  <a href="#about">About</a> ·
  <a href="#features">Features</a> ·
  <a href="#verdicts">Verdicts</a> ·
  <a href="#hi-res">Hi-Res</a> ·
  <a href="#install">Install</a> ·
  <a href="#faq">FAQ</a> ·
  <a href="#building-from-source">Build</a> ·
  <a href="#project-structure">Structure</a> ·
  <a href="#contributing">Contributing</a> ·
  <a href="#credits">Credits</a>
</p>

---

## About

Specty is a free, open-source audio analyzer for Android. It goes beyond file metadata and analyzes the audio itself: it examines spectral content, looks for signs of lossy sources and upsampling, measures loudness and dynamics, and draws detailed spectrograms.

Use it to check a supposedly lossless FLAC, compare two recordings or explore your music library.

## Features

- **Audio authenticity:** evidence-based verdicts on whether a lossless file shows signs of a lossy source or upsampling.
- **Spectrogram:** full-screen viewer with zoom, pan and frequency, time and level readout.
- **Measurements:** loudness, dynamic range, peaks, clipping and effective bit depth.
- **Music library:** background scanning, filtering by result and duplicate finding.
- **Comparison and export:** spectral overlays between two tracks and shareable reports.

<details>
<summary><strong>All features</strong></summary>

### Audio analysis

- Verdicts with Strong, Moderate or Limited evidence.
- Sharp cutoff and gradual high-frequency roll-off analysis.
- Upsampling checks, including repeated and interpolated samples.
- Noise-floor analysis for effective bit depth.
- Dolby Atmos identification.
- FLAC integrity and checksum checks.

### Spectrogram

- Customizable palettes and display options.
- Playback with a moving position indicator.
- Frequency spectrum analysis.
- PNG export.

### Measurements

- Integrated loudness (LUFS), peak and true peak.
- Dynamic range and clipping detection.
- Per-channel analysis and stereo statistics.
- Tempo and key detection.

### Music library

- Track, album and artist browsing.
- Search, filtering and sorting.
- Configurable library folders and excluded directories.
- Saved results to avoid repeated analysis.
- Analysis queue for multiple tracks.
- Comparison of duplicates against the best copy.

### Reports

- 9:16, 1:1 and 16:9 aspect ratios.
- Customizable sections, colors and appearance.
- Album artwork and optional captions.

### Customization

- Light, dark, system and dynamic color.
- Multiple app languages.
- Settings search and reduce motion.
- Adaptive layouts for phones, tablets and landscape.

</details>

The full list of changes is in the [changelog](CHANGELOG.md).

## Verdicts

| Verdict | What it means |
| --- | --- |
| **Lossless** | No sign of a lossy origin. |
| **Hi-Res Lossless** | No sign of a lossy origin, and the high resolution is verified. |
| **Lossy source** | Likely transcoded from a lossy source. |
| **Possibly lossy** | May come from a lossy source. |
| **Upsampled** | Likely upsampled from a lower resolution. |
| **Sharp cutoff** | A sharp high-frequency edge that nothing else ties to a lossy or upsampled origin. |
| **Roll-off** | The high frequencies fade out gradually. This describes the spectrum, not the source. |
| **Lossy format** | The file itself uses lossy compression. |
| **Dolby Atmos** | The file is identified as Dolby Atmos. |
| **Damaged** | The audio does not match its checksum. |
| **Inconclusive** | Not enough evidence for a verdict. |

## Hi-Res

Specty treats a lossless file as Hi-Res when its sample rate is above 48 kHz, following Apple's definition. The JAS Hi-Res Audio standard is stricter and asks for at least 24-bit at 96 kHz.

A high sample rate alone is not proof, so Specty assigns one of three states:

| Status | Meaning |
| --- | --- |
| **Verified** | Real content above 24 kHz without a 16-bit noise floor, or a noise floor below 16-bit. |
| **Unconfirmed** | Nothing contradicts it and nothing proves it, such as a 16-bit noise floor beside real high-frequency content. |
| **Not Hi-Res** | Upsampled from a CD-rate source, a lossy or possibly lossy source, 16-bit data (including padded 24-bit files), or a 16-bit floor with nothing above 24 kHz. |

<details>
<summary><strong>Limitations</strong></summary>

- A spectrogram does not show bit depth, and padding can become undetectable after gain changes or dithering.
- Finding no sign of a transcode does not prove where a file came from.
- Sample-level upsampling detection covers integer ratios from 44.1 and 48 kHz.
- High-quality resampling and ratios such as 44.1 to 96 kHz rely on a spectral edge at the original Nyquist frequency, which a 16-bit dither floor can hide.
- The peak-hold spectrum uses at most 1,200 frames per track, so short-lived content can be missed in long files.
- Thresholds were tuned on a synthetic corpus (`tools/hires-corpus`), not on real recordings.

</details>

Results are evidence for further inspection, not absolute proof.

## Install

1. Open the [latest release](https://github.com/RoTatsuLabs/Specty/releases/latest).
2. Download the APK that matches your device.
3. Install it on a device running Android 8.0 or newer.
4. Open Specty and select your music folders.

| APK | For |
| --- | --- |
| `arm64-v8a` | Most phones and tablets |
| `armeabi-v7a` | Older 32-bit ARM devices |
| `x86_64` | 64-bit x86 devices and emulators |
| `universal` | All three architectures, larger download |

Android may ask you to allow installs from your browser or file manager. That is normal for APKs downloaded outside the Play Store.

## FAQ

<details>
<summary><strong>Does Specty make audio files lossless?</strong></summary>

No. It analyzes existing files and does not restore lost audio information.

</details>

<details>
<summary><strong>Does a FLAC file always mean lossless audio?</strong></summary>

No. A FLAC file can contain audio converted from a lossy source or upsampled from a lower resolution.

</details>

<details>
<summary><strong>Are the results definitive?</strong></summary>

No. Some results have limited or inconclusive evidence. See the limitations under Hi-Res.

</details>

## Building from source

You need JDK 17, the Android SDK and Gradle.

Specty uses [FFmpegKitNext](https://github.com/RoTatsuLabs/ffmpeg-kit-next) from GitHub Packages, which requires a token with `read:packages` permission. Set it in your Gradle properties:

```properties
specty.user=YOUR_GITHUB_USERNAME
specty.token=YOUR_GITHUB_TOKEN
```

Or use environment variables:

```sh
export SPECTY_PACKAGES_USER="YOUR_GITHUB_USERNAME"
export SPECTY_PACKAGES_TOKEN="YOUR_GITHUB_TOKEN"
```

Then build:

```sh
gradle :core:audio:test :core:morph:test testDebugUnitTest
gradle :app:assembleDebug
gradle :app:assembleRelease
```

Without signing keys in the environment, the release APK is unsigned.

## Project structure

```plaintext
Specty/
├── app/                # Screens, navigation, library scanning and reports
├── core/
│   ├── audio/          # Audio analysis engine, plain Kotlin
│   ├── data/           # Decoding, file access and repositories
│   ├── design/         # Shared theme and components
│   ├── kit/            # Compose UI building blocks
│   └── morph/          # Shape morphing math, plain Kotlin
├── docs/               # App icon
├── tools/
│   └── hires-corpus/   # Hi-Res test corpus and evaluation
└── .github/            # CI, quality and release automation
```

## Contributing

Issues and pull requests are welcome.

1. Fork the repository and create a branch.
2. Keep each pull request focused on one change.
3. Run `gradle :core:audio:test :core:morph:test testDebugUnitTest` before opening it.
4. Use [Conventional Commits](https://www.conventionalcommits.org/) for commit messages.

## Translations

Specty is available in English, Indonesian, Simplified Chinese, Traditional Chinese, Japanese, Spanish, Brazilian Portuguese and Russian.

To improve a translation, edit the `strings.xml` files in the matching `values-*` folder of both `app/src/main/res` and `core/design/src/main/res`.

To add a language:

1. Add the `values-*` folders with translated `strings.xml` files.
2. Add the locale to `app/src/main/res/xml/locales_config.xml`.
3. Add it to `AppLanguage.Choice` in `AppLanguage.kt`, with its label string.

## Star history

<a href="https://www.star-history.com/?repos=rotatsulabs%2Fspecty&type=date&releases=&legend=bottom-right">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=rotatsulabs/specty&type=date&theme=dark&legend=bottom-right" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=rotatsulabs/specty&type=date&legend=bottom-right" />
   <img alt="Specty star history chart" src="https://api.star-history.com/chart?repos=rotatsulabs/specty&type=date&legend=bottom-right" />
 </picture>
</a>

## Credits

- [FFmpegKitNext](https://github.com/arthenica/ffmpeg-kit-next) (LGPL v3.0) decodes audio through FFmpeg. Specty uses the build from [RoTatsuLabs/ffmpeg-kit-next](https://github.com/RoTatsuLabs/ffmpeg-kit-next).
- [Mornye](https://github.com/mornyeapp/Mornye) (LGPL v3.0) is the source of the Hi-Res evidence checks that Specty ports to Kotlin.
- [Mochy Music](https://github.com/realidkroo/Mochy-Music) (GPL v3.0) is the source of the loudness, peak, stereo and silence measurements, and of the tempo and key listener with its beat network weights, ported and changed for Specty.
- [MaterialGlass](https://github.com/Rahkeen/MaterialGlass) (MIT, Copyright © 2026 Rikin Marfatia) is the source of the fluid glass shader, adapted for Specty.
- [TrueLossless](https://github.com/0n4sh0/truelossless) (MIT) was studied as a reference for spectral cutoff and bit-depth checks. Specty does not use its code.

The About page in Specty lists every bundled library with its licence.

## License

[![GNU GPLv3 Image](https://www.gnu.org/graphics/gplv3-127x51.png)](https://www.gnu.org/licenses/gpl-3.0.en.html)

All programs from the Specty project are free, open-source programs under the GPL license. You may copy, distribute and modify the software as long as you keep track of changes and dates in the source files. Any modification of the software, including code licensed under the GPL (via a compiler), must also be provided under the [GPL license](LICENSE).

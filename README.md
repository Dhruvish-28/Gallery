# Gallery

A native Android photo and video gallery app built with Kotlin and Jetpack Compose, featuring a custom Liquid Glass (`RustGlass`) UI, local MediaStore management, an in-app media editor, and creation studio tools.

## Tech Stack

- **Language & Build:** Kotlin 2.1.21, Gradle (Kotlin DSL), AGP 8.8.2, KSP, JVM 17
- **SDK Targets:** `minSdk 29` (Android 10) · `targetSdk 36` · `compileSdk 36`
- **UI & Design System:** Jetpack Compose (BOM `2025.05.01`), Material 3, custom `LiquidGlass` / `RustGlass` surfaces, squircle shapes, and spring-based motion
- **Media & Playback:** Coil 3 (`coil-compose`, `coil-video`, `coil-gif`), AndroidX Media3 (`exoplayer`, `ui`, `transformer`, `effect`), AndroidX `ExifInterface`
- **Local Storage:** Android `MediaStore` + Room (`2.7.1`) for custom albums, recent searches, and fallback favorites/trash metadata

## Key Features & How It Works

- **Timeline (`feature/timeline`):** Groups device photos and videos by date (`TimelineGrouper`) with **Grid** and **Mosaic** layout modes, fast date-pill scrollbar, and pooled inline video previews (`VideoPreviewPool`).
- **Collections (`feature/collections`):** Organizes device folders, user-created albums, favorites, and a local 30-day Trash bin (expired entries are purged on app startup).
- **Viewer & Editor (`feature/viewer`, `feature/editor`):** Fullscreen pager with pinch-to-zoom, Media3 video playback, EXIF metadata sheet, and an image editor (`EditorEngine`, `ResizeExportSheet`) for cropping, color adjustments, and resizing/exporting.
- **Studio (`feature/studio`):** Create **Collages** (`CollageEngine`), **GIFs** (`GifEncoder`), and **Slideshows** (`SlideshowExporter` powered by Media3 Transformer).
- **Search (`feature/search`):** Local search across media metadata with persisted recent queries.
- **In-App Updates (`core/update`):** Optional GitHub Releases updater (`AppUpdater`, `UpdateCheckJobService`) that checks `BuildConfig.UPDATE_REPO` daily, verifies SHA-256 checksums, and installs APKs via `PackageInstaller`.

## Project Structure

```text
app/src/main/java/com/gallery/app/
├── GalleryApp.kt              # Application setup, Coil ImageLoader (256 MB disk cache), startup prewarm
├── MainActivity.kt            # Single-activity Compose host, permissions, navigation, and shared state
├── core/
│   ├── designsystem/          # Theme, colors, LiquidGlass/RustGlass modifiers, squircle shapes
│   ├── icons/                 # Custom vector icons
│   ├── motion/                # Spring specs and reduced-motion helpers
│   ├── ui/                    # FloatingDock, TopHeader, FastScrollbar, GlassSettingsSheet, UpdateDialogs
│   └── update/                # GitHub Releases update checker, downloader, and PackageInstaller flow
├── data/
│   ├── db/                    # Room database & DAO (albums, cross-refs, favorites/trash fallback, searches)
│   ├── mediastore/            # MediaStore queries, file operations, and API 29–36 permission handling
│   └── repository/            # MediaRepository, CollectionRepository, TimelineGrouper
├── domain/model/              # MediaItem, TimelineEntry, SortSpec, navigation & access-state models
└── feature/                   # timeline, collections, studio, viewer, editor, search, previews
```

## Getting Started

### Prerequisites

- Android Studio (with Android SDK 36)
- JDK 17+ (CI uses Temurin JDK 21)

### Build & Test

```bash
# Build debug APK
./gradlew assembleDebug

# Run unit tests
./gradlew testDebugUnitTest
```

On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.

### Optional Build Properties / Environment Variables

Configured in `app/build.gradle.kts`:

| Variable / Property | Purpose | Default |
| --- | --- | --- |
| `VERSION_CODE` / `versionCode` | App version code | `1` |
| `VERSION_NAME` / `versionName` | App version name | `0.1.0` |
| `UPDATE_REPO` / `updateRepo` | GitHub `owner/repo` for in-app update checks | `"Horens025/Gallery"` |
| `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | Release APK signing | Unsigned if unset |

## CI/CD Workflow

[`.github/workflows/release.yml`](.github/workflows/release.yml) runs **manually only** (`workflow_dispatch`, via GitHub → Actions → **Build and Publish Signed Release** → **Run workflow**). Pushes and PR merges into `main` do not automatically build or publish releases. When run manually, it:

1. Decodes the signing keystore from `ANDROID_KEYSTORE_BASE64` and signing secrets.
2. Sets `VERSION_CODE` (`github.run_number`), `VERSION_NAME` (`1.0.<run_number>`), and `UPDATE_REPO` (`github.repository`).
3. Builds a minified, signed release APK (`./gradlew assembleRelease`).
4. Generates `Gallery-release.apk.sha256` and publishes both files to a GitHub Release tagged `v1.0.<run_number>`.

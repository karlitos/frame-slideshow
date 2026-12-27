# AGENTS.md

Android picture-frame fork of Slideshow. Single Gradle module (`:app`), Java only, no test
source sets or test framework.

## Build

- Requires JDK 17 (AGP 8.3.2, Gradle wrapper 8.7).
- `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
- Install debug build: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
- External launch smoke test:
  `adb shell am start -n dev.karlitos.frameslideshow/link.standen.michael.slideshow.ImageActivity --es currentPath /storage/emulated/0/Pictures`
  (or action `-a dev.karlitos.frameslideshow.action.START_SLIDESHOW`).
- `./gradlew assembleRelease` → unsigned unless signing env vars are set
  (`SIGNING_KEYSTORE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`; keystore type `pkcs12`).
- `./gradlew lint` is not a gate: `MissingTranslation` and `ExpiredTargetSdkVersion` are disabled
  and `checkReleaseBuilds` is false. No tests exist, so compile/build and manual device testing
  are the verification steps.
- CI (`.github/workflows/build.yml`) builds release on pushes to `master`, PRs, and `v*` tags;
  tags also publish a GitHub release. It invokes `gradle assembleRelease --no-daemon` (not `./gradlew`).

## Constraints that are intentional — check before changing

- `applicationId` is `dev.karlitos.frameslideshow` (installs alongside the original app), but the
  Java namespace/package stays `link.standen.michael.slideshow`. Do not rename the package.
- `targetSdk` is pinned at 27 and `minSdk` at 19. Raising `targetSdk` changes storage/file-URI
  behavior; dependencies are held at the last versions supporting minSdk 19 (Glide 3.8.0,
  appcompat 1.6.1, ckchangelog 1.2.2). Jetifier must stay enabled for Glide 3/ckchangelog.
- UI still uses framework `android.preference` APIs (`PreferenceActivity`/`PreferenceFragment`),
  not AndroidX preference, even though the app extends AppCompat. Keep that pattern.
- Glide is v3 (`com.bumptech.glide` 3.x API), not v4; its `StringLoader` supports `content://`
  strings, so SAF URIs can be passed to Glide via `FileItem.getPath()`.
- SAF requires API 21+ (`DocumentsContract`, `ACTION_OPEN_DOCUMENT_TREE`); the feature is gated by
  `SafDocumentHelper.isSupported()` while `minSdk` remains 19.
- No new Gradle dependencies were added for SAF: it uses framework `DocumentsContract` /
  `ContentResolver` (and `androidx.exifinterface` stream constructors).

## Architecture

- `MainActivity`: folder browser for both local files and SAF trees; `BaseActivity`: shared menu,
  preferences access, changelog, `getRootLocation()`.
  - Menu is generated dynamically in `onPrepareOptionsMenu`:
    - always `SAF: add network storage` (opens `ACTION_OPEN_DOCUMENT_TREE`, persists permission,
      opens the selected tree root);
    - for every persisted read URI permission: `SAF CD <root>` opens that tree root and
      `SAF RM <root>` releases that permission (`releasePersistableUriPermission`).
  - Back at a SAF tree root returns to the local root; outside SAF it keeps the existing local
    parent-directory navigation.
  - SAF toolbar title is `SAF:<display/path>`; long-press on the title copies the current
    document URI (`content://.../tree/<treeId>/document/<docId>`) to the clipboard.
- `ImageActivity`: fullscreen slideshow, launched with extras `currentPath`, `imagePath`
  (nullable; null means recursive slideshow), and `autoStart`. It is exported and handles the
  custom action `dev.karlitos.frameslideshow.action.START_SLIDESHOW` for external launches; if
  `currentPath` is absent it keeps the default local root. Preferences are copied into static
  fields in `loadPreferences()`; slide timing is driven by `Handler`/`queueSlide()`, including
  preloading the next image. Callbacks (`ImageStrategyCallback`) must call `queueSlide(...)`,
  `clearLoadingSnackbar()`, and `updateImageDetails(...)` or progression breaks.
- Image loading is behind `ImageStrategy` with two implementations: `GlideImageStrategy` (default)
  and `CustomImageStrategy` (fallback). Both handle local paths and SAF `content://` URIs
  (`CustomImageStrategy` uses `ContentResolver` streams and EXIF from `InputStream`). Behavior
  changes to loading/rotation/EXIF/lifecycle need to work in both; `CustomImageStrategy` does not
  support preloading.
- `FileItemHelper`: file listing/sorting, recursive scan, hidden-file filtering, and image MIME
  detection. `FileItem` stores either a local path or a SAF document URI (`setUri` / `getUri`;
  `path` holds the URI string for SAF). For SAF, listing/metadata/existence/deletion go through
  the framework-based `util/SafDocumentHelper`.
- `util/SafDocumentHelper`: SAF tree listing (`DocumentsContract` child queries), document
  metadata (`size`, `lastModified`, MIME/name), existence checks, tree-root URI conversion,
  `deleteDocument`, and API-21 gating. Do not pass SAF URIs to `java.io.File` or
  `BitmapFactory.decodeFile`; use `ContentResolver` streams instead.

## Storage, permissions, and SAF gotchas

- Local storage still uses `java.io.File` and runtime `READ/WRITE_EXTERNAL_STORAGE` checks.
  `FileProvider` is used only for sharing local files; SAF files are shared directly as
  `content://` URIs with `FLAG_GRANT_READ_URI_PERMISSION` / `ClipData`.
- SAF permissions are persisted system grants (`takePersistableUriPermission`); valid authorizations
  are discovered from `getPersistedUriPermissions()` (read permission), not from a custom prefs list.
  The picker requests read/write, but network providers may grant read-only access; SAF deletion
  uses `DocumentsContract.deleteDocument` and shows `image_not_deleted` on failure.
- SAF mode is identified by `currentPath` starting with `content://`; local code paths still expect
  POSIX paths. Do not assume `FileItem.getName()`/`getPath()` is a filesystem path in SAF mode.
- SAF tree roots have no reliable directory `lastModified()`; `show_new_pictures` is intentionally
  skipped for SAF (`rememberFolderState()` / `checkForNewPictures()` return early).

## Frame-specific features and gotchas

- New preferences live in `res/xml/preferences.xml` under category "Picture frame"; keys are read
  in `ImageActivity.loadPreferences()`. The persisted input lock uses key `input_locked` directly
  in default SharedPreferences and is not declared in `preferences.xml`.
- `resume_after_standby`: in `onPause()`, intentionally do **not** call `show()` when resuming —
  the fullscreen UI must stay hidden so controls do not flash on wake-up. `onResume()` restarts the
  timer and reapplies immersive flags directly.
- `show_new_pictures`: each slide compares watched folders' `lastModified()`; on change it rescans
  on a single background executor and merges new images next to the current position (before it in
  reverse order), adjusting `firstImagePosition`. Any new scan path must keep `rememberFolderState()`
  and `fileList`/position invariants consistent. This watcher is local-only; SAF mode skips it.
- `res/xml/changelog_master.xml` drives the in-app changelog. When changing the app version, update
  `versionCode`/`versionName` in `app/build.gradle` and add a matching changelog release.
- New UI strings go in `res/values/strings.xml` (English source); translation dirs `values-*` are
  numerous and missing translations are intentionally not lint failures. Preserve format
  placeholders when touching existing strings.
- Do not commit `app/build/`, `.gradle/`, `local.properties`, or signing keystores.

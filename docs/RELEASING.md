# Releasing

## Versions

Glacier uses `MAJOR.MINOR.PATCH` for stable releases and
`MAJOR.MINOR.PATCH-beta.N` for betas. No other pre-release forms exist.

- **Patch releases** (`0.1.1`, `0.1.2`) are the normal case: fixes and small
  improvements go out directly as stable releases, without a beta.
- **Minor releases** (`0.2.0`) bring new features. Only before one of them,
  and only when something larger should run on real devices first, are there
  one or two betas (`0.2.0-beta.1`).
- The Beta update channel therefore stays empty most of the time; it offers
  every stable release as well.

Android's `versionCode` is derived from the version so that it always
increases, including from a beta to its stable release:

```
versionCode = major * 1_000_000 + minor * 10_000 + patch * 100 + (N for beta.N, 99 for stable)
```

| Version | versionCode |
|---|---|
| `1.4.0-beta.1` | 1040001 |
| `1.4.0-beta.2` | 1040002 |
| `1.4.0` | 1040099 |

Limits: `minor` and `patch` ≤ 99, `N` between 1 and 98. The rule exists twice,
in `app/build.gradle.kts` and in `core/updater` (`AppVersion`); keep them identical.

## How the app updates itself

1. On every start the app reads
   `https://api.github.com/repos/Glacier-Jellyfin/glacier-androidtv/releases`
   (Settings › System can switch this off and check by hand). The last result
   stands in while the check runs and when it fails (offline start).
2. It picks the newest release its channel allows: Stable ignores
   pre-releases, Beta considers all. A release is skipped when its tag does not
   parse, when the pre-release flag disagrees with the tag, or when the APK
   asset is missing. Downgrades never happen: after switching from Beta back
   to Stable, the app waits for the next stable release.
3. The update dialog on the home screen shows the release notes, once per
   version; Settings › System shows them too. Only after the user confirms is
   the APK downloaded.
4. Before installing, the app checks the SHA-256 digest reported by GitHub
   (a release without one is refused), the package name and the
   `versionCode`. Android itself rejects APKs signed with a different key.
5. The system package installer performs the installation. Android asks once
   for permission to install apps from Glacier, and ends Glacier while it
   replaces it. Only Android 9 lets Glacier open itself again afterwards;
   newer versions block that, so the texts say Glacier closes.

### Testing the updater locally

Debug builds can read their releases from a local copy instead of GitHub,
also from a `file://` address inside the app's own storage:

```sh
# 1. The "new" version: note its SHA-256 and size for the feed.
./gradlew :app:assembleDebug -Pglacier.version=0.1.0-beta.2
cp app/build/outputs/apk/debug/app-debug.apk glacier-androidtv-0.1.0-beta.2.apk

# 2. The installed version, reading the local feed.
pkg=io.github.glacier_jellyfin.androidtv.debug
./gradlew :app:assembleDebug "-Pglacier.updateFeed=file:///data/user/0/$pkg/files/updtest/releases.json"
adb install -r app/build/outputs/apk/debug/app-debug.apk

# 3. Feed and APK into the app's storage.
adb push releases.json glacier-androidtv-0.1.0-beta.2.apk /data/local/tmp/
adb shell "run-as $pkg mkdir -p files/updtest && run-as $pkg cp /data/local/tmp/releases.json /data/local/tmp/glacier-androidtv-0.1.0-beta.2.apk files/updtest/"
```

`releases.json` has the shape of the GitHub API response: `tag_name`,
`prerelease`, `published_at`, `body` and `assets` with `name`,
`browser_download_url` (here a `file://` address in `files/updtest/`),
`size` and `digest` (`sha256:<hex>`). The app checks again at every start.

## Publishing a release (maintainer only)

1. Move the `[Unreleased]` entries in `CHANGELOG.md`, `CHANGELOG.de.md`,
   `CHANGELOG.es.md` (and `CHANGELOG.fr.md`, `CHANGELOG.nl.md`,
   `CHANGELOG.pt-BR.md`, `CHANGELOG.pt-PT.md`, `CHANGELOG.it.md`, `CHANGELOG.pl.md`,
   `CHANGELOG.zh-CN.md`, `CHANGELOG.hu.md` and `CHANGELOG.ro.md`) into a new section
   `## [0.1.1] - 2026-10-03` in all of them. The English section becomes the release notes and the text
   of the in-app update dialog (`scripts/release/release-notes.sh` extracts it). The
   translations follow in collapsed `<details lang="de">`,
   `<details lang="es">` (and so on) blocks, which the app shows when its
   language is that one. Portuguese has two, `<details lang="pt-BR">` and
   `<details lang="pt-PT">`. For another Portuguese region, or when one of
   them is missing, the app shows the Brazilian one. Chinese has one,
   `<details lang="zh-CN">`. The app shows it for every Simplified Chinese tag
   (`zh-CN`, `zh-Hans-CN`, `zh-Hans-SG`). Traditional Chinese (`zh-TW`, `zh-HK`,
   `zh-Hant`) gets the English notes, as the interface does.
   App versions before 0.6.3 ignore those blocks.
   For a stable version, also write the short store notes (at most 500
   characters each) to
   `fastlane/metadata/android/{en-US,de-DE,es-ES,fr-FR,hu-HU,it-IT,nl-NL,pl-PL,pt-BR,pt-PT,ro,zh-CN}/changelogs/<versionCode>.txt`,
   for example `60399.txt` for 0.6.3. `store-notes.sh` fails if one of them,
   `pt-PT` and `zh-CN` included, is missing.
2. Commit, then tag and push: `git tag v0.1.1 && git push origin main v0.1.1`.
3. The `Release` workflow builds the signed APK `glacier-androidtv.apk` and
   publishes the GitHub release; tags containing `-beta.` become
   pre-releases. The file name never changes, so
   `releases/latest/download/glacier-androidtv.apk` always points to the
   newest stable version (website and Downloader code use it). Releases up
   to 0.2.1 carry the old versioned name (0.2.1 has both), which the updater
   still accepts.

   The workflow uses no caches (Gradle and FFmpeg are built from scratch, so
   a release takes longer than a CI run) and attaches a build provenance
   attestation to the APK (see `SECURITY.md`).

### Refreshing the place names data

The place names come from a fixed GeoNames snapshot, with names in English,
German, Spanish, French, Italian, Dutch, Portuguese, Polish, Hungarian, Romanian
and Chinese (pack format v3). They
are built and released in their own repository,
[glacier-geodata](https://github.com/Glacier-Jellyfin/glacier-geodata), so the
data releases do not appear among the app's releases. The format is specified
in `docs/FORMAT.md` there.

The bundled pack `places-15000.bin.gz` holds all eleven languages. Every other
level (5000, 1000, 500, all) exists once per language, as
`places-<level>-<language>.bin.gz`, so a device downloads only the pack of its
UI language. A release holds 45 packs and `manifest.json` (format version 3).
The app reads pack format v3, v2 (seven languages) and v1 (three languages).
Chinese names are Simplified, so a device set to Traditional Chinese gets the
English pack and the GeoNames names. The pinned table has either one
multilingual entry per level (releases made before this layout) or one entry
per level and language (what `pin-release.py` writes now, and the only layout
it accepts, with the eleven languages of format v3). The app handles both. The
release pinned today is still geodata-2026-11 with seven languages (29 packs,
format v2), so Polish, Hungarian, Romanian and Chinese devices download the
English packs until the first v3 release is pinned. The app never updates it on its own. Refresh it about once a year, before a minor release.
GeoNames changes daily, so the app pins exactly what the `Geodata` workflow of
glacier-geodata published. Never pin a local build.

The environment `geodata` and the other settings of that repository are listed
in its `SETUP.md`.

1. In glacier-geodata open Actions › Geodata › Run workflow on `main`. Leave the
   tag empty for `geodata-<YYYY-MM>`, or give `geodata-YYYY-MM.2` for a second
   one in the same month. Approve the run in the environment `geodata`. The job
   downloads GeoNames, builds the packs, checks that the folder holds exactly
   the 29 packs and `manifest.json`, attests them all, and creates the release.
   The release is never Latest and no pre-release. The job fails if the tag
   exists already.
2. Pin it here, locally:
   `python3 -I scripts/geodata/pin-release.py <tag>`. The script reads the
   release from Glacier-Jellyfin/glacier-geodata (`--repo` changes that),
   verifies the attestation of `manifest.json` and `places-15000.bin.gz` with
   `gh` (signer workflow `Glacier-Jellyfin/glacier-geodata/.github/workflows/geodata.yml`),
   checks the manifest (all 29 files, sizes against the release assets) and the
   bundled pack, then updates `GeoPacks.kt` (`BASE_URL`, one entry per level and
   language, checksums from the attested manifest) and the bundled asset
   `app/src/main/assets/geodata/places-15000.pack`.
3. Run `./gradlew :core:data:testDebugUnitTest`. Commit both files together
   (for example `chore(geodata): pin geodata-2026-12`) and ship them with the
   next app release.

After the app update every device sees the changed checksum. The chosen finer
pack of the UI language is fetched again. The bundled pack is unpacked again.
The old file is deleted. Add a changelog line only when the data changed noticeably.

App versions up to the first one that pins glacier-geodata download from the
release `geodata-2026-11` of this repository. Keep that release as long as such
versions are in use. Do not delete it earlier.

#### Local build (development only)

To try the format or the app with fresh packs, build them by hand in a clone of
glacier-geodata. The first run downloads the GeoNames files into the cache
folder:
`python3 -I scripts/build-places.py --work ~/.cache/glacier-geodata --out build/geodata`.
It writes the 45 packs and `manifest.json` to `build/geodata` (`--levels` limits
it to some levels, all their languages). The output differs from every release,
because GeoNames changes daily. Never pin or commit a local build. To use one
in the app anyway, copy `places-15000.bin.gz` to
`app/src/main/assets/geodata/places-15000.pack` and keep the change out of commits.

### Raising the minimum server version

When a release needs a newer Jellyfin version (see
[ARCHITECTURE.md](ARCHITECTURE.md#server-compatibility)), change it in all of
these places and say in both changelogs that servers have to be updated:

- `MinimumServerVersion` in `core/jellyfin` `ServerInfo.kt`, and
  `ServerInfoTest.kt`
- `setup_unsupported_body` in `app/src/main/res/values{,-de,-es,-fr,-hu,-it,-nl,-pl,-pt,-pt-rPT,-ro,-zh-rCN}/strings.xml`
- `README.md` (requirements table) and `docs/ARCHITECTURE.md`
- `fastlane/metadata/android/{en-US,de-DE,es-ES,fr-FR,hu-HU,it-IT,nl-NL,pl-PL,pt-BR,pt-PT,ro,zh-CN}/full_description.txt`

### Signing key

The release keystore (`keytool -genkeypair -keystore glacier-release.jks
-alias glacier -keyalg RSA -keysize 4096 -validity 36500`) never enters the
repository. Keep it with a backup: **if the key is lost, installed apps can no
longer be updated** and every user has to uninstall and reinstall.

The workflow reads it from these repository secrets:

| Secret | Value |
|---|---|
| `GLACIER_KEYSTORE_BASE64` | `base64 -w0 glacier-release.jks` |
| `GLACIER_KEYSTORE_PASSWORD` | Keystore password |
| `GLACIER_KEY_ALIAS` | `glacier` |
| `GLACIER_KEY_PASSWORD` | Key password |

## Store versions

Glacier is also published in the Amazon Appstore and on Google Play. The
store versions come from their own build types, `amazon` (APK) and `play`
(app bundle). They are release builds with these differences:

- No self-updater: the store installs new versions. `BuildConfig.STORE` names
  the store, and `UpdaterConfig.selfUpdate` is off, so Glacier never asks
  GitHub. `src/store/AndroidManifest.xml` removes the permission to install
  apps.
- Instead of the update dialog, "What's new" shows the changes once after the
  store installed a newer version. The notes come from `CHANGELOG.md`, which
  the build copies into the app (`core/updater` `WhatsNew`).
- Settings › System shows the store with a button to its page, and the
  switch for "What's new".

Only stable tags build the store versions. The `Release` workflow leaves them
as the workflow artifact `store-builds` (kept for 30 days), never as release
assets: a store build installed by hand would never update.

### Uploading to the stores

After the GitHub release the workflow `stores.yml` waits for approval in the
GitHub environment `stores` (Actions › the run › Review deployments). Then it
uploads the bundle to Google Play and submits the APK to the Amazon Appstore
for review. The store notes come from
`fastlane/metadata/android/<language>/changelogs/<versionCode>.txt`
(`scripts/release/store-notes.sh`). The workflow checks them before it builds
anything, so a missing or too long one stops the release early. If one store
fails, the other is still tried. The Amazon upload only covers languages with
a folder in `fastlane/metadata/amazon`. There is none for `pt-PT`, `zh-CN`,
`hu-HU` and `ro`, so Amazon shows Brazilian Portuguese only and has no listing
in those languages. Of the newer languages only `pl-PL` has a folder.

Rerunning the failed job takes the files of the tag again. When the cause was
in the metadata (a listing text, a keyword), fix it on `main` and start
Actions › Stores › Run workflow on `main` instead: it takes the store builds
of the Release run given by its ID (the number in the run's URL) and the
metadata of `main`. Leave "Upload the app bundle" off when Google Play already
has the bundle of that version, since it takes each version code only once.
Amazon reuses the edit that is still open.

The environment holds the secrets and variables:

| Name | Kind | Value |
|---|---|---|
| `PLAY_SERVICE_ACCOUNT_JSON` | Secret | JSON key of a Google Cloud service account that may release Glacier and edit its store presence in the Play Console |
| `AMAZON_CLIENT_ID`, `AMAZON_CLIENT_SECRET` | Secret | Security profile linked to the App Submission API |
| `AMAZON_APP_ID` | Variable | App ID from the Amazon Developer Console (`amzn1.devportal.mobileapp.…`) |
| `PLAY_TRACK` | Variable | Google Play track, `alpha` (closed testing) if unset, later `production` |
| `PLAY_STATUS` | Variable | `completed` if unset. `draft` as long as the app was never published, which Google Play requires |

- Google Play: the upload uses the Play Developer API
  (`r0adkll/upload-google-play`) and sends the R8 mapping along for readable
  crash reports.
- Amazon: `scripts/release/amazon-submit.sh` first checks that every keyword is a
  single word, which Amazon requires. Then it opens an edit (or takes the one
  already open), replaces the APK, updates each listing (see below) and commits the
  edit, which starts Amazon's review. While a version is still in review,
  Amazon opens no new edit and the step fails with Amazon's message.
  Transient errors (500, 503, connection drops) are retried a few times
  before the step fails.

Google Play signs with the same key as the GitHub release (the existing
release key was handed over as the app signing key), so both versions can
update each other.

### Store listings

Texts and graphics of the listings live in `fastlane/metadata/`. After the
bundle, the workflow `stores.yml` updates the Google Play listing of each language
from `fastlane/metadata/android` (`scripts/release/play-listing.sh`, fastlane
supply): title, descriptions, video, feature graphic, icon, TV banner and TV
screenshots. The TV screenshots also go in as phone screenshots, which Google
Play requires even for a TV app. Only images Google Play does not have yet are uploaded, and
screenshots no longer in the folder are removed there. Changes in the Play
Console are overwritten with the next release, so change the files instead.

The Amazon submission fills each listing from the same files, with
`fastlane/metadata/amazon` for what only Amazon has (feature bullets,
keywords, small icon, Fire TV background) and the website's promo film
(`website/assets/promo/glacier-promo[-de].mp4`) as video. The Fire TV icon is
the TV banner, the promo image the feature graphic. Amazon has no checksums
to compare, so every submission replaces all images. Changes in the Amazon
Developer Console are overwritten as well. The video is the exception: Amazon's
gateway refuses video uploads through the API, so the step only warns. Add the
promo film once by hand in the Developer Console. A video that is already there
is kept.

- Screenshots (1920×1080, one set per language in
  `fastlane/metadata/android/{en-US,de-DE,es-ES}/images/tvScreenshots/`) come
  from the takes of the promo film: `scripts/media/make-promo-video.py --takes
  DIR --only store`. They show the same moments as the website's section
  pictures. A language without its own images shows the English ones in both
  stores.
- Promo video: Google Play only takes a YouTube link. Upload the 1080p master
  `build/promo/film/glacier-promo[-de|-es].mp4` (made by
  `scripts/media/promo/film.py`) to YouTube (public or unlisted, ads off,
  with "Music: generated with ACE-Step 1.5 (MIT license)" in the description)
  and put the link into `fastlane/metadata/android/<language>/video.txt`.

### Trying a store version locally

A debug build plays a store version with `-Pglacier.store=amazon` or
`-Pglacier.store=play`. To see "What's new", start an older version once,
then install a newer one over it:

```sh
./gradlew :app:assembleDebug -Pglacier.version=0.6.1 -Pglacier.store=amazon
adb install -r app/build/outputs/apk/debug/app-debug.apk   # start it once
./gradlew :app:assembleDebug -Pglacier.version=0.6.2 -Pglacier.store=amazon
adb install -r app/build/outputs/apk/debug/app-debug.apk   # "What's new" for 0.6.2
```

The version of the last start sits in `shared_prefs/whats_new.xml`
(`last_version`). It only moves on once the dialog was shown.

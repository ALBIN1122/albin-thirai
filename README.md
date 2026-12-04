# Albin Thirai

Tamil films for Android phones and Android TV (one APK, Android 8.0+).

- **Watch free:** full Tamil films from the official YouTube channels of studios, TV networks and licensed distributors, played inside the app through YouTube's official embedded player. New uploads are picked up automatically twice a day.
- **Classics:** a curated catalogue of landmark Tamil films with watchlist, seen list and ratings.
- **Updates:** on launch the app checks this repository's latest GitHub release and offers to install a newer version.

## Publishing an update

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Put the signing key at `keystore/albin-thirai.jks` (it is never committed).
3. Run `scripts/publish-update.sh "What's new"`. It builds the APK into `updates/` and writes `updates/update.json`.
4. Commit, tag `v<versionName>`, and push the commit and the tag.

Each time the app opens it reads `updates/update.json` from this repository and, when the version there is newer, shows an **Update available** popup that downloads and installs it.

Every update must be signed with the same key, or Android refuses to install it over the existing app.

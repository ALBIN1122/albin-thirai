# Albin Thirai

Tamil films for Android phones and Android TV (one APK, Android 8.0+).

- **Watch free:** full Tamil films from the official YouTube channels of studios, TV networks and licensed distributors, played inside the app through YouTube's official embedded player. New uploads are picked up automatically twice a day.
- **Classics:** a curated catalogue of landmark Tamil films with watchlist, seen list and ratings.
- **Updates:** on launch the app checks this repository's latest GitHub release and offers to install a newer version.

## Publishing an update

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Put the signing key in `keystore/`: `albin-thirai-release.jks` and `keystore.properties` (never committed).
3. Run `scripts/publish-update.sh "What's new"`. It builds the APK into `updates/` and writes `updates/update.json`.
4. Commit and push to `main`.

Each time the app opens it reads `updates/update.json` from this repository and, when the version there is newer, shows an **Update available** popup. Update now opens the APK link in the browser; Android's own installer does the rest, so the app needs no permission to install apps.

Every update must be signed with the same key, or Android refuses to install it over the existing app.

# Albin Thirai

Tamil films for Android phones and Android TV (one APK, Android 8.0+).

- **Watch free:** full Tamil films from the official YouTube channels of studios, TV networks and licensed distributors, played inside the app through YouTube's official embedded player. New uploads are picked up automatically twice a day.
- **Classics:** a curated catalogue of landmark Tamil films with watchlist, seen list and ratings.
- **Updates:** on launch the app checks this repository's latest GitHub release and offers to install a newer version.

## Publishing an update

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Build: `./gradlew assembleRelease` (needs `keystore/albin-thirai.jks`, kept outside this repository).
3. Create a GitHub release tagged `v<versionName>` (for example `v1.6`), write the changes in its description, and attach the APK.

Every release must be signed with the same key, or Android refuses to install it over the existing app.

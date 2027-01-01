# GemS Demo

Android app that shows the GemS demo page with real Roblox user search.
Balances and sending are pretend. No real Robux are sent.

## Build on GitHub
1. Upload this zip to the top level of a new repository (no need to extract).
2. Create `.github/workflows/build.yml` and paste in the workflow code.
3. Open **Actions**, wait for the green check, download **GemS-apk**.
4. Unzip it and install `GemS.apk`.

## Files
- `app/src/main/java/.../MainActivity.kt` - the app and user search
- `app/src/main/assets/index.html` - the page
- `app/src/main/res/` - app name, theme, colors, icon
- `settings.gradle.kts`, `build.gradle.kts` - build settings

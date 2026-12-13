# Extra Dim

Quick Settings tile + app that dims the screen below the normal minimum brightness.

## Get the APK (no Android Studio needed)
1. Create a new GitHub repo and upload everything in this folder (keep the .github folder).
2. Open the repo's Actions tab -> "Build APK" -> Run workflow (it also runs on every push).
3. When it finishes, download the `ExtraDim-debug-apk` artifact, unzip, install app-debug.apk.

## Or build locally
Open this folder in Android Studio and press Run, or run `gradle assembleDebug`.
The APK ends up in app/build/outputs/apk/debug/.

## First run
Open the app and do ONE of:
- A) `adb shell pm grant com.example.extradim android.permission.WRITE_SECURE_SETTINGS`
  (Xiaomi: enable "USB debugging (Security settings)" in Developer options first).
  This drives Android's built-in Extra dim, covering the whole screen.
- B) Grant "Display over other apps". Uses an overlay instead.
Then tap "Add Quick Settings tile".

Tip on Xiaomi: set the app's Battery saver to "No restrictions" and enable Autostart so overlay mode isn't killed.

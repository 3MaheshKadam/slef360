# Sign and install a release

Release builds are signed with a private key that only you have. Do this for every new version.

You get a zip with the unsigned app and `sign.ps1`. You need Windows, the `platform-tools` folder with adb,
and the phone connected with USB debugging on ([how](S24-CHECKLIST.md#install)).

1. Extract the zip into the `platform-tools` folder.
2. Open the extracted folder, type `powershell` in the address bar and press Enter.
3. Only for the first signed version, save a copy of the app's data:

   ```
   cmd /c "..\adb exec-out run-as dev.focusforge.app tar -cf - . > data-before.tar"
   ```

4. Sign the app. The first run downloads Java and creates your key.

   ```
   powershell -ExecutionPolicy Bypass -File .\sign.ps1
   ```

5. Install it:

   ```
   ..\adb install -r focusforge-0.12.0.apk
   ```

If adb says `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, **do not uninstall the app**. That would delete your
data. Nothing has changed on the phone, so stop and find out which key was used.

## Your key

It is in `FocusForge-key` in your user folder.

- Copy that folder to a USB stick or private drive, and keep the password in another place.
- Never put it in this repository, a chat or a shared folder. Whoever has both can make an app that
  replaces yours.
- Without the key or its password, no new version can update the app. You would have to uninstall it and
  lose the data on the phone.

## How the data survives the new key

Test builds up to 0.10.0 used a shared test key. Android normally refuses an update with another key.
`sign.ps1` adds a [proof of rotation](https://source.android.com/docs/security/features/apksigning/v3), in
which the test key vouches for yours. The test key is trusted only to keep the installed data. It can't
replace your signed app.

## Make the zip

Run `./gradlew :app:assembleRelease` in `android/`. Put these in the zip: `app-release-unsigned.apk` renamed to
`focusforge-<version>-unsigned.apk`, `release/sign.ps1`, `android/app/debug.keystore`, and `lib/apksigner.jar`
from the Android build tools (35 or newer).

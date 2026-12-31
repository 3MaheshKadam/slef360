# Sign and install a release

Release builds are signed with a private key that only the owner has. Do this for every new version.

You need Windows with Java 17 or later, adb, the key in `FocusForge-key` in your user folder, and the phone
connected with USB debugging on ([how](S24-CHECKLIST.md#install)).

Extract the zip, open cmd in the extracted folder and run these two commands. The first asks for the
password of the key.

```
java -jar apksigner.jar sign --v4-signing-enabled false --ks "%USERPROFILE%\FocusForge-key\focusforge.keystore" --out focusforge.apk unsigned.apk
adb install -r focusforge.apk
```

If adb says `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, **do not uninstall the app**. That would delete its data.
Nothing has changed on the phone, so stop and find out which key was used.

## The key

- Copy the `FocusForge-key` folder to a USB stick or private drive, and keep the password in another place.
- Never put it in this repository, a chat or a shared folder. Whoever has both can make an app that
  replaces yours.
- Without the key or its password, no new version can update the app. You would have to uninstall it and
  lose the data on the phone.

To create one, once:

```
mkdir "%USERPROFILE%\FocusForge-key"
keytool -genkeypair -keystore "%USERPROFILE%\FocusForge-key\focusforge.keystore" -storetype PKCS12 -alias focusforge -keyalg RSA -keysize 4096 -validity 18250 -dname CN=FocusForge
```

Test builds up to 0.10.0 used a shared test key. A build signed with your key can't update those.

## Make the zip

Run `./gradlew :app:assembleRelease` in `android/`. Put `app-release-unsigned.apk`, renamed to `unsigned.apk`, in
the zip together with `lib/apksigner.jar` from the Android build tools.

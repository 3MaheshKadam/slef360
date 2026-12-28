# FocusForge

A personal Android app that protects study time, with an optional web dashboard.

| Folder | What it holds |
|---|---|
| `android/core` | The rules: timer, what is blocked, counting attempts, screen time. Plain Kotlin, no phone needed to test. |
| `android/app` | The app: screens, storage, and the service that covers blocked apps. |
| `web/` | Next.js and PostgreSQL. Only a health check and the database schema so far. |
| `contracts/` | The API that both sides follow. |
| `docs/` | [Tasks](docs/TASKS.md), [progress](docs/PROGRESS.md) and the [S24 test checklist](docs/S24-CHECKLIST.md). |

## Build the app

Open `android/` in a current Android Studio and press Run, or use JDK 17 or later and the Android SDK:

```bash
cd android
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
```

See [web/README.md](web/README.md) for the web part.

## How blocking works

1. Starting a session saves one row with its end time and the apps you chose.
2. Android tells the accessibility service the name of each app that comes to the front.
3. If that app is on the list and time is left, the service opens the blocking screen over it.
4. In Discipline Mode it also checks daily limits, and whether Reels or Shorts is open.
5. The end time is checked on every decision, so access returns on time even if an alarm is late.

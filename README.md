# FocusForge

A personal Android app that protects study time, with an optional web dashboard.

| Choose a mode | Study | Plan the day | See the results |
|---|---|---|---|
| <img src="docs/screenshots/focus.png" width="200" alt="Focus tab with 45 minutes and Strict chosen"> | <img src="docs/screenshots/session.png" width="200" alt="Running Strict session with a countdown"> | <img src="docs/screenshots/routines.png" width="200" alt="Routines on a timeline of the day"> | <img src="docs/screenshots/progress.png" width="200" alt="Progress tab with the week's productive time split by kind"> |

<img src="docs/screenshots/dashboard.png" width="640" alt="Web dashboard with the week's productive time, the last 14 days and the last 6 months">

The screenshots use sample data.

| Folder | What it holds |
|---|---|
| `android/core` | The rules: timer, what is blocked, counting attempts, screen time. Plain Kotlin, no phone needed to test. |
| `android/app` | The app: screens, storage, and the service that covers blocked apps. |
| `web/` | The dashboard: Next.js, PostgreSQL and Google sign-in. |
| `contracts/` | The API that both sides follow. |
| `docs/` | [Tasks](docs/TASKS.md), [progress](docs/PROGRESS.md) the [S24 test checklist](docs/S24-CHECKLIST.md) and [how to sign a release](docs/RELEASE.md). |

## Build the app

Open `android/` in a current Android Studio and press Run, or use JDK 17 or later and the Android SDK:

```bash
cd android
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
```

See [web/README.md](web/README.md) for the web part.

## Sync

Off until you connect the phone to your own dashboard ([setup](docs/WEB-SETUP.md)). It then sends finished
sessions with where their time went, applications sent, topics with notes, goals, routines and daily screen time totals, never app names or what is on
the screen. The phone keeps the original of everything. Changes made on the web wait until the phone takes
them over, and none of them can end or shorten a session. Blocking works without it.

## How blocking works

1. Starting a session saves one row with its end time and the apps you chose.
2. Android tells the accessibility service the name of each app that comes to the front.
3. If that app is on the list and time is left, the service opens the blocking screen over it.
4. In Discipline Mode it also checks daily limits, and whether Reels or Shorts is open.
5. The end time is checked on every decision, so access returns on time even if an alarm is late.

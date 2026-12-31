# S24 test checklist

Write pass or fail, and what you saw.

Android version: ____  One UI: ____  Instagram: ____  YouTube: ____  Game and version: ____

## Install

1. Install from a computer with a USB cable. Opening the APK on the phone, from WhatsApp or a file
   manager, is blocked by Google Play Protect because the app uses Accessibility.
   - On the phone: Settings > About phone > Software information, tap **Build number** seven times.
     Then turn on Settings > Developer options > **USB debugging**. If it is greyed out, turn off
     Settings > Security and privacy > Auto Blocker first.
   - On the computer: download Google's
     [Platform Tools](https://developer.android.com/tools/releases/platform-tools) and unzip them.
     Put the APK in that folder and open a terminal there.
   - Connect the phone, accept the prompt on it, and run `.\adb install -r focusforge-0.6.0.apk`
     (`./adb` on Mac or Linux). `-r` keeps your data when a newer build replaces an older one.
   - Turn Auto Blocker back on and USB debugging off when you are done.
2. Open FocusForge and tap **Turn on app blocker**. Find FocusForge under installed apps and turn it on.
   If the switch is greyed out, tap **The switch is greyed out** and follow the steps.
3. Follow **Finish setting up** on the Focus tab until it disappears: screen time, then notifications.
4. Under Profile, Apps, choose Instagram, YouTube and one game.
5. Run a 2-minute session first, then the 15-minute one.

## 15-minute session, offline

| # | Do this | Expect | Result |
|---|---|---|---|
| 1 | Turn on flight mode, start 15 minutes, remove FocusForge from recent apps | The notification keeps counting | |
| 2 | Open Instagram, YouTube and the game, once each | Blocking screen each time; 3 attempts | |
| 3 | Open a study app and the phone dialler | Both open | |
| 4 | Lock for a minute, then unlock | Same end time | |
| 5 | Wait for the end, then open Instagram | It opens; one row under Progress, Past sessions | |
| 6 | Start again and restart the phone. Unlock it | The timer continues and blocking works | |
| 7 | Turn FocusForge off in Accessibility during a session | A red warning in the app | |
| 8 | Start YouTube in a floating window, then start a session | Note what happens | |

## Discipline Mode

First choose Discipline on the Focus tab without pressing Start: Reels should still open. Then start a
60-minute Discipline session.

| # | Do this | Expect | Result |
|---|---|---|---|
| 9 | Open Instagram messages and send one | Works | |
| 10 | Open the Reels tab, then a reel someone sent you | It goes back, with a short message | |
| 11 | Play a normal YouTube video | Works | |
| 12 | Open Shorts, from the tab and from the home page | It goes back, with a short message | |
| 13 | In Apps, limit a game to 5 minutes and play past it | Limit screen, also when opened again | |
| 14 | Wait for the session to end | Reels, Shorts and the game open | |

If 10 or 12 fails, note the app's version. Until it is fixed, tap the app under Profile, Apps, and choose
**Block the whole app**.

## Routines

| # | Do this | Expect | Result |
|---|---|---|---|
| 15 | Add a 5-minute Normal routine starting in 2 minutes. Lock the phone | A notification at the start time | |
| 16 | End it from the Focus tab | It does not start again | |
| 17 | Add a 10-minute Strict routine starting in 2 minutes, then restart the phone and unlock it | The ticked apps are blocked until its end | |
| 18 | Leave a routine on for a day | It starts and ends on time | |

## Progress and themes

| # | Do this | Expect | Result |
|---|---|---|---|
| 19 | Open a reel during a Discipline session | Focus shows the countdown and 1 distraction stopped | |
| 20 | Open Progress | Today's ring and bars, close to Digital Wellbeing's total | |
| 21 | Tap an app under Top apps and change its group | The ring changes colour to match | |
| 22 | Open a weekly report and swipe | Full-screen cards | |
| 23 | Under Profile, choose Dark, close the app and open it again | It stays dark | |

## Timers

| # | Do this | Expect | Result |
|---|---|---|---|
| 24 | Under Profile, Timers, start a Strict Pomodoro: 15 min focus, 5 min break, 2 rounds. Lock the phone | A sound when the break starts and when round 2 starts | |
| 25 | Open a ticked app in the break and stay in it | It opens, and is blocked when round 2 starts | |
| 26 | After it ends, look at today's focus time | 30 min more, not 35 | |
| 27 | Start a stopwatch, remove the app from recent apps, open it again and tap Stop | It kept counting | |

## Voice control

| # | Do this | Expect | Result |
|---|---|---|---|
| 28 | On Focus, tap the mic and allow the microphone. Say "start normal for 2 minutes" | It starts and answers aloud | |
| 29 | Tap the mic and ask "how much time is left?" | It says the time | |
| 30 | Say "start strict for 25 minutes, topic RAG", then tap Cancel | It shows Strict, 25 minutes, RAG, and does not start | |
| 31 | Say the same and wait 5 seconds, then say "stop" | It starts, and refuses to stop | |
| 32 | Edit the quick settings panel, add Talk to FocusForge and tap it from another app | The panel opens over that app | |
| 33 | Turn on flight mode and ask for the time left | Note whether it works offline | |

## Payment pause

| # | Do this | Expect | Result |
|---|---|---|---|
| 39 | On Focus, tap Pay at the top and confirm, then open Google Pay | It lets you pay | |
| 40 | Wait 5 minutes with the blocker off | The reminder rings. Tapping it opens the page with the switch | |
| 41 | Switch FocusForge app blocker on again | The reminder disappears and blocking works | |

## New design (0.10.0)

| # | Do this | Expect | Result |
|---|---|---|---|
| 42 | On Focus, drag the ruler under the big number | The minutes follow your finger and you feel light ticks | |
| 43 | Open every tab and Profile page in light and in dark | Nothing is cut off or hard to read | |
| 44 | Edit a routine and type a name | The keyboard does not cover the field or Save | |
| 45 | Open a blocked app during Strict | The new blocking page shows the time left | |

## Signed app

Install it with [RELEASE.md](RELEASE.md).

| # | Do this | Expect | Result |
|---|---|---|---|
| 46 | Before and after installing, look at Past sessions, Routines and Study | Everything is still there, also after an update | |
| 47 | Start a 2-minute Strict session and open a blocked app | It is blocked. If not, switch the blocker off and on in Accessibility | |

## Productive time (0.12.0)

| # | Do this | Expect | Result |
|---|---|---|---|
| 48 | Look at Progress after the update | Old sessions count as study and the streak is unchanged | |
| 49 | Finish a 5-minute session and tap its notification | The split page opens. After Save the time counts on Focus | |
| 50 | Past sessions: open it again and move minutes to Wasted | The productive time goes down | |
| 51 | During a Strict session, open Past sessions | The running session cannot be split and blocking continues | |
| 52 | Tap +1 at Applications sent, then minus | The count goes up and down | |
| 53 | Share a report, pick a week and send it to yourself | A one-page PDF opens on the other side | |

## Web dashboard

First put it online: [WEB-SETUP.md](WEB-SETUP.md).

| # | Do this | Expect | Result |
|---|---|---|---|
| 34 | Profile, Sync: type the dashboard address, tap Connect, sign in and agree | The app opens and shows the last sync | |
| 35 | Tap Sync now twice and compare the sessions and study time with Progress | Same numbers, nothing twice | |
| 36 | Change a topic's notes on the web, then tap Sync now | The new notes are in Study | |
| 37 | Start Strict for 15 minutes, switch its routine off on the web and sync | The session runs to its end | |
| 54 | Leave the phone overnight with internet on, then look at "Last sync" on the dashboard | A time after 12:01 AM, and yesterday is complete | |
| 38 | Leave it a day | It synced by itself, and battery use looks normal | |

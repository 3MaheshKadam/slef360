# Progress

Updated 28 December 2026.

## Step 1: project setup

- Android debug build and web production build both work.
- The database migration was applied to a local PostgreSQL 16. The health endpoint was checked
  with a working database, with none, and with a wrong password.

## Step 2: Android blocker

Written: permission setup, app picker, today's screen time, persistent timer, blocking screen,
automatic expiry, recovery after a restart, history.

Tested automatically with simulated Android. On the S24, the owner reports that version 0.2.0 installed,
showed screen time and blocked BGMI in a 2-minute Strict session on 28 December 2026. The owner then
reported the [S24 checks](S24-CHECKLIST.md) as passed, including blocking after a restart. Android and
app versions were not noted.

### Decisions

- Within one boot the timer ignores the phone's clock. After a restart it has to trust the clock, but
  never locks for longer than the planned length.
- Calls, emergency, settings, home screen and keyboard are never blocked and are not in the picker.
- Prisma stays on version 7; version 8 was days old at setup. `npm audit` reports issues in `mysql2`
  and `effect`, which come with its command-line tool and are not part of the running site.

### Known limits

- A video already playing in a floating window may keep playing. Check this on the S24.
- Android 17's Advanced Protection mode turns off blockers like this one. Leave that mode off.

## Step 3: study tools

Written and tested with simulated Android: tracks and topics, session reviews, revisions, goals and
streaks, a question bank and mock interviews. Pomodoro is still to come.

- A day counts towards the streak when it reaches the daily target.
- Confidence of 1 or 2 brings a topic back the next day and starts its revisions again.
- Deleting a track or topic keeps past sessions in the history.
- New builds install over old ones. A test upgrades a version 1 database and checks its history.

### Modes

- Every mode runs only during a session, started by hand or by a routine. Choosing a mode does nothing by
  itself. All-day Discipline needs a routine.
- Only a Normal session can be ended early in the app. This differs from the plan, which also allowed it
  in Discipline. The app does not warn about this or ask before starting, at the owner's request.
- Version 0.5.0 could keep Discipline on without a timer. Newer versions ignore that setting.
- Discipline has one rule for each app: allow, daily limit, block, or block only Reels or Shorts.
  Reels and Shorts are blocked from the start, and ticked games start with 30 minutes a day.
- Reels and Shorts are found by the names Instagram and YouTube give their players, then left with
  Back. This needs permission to read window content. It is used only in Discipline Mode and only in
  those two apps. An app update can break it; blocking the whole app is the fallback.
- The owner reports that on the S24 messages and videos open while Reels and Shorts are blocked.

### Progress and reports

Written and tested with simulated Android, not yet on the phone.

- Android forgets detailed screen time after some days, so the app saves each finished day itself. It
  starts with the days the phone still knows. A day that is only partly known is left out.
- Averages use recorded days only. Comparisons need at least three recorded days on each side.
- "Before FocusForge" means the recorded days before the app was first installed. Removing the app and
  installing it again resets that, and deletes the saved data.
- Apps are sorted as distracting, productive or others by a built-in list and by Android's own
  categories. Apps ticked for Strict count as distracting. The owner can change any app.

### Timers

Written and tested with simulated Android, not yet on the phone.

- A Pomodoro is one session with rounds and breaks. Breaks block nothing and are not counted as study
  time. It ends with the last round.
- Each round and break sets an exact alarm of the alarm-clock kind, because Android delays other alarms
  that come only minutes apart on a resting phone. Android shows its alarm icon meanwhile.
- A stopwatch runs in Normal Mode, because it has no end to hold on to. It stops by itself after 6 hours.
- As with every session, a stricter routine takes over from a running timer.

### Voice control

Written and tested with a pretend speech recognition, not yet with a real voice or on the phone.

- The microphone is on only while the voice panel shows "Listening". There is no wake word.
- It uses the phone's own speech recognition: the kind that works on the phone if there is one, otherwise
  the usual service, which may send the recording to its maker, such as Google or Samsung.
- Voice can do no more than the buttons, so it cannot end a Discipline or Strict session. Before it
  starts one, it shows what it understood for 5 seconds with a Cancel button.
- Without a length it uses 25 minutes, without a mode Normal. The longest session is 6 hours.
- Commands are in English. The same commands are meant to serve WhatsApp later.

### Web dashboard and sync

Tested together on one computer: the real app code connected to the real site with a real database,
synced twice without duplicates, and took over an edit made on the web. Not yet online, on the phone or
with a real Google sign-in.

- Nothing is sent before the user connects. Then: finished sessions, topics with notes, goals, routines
  and screen time totals per day. App names and screen content never leave the phone.
- The phone is the only source of truth. A web edit waits until the phone applies it. If the same field
  changed on the phone too, the phone's value stays.
- Only goals, topic texts and a routine's switch can be edited on the web. None of them touches a running session.
- It syncs about every 30 minutes, when there is a network and the battery is not low. Android picks the moment.
- Only the Google accounts listed in the server's settings can sign in. One phone per account.
- Disconnecting stops sending. What was already sent stays on the dashboard until the account's data is deleted.

### Payment pause

Tested with simulated Android, not yet with Google Pay on the phone.

- [Google Pay in India](https://support.google.com/pay/india/answer/17165523?hl=en) blocks payments while an
  app it does not know has Accessibility. FocusForge is installed from a file, so it counts as one.
- "Pay" at the top of Focus really switches the permission off. Android lets only the user switch it on again,
  so a notification leads back to the setting and rings after 5 minutes.
- It works in every mode. A running session goes on, and its history shows how long the blocker was off.

### Signed release

Built as 0.11.0, with the same features as 0.10.0. Not yet signed by the owner or installed on the phone.

- The owner creates the private key with a script. It never leaves their computer ([steps](RELEASE.md)).
- Tested with a throwaway key: Android 15's own signature rules accept the signed app as an update of
  0.10.0, and refuse one with an unlinked key or a return to the test key. The script was tested with
  PowerShell on Linux, not on Windows.

### New design

Checked as rendered pictures in light and dark, not yet on the phone.

- The app brings its own typeface, Instrument Sans ([licence](../android/licenses/InstrumentSans-OFL.txt)),
  because Samsung replaces the default one.
- Pages have rows with thin lines instead of boxes. The main button is always at the bottom.
- Editing takes the whole page, without tabs around it.
- A running session and the blocking page are dark green by day and black at night.

### Routines

Written and tested with simulated Android, not yet on the phone.

- A routine is only a start signal. Its session has its own end, so editing or deleting the routine
  cannot shorten a Strict session.
- When two overlap, the stricter one runs and the other carries on afterwards. A Strict session started
  by hand runs to its end first.
- A run that was ended early or has finished does not start again that day.
- After a restart, routines are checked once the phone has been unlocked.
- Routine time counts as study time.

### Productive time (0.12.0)

Tested with simulated Android and checked as pictures in light and dark, not yet on the phone. The PDF page
was checked as a picture; writing and sharing the file can only be tried on the phone.

- A finished session is split into study, project, interview prep, job applications, quiet time, wasted
  and office. The first four are productive.
- A new session counts once it is split. The split can be changed later, never exceeds the session, and is
  kept apart from the session, so blocking and timers do not know about it. A running session cannot be split.
- Sessions from before the update count as study, so the streak carries over.
- The streak needs the full daily goal in productive time.
- Applications sent are counted per day, apart from the time spent on them.
- The report leaves out app names, topics, wasted and office time.
- The web dashboard still shows session time. Productive time there comes later.

## Next

Follow [TASKS.md](TASKS.md). Next is putting the dashboard online ([steps](WEB-SETUP.md)) and connecting the phone (tasks 19, 25 and 26). A day with a routine on (task 12) is still open.

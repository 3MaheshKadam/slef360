# Progress

Updated 28 December 2026.

## Step 1: project setup

- Android debug build and web production build both work.
- The database migration was applied to a local PostgreSQL 16. The health endpoint was checked
  with a working database, with none, and with a wrong password.

## Step 2: Android blocker

Written: permission setup, app picker, today's screen time, persistent timer, blocking screen,
automatic expiry, recovery after a restart, history.

Tested automatically with simulated Android, not on a phone. **No S24 result exists yet.** Record
results in [S24-CHECKLIST.md](S24-CHECKLIST.md).

### Decisions

- Only Strict sessions can be started. Discipline arrives with step 3, because it depends on
  game time limits and on telling Reels and Shorts apart from the rest of each app.
- The service cannot read screen content. Detecting Reels and Shorts will need that permission.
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
streaks, a question bank and mock interviews. Schedules, other session types and selective blocking
wait for the S24 result, because they build on the blocker.

- A day counts towards the streak when it reaches the daily target.
- Confidence of 1 or 2 brings a topic back the next day and starts its revisions again.
- Deleting a track or topic keeps past sessions in the history.
- New builds install over old ones. A test upgrades a version 1 database and checks its history.

## Next

Follow [TASKS.md](TASKS.md). The S24 test comes first, then task 10.

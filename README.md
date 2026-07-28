# Daily XP Tracker

Totals the XP you have gained today. Numerous windows, switchable at any time:

- **Since local midnight** — resets at 00:00 in your own timezone
- **Since 00:00 UTC** — resets when OSRS dailies do
- **Rolling 24 hours** — a continuous trailing window

All windows are recorded simultaneously, so switching between them in the config never
loses data.

## Choosing skills

The headline total covers whichever skills you select — a single skill, a handful, a preset,
or everything (which is your overall XP). Pick them from the side panel, or set the
comma-separated list in the config if you prefer.

Selection only affects **display**. Every skill is recorded at all times, so changing your
selection re-totals your existing history rather than discarding it. Selecting Slayer today
does not erase yesterday's Magic XP.

## How it works

XP is read from the client, not from the hiscores. The plugin subscribes to `StatChanged`
and diffs against the previous value for that skill.

The day windows store a **baseline** — a snapshot of your total XP per skill at the start
of the day — and display `current XP - baseline`. Because both numbers are absolute, the
client can be closed and reopened any number of times during the day without affecting the
total.

The rolling window can't work from a baseline, because it needs to know *when* XP was
earned. It stores a log of deltas bucketed into 5 minute intervals; buckets older than 24
hours are pruned. At most 288 buckets exist at once, and only skills that actually changed
appear in each.

State is persisted per RuneScape account via RuneLite's RS profile config, so alts are
tracked separately and nothing is shared between them.

## History

Completed days are archived before their baseline is discarded at rollover, so the panel can
list what you gained on each of the past N days (30 by default, configurable, 0 to disable).

The archive stores **every** skill, exactly like live recording does. Changing your skill
selection re-totals past days rather than blanking them: tick Magic today and every archived
day immediately shows its Magic figure.

A day's closing XP is taken from the last value the plugin observed, not from live XP at the
moment rollover is noticed. When midnight passes while you are logged in these are the same.
When the client was closed over the boundary, it keeps XP earned after reopening out of the
previous day's total.

Resetting the counter clears the live windows only. Archived days survive.

## Known limitations

- **Rollover while closed.** If the day rolls over while the client is shut, the new
  baseline is taken at your next login. XP earned on another device between midnight and
  that login is not counted toward the day windows. There is no way to recover the true
  midnight value after the fact.
- **Bucket granularity.** The trailing edge of the rolling window is accurate to within
  five minutes.
- **Offline gains have no timestamp.** With *Count XP gained while closed* enabled, XP
  earned outside the client is detected on login and attributed to the moment of detection.
  The total is right; the placement within the rolling window is approximate.
- **Unflushed state.** State is written to disk every 15 seconds while logged in, on
  logout, and on client shutdown. A hard kill can lose up to 15 seconds of the rolling
  window. The day windows are unaffected, since they are recomputed from live XP.

## Building

Requires Java 11.

```
./gradlew run
```

Or open `build.gradle` in IntelliJ and run the `run` task. `DailyXpPluginTest` starts
RuneLite with the plugin side-loaded.

## License

BSD 2-Clause.

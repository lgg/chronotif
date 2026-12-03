# Fork policy (lgg/chronotif)

This fork retains upstream features and Windows test CI. It overrides upstream ADR 0005, 0016 and 0025 where noted:

- Panel clock size: 32–112 sp, system / 12-hour / 24-hour formats; independent weekday and month abbreviations. Existing explicit settings are preserved, including previous Chronotif Test keys.
- Date alignment uses the visible pixels of the last clock digit and first date glyph; narrow widths fall back below the clock.
- Usage data and automatic update installation are off by default. Explicit choices are respected. Release builds check the fork’s releases for availability; when auto-update is off they never download or prepare an APK in the background. Test/debug packages have a separate manual release link and do not schedule the in-app updater. Disabling usage data discards the queue without a final opt-out event. Requests already in flight cannot be recalled; queued work rechecks consent before sending.
- Blur animation under Appearance → Background: Instant (fork default) applies the full configured blur at the start of a status-bar pull; Default keeps upstream's post-settle animation. The setting is independent of styles and respects the device's blur availability.
- Upstream media dismissal and New/Earlier behavior are retained rather than reapplying obsolete fork patches.

The fork's release package is `app.chronotif.lgg`; debug builds use `app.chronotif.lgg.debug`. The Android source namespace remains `app.chronotif`. The original app and legacy Test APKs cannot be upgraded in place to the new package.

The single Windows workflow runs trusted main commits only, on the `chronotif-runner-ci` label. Run it manually to test or publish a release; the dedicated trigger file is reserved for explicit release requests. No pull request, schedule, ordinary push or website deployment triggers it. The runner must already have JDK, Android SDK 36, Build Tools 36.0.0, the Gradle wrapper distribution, Git and GitHub CLI available. Configure `JAVA_HOME`, `ANDROID_HOME` (or `ANDROID_SDK_ROOT`), `GRADLE_USER_HOME` and PATH on the runner as needed; do not commit local paths. The workflow never installs missing tools. Gradle may resolve project dependencies normally.

Release signing uses the configured repository signing secrets, or the existing local Android debug key if no signing secrets are supplied. Keep the chosen key backed up and unchanged; future releases must use the same certificate. A release must have a new version/tag. GitHub itself may expose runner metadata in public Actions logs; the workflow streams sanitized Gradle output, compiler diagnostics, lint and full failed-test exceptions to Actions. Known paths, local identities and signing secrets are redacted; lines containing unrecognized absolute paths are omitted. Raw logs are retained only on the runner under `GRADLE_USER_HOME/chronotif-ci-logs`, never uploaded. Standard test stdout is not published.

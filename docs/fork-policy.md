# Fork policy (lgg/chronotif)

This fork retains upstream features and Windows test CI. It overrides upstream ADR 0005, 0016 and 0025 where noted:

- Panel clock size: 32–112 sp, system / 12-hour / 24-hour formats; independent weekday and month abbreviations. Existing explicit settings are preserved, including previous Chronotif Test keys.
- Date alignment uses the visible pixels of the last clock digit and first date glyph; narrow widths fall back below the clock.
- Usage data and automatic update installation are off by default. Explicit choices are respected. Upstream's daily update availability check and manual updates remain available; the setting disables automatic installation, not the availability check.
- Upstream media dismissal and New/Earlier behavior are retained rather than reapplying obsolete fork patches.

The Windows Test workflow targets main by default and verifies package ID, versionCode and signing against Test / 16 before publishing an APK.

# Plan

Independent fork of [Bitcoin-price-widget](https://github.com/Chiptrip19845/Bitcoin-price-widget).
Nothing goes back upstream.

## Decisions

### Project
- Project, folder and repo name: `crypto-price-tracker`
- App name: "Crypto Price Tracker"
- App ID: `biz.kryptografische.cryptopricetracker`
- Remove the PayPal link and old author references. The copyright line in
  `LICENSE` stays (required by MIT).
- Keep Java and native views, no Kotlin/Compose rewrite.

### Build
- Rootless Podman, no Compose. JDK, Android SDK and Gradle live in the image,
  the Gradle cache in a volume. Nothing is installed on the host.
- The APK is exported to `dist/`, which is not committed.
- The signing key stays outside the container and outside git. Losing it means
  updates no longer install over the existing app.
- Installing on the phone uses the local adb.

### Releases
- Signed APKs are attached to GitHub Releases. Obtainium installs and updates
  from there.
- Every release uses the same signing key and a higher `versionCode`.
- No F-Droid for now. It can be added later with new metadata.

### Coins
- Coins are user-defined, not hardcoded. Defaults: BTC and LTC.
- Coins are stored by CoinGecko ID, because ticker symbols are not unique.
- Tapping the coin switches to the next one, in the app and on the widget.
- Each widget remembers its own coin.
- The number of decimals adapts to the price.

### App
- Coin switch next to the EUR/USD switch. The chart follows the selected coin.
- The ratio is a line of text, without its own chart.

### Widget
- USD large, EUR small, ratio on its own line.
- Ratio is coin/BTC. When BTC is shown: first other coin in the list / BTC.
- No swiping: launchers use horizontal swipes to change pages.

### Fetching
- One request per refresh for all coins, in USD. The ratio is calculated
  locally. The EUR rate is fetched once a day.
- Triggers: app opened or resumed, coin switched, manual refresh, background job.
- Skip the fetch if the stored price is less than about a minute old, except on
  manual refresh.
- Background job: skip while the phone is locked or the screen is off, unless
  at least one alert is active.
- The background interval is adjustable in the settings: 15 min (default),
  30 min, 1 h, 3 h. Android does not allow less than 15 min and may run later.
- Cache charts: short ranges for minutes, long ranges for a day.
- Android cannot tell the app that a widget became visible. It reports unlocking
  only to an app that is already running, so neither is used as a trigger.

### Settings screen
- Coins: search, add, remove, set the order, choose which are in the rotation
- Background fetch interval
- Alerts

### Alerts
- Local notifications for any coin, on its USD price or its BTC ratio, each with
  "above" and "below" (example: LTC/BTC at 0.00094).
- Notify once per crossing, not on every check.
- Alerts are only as precise as the fetch interval. Short spikes can be missed.
  The settings screen says so.
- Android 13+ needs the notification permission. Ask when the first alert is
  created.

## Steps

- [ ] 0. Re-init project: plan, README, `.gitignore`, remove old release files
- [ ] 1. Container build, tested on the unchanged app
- [ ] 2. Rename: app ID, package, app name, texts, `PRIVACY.md`, user agent;
      remove PayPal link
- [ ] 3. Data layer: coin list, single request, EUR rate, ratio, caching
- [ ] 4. App: coin switch, ratio, chart per coin
- [ ] 5. Widget: new layout, coin switching, refresh triggers
- [ ] 6. Settings screen: coins and fetch interval
- [ ] 7. Alerts and notifications

## To check before step 3

- CoinGecko: current rate limits and chart history without an API key
- Source for LTC history over more than a year (candidate: Coinbase daily candles)
- Behaviour for coins that Coinbase does not trade (no fallback, shorter charts)
- Real data use per refresh. Estimate: 6-8 KB, at most about 20 MB per month at
  a 15 min interval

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
- With only one currency, the 24h change and the ratio share the row of the price.
- BTC and DOGE show their currency sign. All other coins show their CoinGecko logo,
  or the ticker symbol until it is loaded.
- The logo address is part of the price response. Each logo is downloaded once
  (8-21 KB for the two checked), kept in the cache and never updated. Removing
  the coin deletes it, so adding the coin again gets the current logo.
- Tapping the logo or sign in the coin list changes its background: none (default),
  white circle, white square with rounded corners.
- Logos come as PNG or JPG, some on a white square. Without a background, the app
  removes that white and turns black and dark grey logos white.
- Well-known coins have their own colour, all others a neutral one.

### Widget
- USD large, EUR small, ratio on its own line.
- Ratio is coin/BTC. When BTC is shown: first other coin in the list / BTC.
- Tap the coin: next coin. Tap the large price: refresh. Tap anything else: app.
- The large price is grey while refreshing and when it is over an hour old.
- Narrow widgets show the ratio below the prices and leave out high/low.
- No update time. The ratio names its coin only when the widget shows another one:
  "/BTC 0.0008471" for LTC, "LTC/BTC 0.0008471" for BTC.
- No swiping or long press: launchers use them to change pages and move widgets.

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
- Cache charts: short ranges for minutes, long ranges for a day. Charts load only
  when shown, not in advance.
- Android cannot tell the app that a widget became visible. It reports unlocking
  only to an app that is already running, so neither is used as a trigger.

### Settings screen
- Coins: search, add, remove, set the order
- Background fetch interval
- Alerts

### Alerts
- Local notifications for any coin, on its USD price or its BTC ratio, each with
  "above" and "below" (example: LTC/BTC at 0.00094).
- Notify once per crossing, not on every check.
- Alerts are only as precise as the fetch interval. Short spikes can be missed.
  The alerts screen says so.
- Android 13+ needs the notification permission. Ask when the first alert is
  created.
- A limit that is already reached when the alert is created waits for the next
  crossing.
- Removing a coin also removes its alerts.
- Alerts have their own screen, opened from the settings. Its last row adds one.
- While a limit is reached, the widget shows the price or ratio in green (above)
  or red (below). If several are reached, the closest limit decides.
- The widget also shows the reached limit: above the large price from about three
  cells, below it in smaller widgets. Without room for high/low it replaces the
  second price, because there is no height for another line.
- Reached alerts stay in the list and notify again at the next crossing.
- Without a widget, background updates run only while there are alerts and
  notifications are allowed.

## Steps

- [x] 0. Re-init project: plan, README, `.gitignore`, remove old release files
- [x] 1. Container build, tested on the unchanged app
- [x] 2. Rename: app ID, package, app name, texts, `PRIVACY.md`, user agent;
      remove PayPal link
- [x] 3. Data layer: coin list, single request, EUR rate, ratio
- [x] 4. App: coin switch, ratio, chart per coin, chart cache
- [x] 5. Widget: new layout, coin switching, refresh triggers
- [x] 6. Settings screen: coins and fetch interval
- [x] 7. Alerts and notifications

## Data sources (checked 2026-12-25)

- CoinGecko without a key: about 5 requests per minute and IP, varying with
  load. CoinGecko advises against scheduled polling without a key, so the
  Coinbase fallback stays important.
- One CoinGecko request for BTC and LTC in USD returns about 1.7 KB of JSON,
  including 24h change and high/low. With connection overhead still an estimate
  of 6-8 KB per refresh.
- CoinGecko chart history without a key: 365 days works, "max" is refused (401).
- Kraken weekly candles return LTC/USD back to October 2013 in one request and
  are used for "All". Bitcoin keeps Blockchain.com, which goes back further.
- Exchanges only know ticker symbols, which different coins can share. For coins
  added by the user, their prices are only used if they are close to the known one.
- Coins traded on neither Coinbase nor Kraken have no price fallback and at most
  one year of chart history.

# Crypto Price Tracker

A small Android app and home screen widget for crypto prices. No ads, no
account, no tracking.

![The widget in three sizes, the app with a price chart, and the settings](assets/screenshots.png)

## Install

Download the APK from the
[latest release](https://github.com/kryptografisch/crypto-price-tracker/releases/latest),
or add `https://github.com/kryptografisch/crypto-price-tracker` to
[Obtainium](https://github.com/ImranR98/Obtainium) to get updates as well.

## Features

- App with price, 24-hour change and chart, in USD and EUR
- Starts with BTC and LTC; any coin listed on CoinGecko can be added
- Coin logos; tap one in the settings to change its background
- Price ratio to BTC, for example LTC/BTC
- Charts from 1 hour to all time
- Home screen widget with price, ratio, 24-hour change and 24-hour high/low
- Local notifications when a USD price or a ratio to BTC reaches a limit
- Background updates every 15 minutes to 3 hours, when Android allows it. Without
  alerts only while the phone is in use
- English and German
- Android 8.0 or newer

Alerts are checked when prices are updated, so they can be late and miss short
spikes. See [plan.md](plan.md) for the decisions behind the app.

## Using the widget

| Tap on | What happens |
|---|---|
| Coin logo | Shows the next coin |
| Price | Refreshes the prices |
| Anywhere else | Opens the app |

Wider widgets also show the 24-hour high and low. Each widget remembers its own
coin, so you can place several.

## Build

Requires only Podman. The JDK and Android SDK live in a container image, and
downloads are cached in the volume `crypto-price-tracker-cache`. Building the
image accepts the Android SDK licences.

```sh
bash build.sh
```

This runs the tests and lint, then writes a debug APK to `dist/`.

`bash build.sh release` builds a signed release APK. It needs a keystore and
`signing/signing.properties` with `storeFile`, `storePassword`, `keyAlias` and
`keyPassword`. Neither is committed.

## Data sources

Prices and coin logos come from CoinGecko, with Coinbase as fallback for prices.
Charts use Coinbase, Blockchain.com and Kraken, with CoinGecko as fallback. EUR
values are converted from USD with daily exchange rates from Frankfurter. All are
public endpoints that need no API key.

## Credits

Based on [Bitcoin-price-widget](https://github.com/Chiptrip19845/Bitcoin-price-widget)
by Simon Kirschner. Released under the [MIT License](LICENSE).

# Crypto Price Tracker

A small Android app and home screen widget for crypto prices. No ads, no
account, no tracking.

> **Status:** early development. The code is still the original Bitcoin-only
> app. The planned features below are not built yet.

## Features

- Home screen widget with the Bitcoin price in EUR and USD, 24-hour change and
  24-hour high/low
- App with a price chart, from 1 hour to all time
- Background updates about every 15 minutes, when Android allows it
- English and German
- Android 8.0 or newer

## Planned

- Any number of coins, starting with BTC and LTC; tap to switch between them
- Price ratio to BTC, for example LTC/BTC
- Notifications when a price or ratio crosses a threshold
- Settings for coins, alerts and the update interval

See [plan.md](plan.md) for details.

## Build

Requires JDK 17 and Android SDK 35. A container build is planned.

```sh
./gradlew test lint assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Data sources

Prices come from CoinGecko, with Coinbase as fallback. Charts use Coinbase,
Blockchain.com and Frankfurter (exchange rates). All are public endpoints that
need no API key.

## Credits

Based on [Bitcoin-price-widget](https://github.com/Chiptrip19845/Bitcoin-price-widget)
by Simon Kirschner. Released under the [MIT License](LICENSE).

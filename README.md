# Crypto Price Tracker

A small Android app and home screen widget for crypto prices. No ads, no
account, no tracking.

![The widget in three sizes, the app with a price chart, and the settings](assets/screenshots.png)

## Install

Download the APK from the
[latest release](https://github.com/kryptografisch/crypto-price-tracker/releases/latest),
or [add it to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/kryptografisch/crypto-price-tracker)
to get updates as well. Requires Android 8.0 or newer.

## Features

- Any coin listed on CoinGecko, in USD and EUR
- Charts from one hour to all time (one year for some smaller coins)
- Price ratio to BTC, such as LTC/BTC
- Alerts when a USD price or a ratio reaches your limit
- Home screen widget in several sizes
- English and German

Prices update in the background every 15 minutes at most, and Android can delay
this. Alerts can therefore be late or miss short spikes.

## Widget

- Tap the **coin logo** to show the next coin
- Tap the **price** to refresh
- Tap **anywhere else** to open the app

Each widget remembers its coin, so you can place several with different coins.

## Data and privacy

Prices, charts and logos come from CoinGecko, Coinbase, Kraken and
Blockchain.com, exchange rates from Frankfurter. The app contacts no other
servers. See the [privacy policy](PRIVACY.md).

## Build

Requires only [Podman](https://podman.io). The first run downloads the Android SDK
and accepts its licences.

```sh
bash build.sh
```

This runs all checks and writes a debug APK to `dist/`. Signed release builds are
explained in [build.sh](build.sh).

## Credits

Based on [Bitcoin-price-widget](https://github.com/Chiptrip19845/Bitcoin-price-widget)
by Simon Kirschner. Released under the [MIT License](LICENSE).

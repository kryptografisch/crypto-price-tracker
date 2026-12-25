package biz.kryptografische.cryptopricetracker;

/** Price of one coin in USD. Values other than the price may be NaN. */
final class Quote {
    final double usd;
    final double changePercent;
    final double highUsd;
    final double lowUsd;
    final long updatedAt;

    Quote(double usd, double changePercent, double highUsd, double lowUsd, long updatedAt) {
        this.usd = usd;
        this.changePercent = changePercent;
        this.highUsd = highUsd;
        this.lowUsd = lowUsd;
        this.updatedAt = updatedAt;
    }
}

package biz.kryptografische.cryptopricetracker;

/** What a coin's logo or currency sign is shown on. */
enum LogoBackground {
    NONE, CIRCLE, SQUARE;

    LogoBackground next() {
        return values()[(ordinal() + 1) % values().length];
    }

    static LogoBackground fromStored(String stored) {
        for (LogoBackground background : values()) {
            if (background.name().equals(stored)) return background;
        }
        return NONE;
    }
}

package net.eneiluj.moneybuster.util;

import android.content.Context;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Locale;

public final class DateUtils {

    private DateUtils() {
    }

    /**
     * Numeric date format with a four-digit year, ordered as the app language expects
     * (e.g. 2026/10/14 in Basque, 14/10/2026 in Spanish, 10/14/2026 in US English).
     * Replaces android.text.format.DateFormat.getDateFormat(), whose short system format
     * uses a two-digit year (26/10/14) and is ambiguous.
     */
    public static DateFormat getDateFormat(Context context) {
        Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        String pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "yyyyMMdd");
        return new SimpleDateFormat(pattern, locale);
    }
}

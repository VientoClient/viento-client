package gg.viento.hud;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/** Time zones offered by the clock modules ("" = this PC's local time). */
public final class Zones {
    public static final String[] LIST = {
        "", "Europe/Istanbul", "Europe/Amsterdam", "Europe/Berlin", "Europe/London", "Europe/Paris",
        "Europe/Moscow", "Europe/Kyiv", "Asia/Baku", "Asia/Dubai", "Asia/Kolkata", "Asia/Tokyo", "Asia/Seoul",
        "Australia/Sydney", "America/New_York", "America/Chicago", "America/Los_Angeles", "America/Sao_Paulo", "UTC"
    };
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("dd.MM");

    private Zones() {
    }

    public static String next(String zone, int dir) {
        for (int i = 0; i < LIST.length; i++) {
            if (LIST[i].equals(zone)) return LIST[Math.floorMod(i + dir, LIST.length)];
        }
        return "";
    }

    /** "Amsterdam" for "Europe/Amsterdam", "" for local. */
    public static String city(String zone) {
        if (zone == null || zone.isEmpty()) return "";
        String c = zone.substring(zone.lastIndexOf('/') + 1).replace('_', ' ');
        return c;
    }

    /** "28.12" in that zone. */
    public static String date(String zone) {
        try {
            return ZonedDateTime.now(zone == null || zone.isEmpty() ? ZoneId.systemDefault() : ZoneId.of(zone)).format(F);
        } catch (Exception e) {
            return "--.--";
        }
    }

    /** Formatted time: 24h or 12h, optional seconds, optional city prefix for other zones. */
    public static String time(String zone, boolean h24, boolean seconds, boolean showCity) {
        try {
            boolean local = zone == null || zone.isEmpty();
            ZoneId id = local ? ZoneId.systemDefault() : ZoneId.of(zone);
            String pat = (h24 ? "HH:mm" : "h:mm") + (seconds ? ":ss" : "") + (h24 ? "" : " a");
            String t = ZonedDateTime.now(id).format(DateTimeFormatter.ofPattern(pat, java.util.Locale.ENGLISH));
            return local || !showCity ? t : city(zone) + " " + t;
        } catch (Exception e) {
            return "--:--";
        }
    }
}

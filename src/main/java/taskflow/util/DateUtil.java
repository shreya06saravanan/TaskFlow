package taskflow.util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * Static helper methods. Other classes use them through "import static"
 * (Module IV) so they can write friendly(date) instead of DateUtil.friendly(date).
 */
public final class DateUtil {

    public static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("dd MMM");
    public static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("dd MMM yyyy");
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private DateUtil() { }   // utility class: no objects

    /** Overloaded: uses today's date as the reference. */
    public static String friendly(LocalDate date) {
        return friendly(date, LocalDate.now());
    }

    /** Overloaded: "Today", "Tomorrow", "in 3 days", "2 days ago" or a plain date. */
    public static String friendly(LocalDate date, LocalDate today) {
        if (date == null) {
            return "No date";
        }
        long diff = ChronoUnit.DAYS.between(today, date);
        if (diff == 0) {
            return "Today";
        } else if (diff == 1) {
            return "Tomorrow";
        } else if (diff == -1) {
            return "Yesterday";
        } else if (diff > 1 && diff <= 6) {
            return "in " + diff + " days";
        } else if (diff < -1 && diff >= -6) {
            return -diff + " days ago";
        }
        return date.format(date.getYear() == today.getYear() ? SHORT : FULL);
    }

    /** Parses "18:30" or "6:30pm" / "6pm". Throws DateTimeParseException on bad input. */
    public static LocalTime parseTime(String text) {
        String t = text.trim().toLowerCase();
        boolean pm = t.endsWith("pm");
        boolean am = t.endsWith("am");
        if (pm || am) {
            t = t.substring(0, t.length() - 2).trim();
            if (!t.contains(":")) {
                t = t + ":00";
            }
            String[] parts = t.split(":");
            int hour = Integer.parseInt(parts[0]);   // NumberFormatException is a RuntimeException
            int minute = Integer.parseInt(parts[1]);
            if (hour < 1 || hour > 12) {
                throw new DateTimeParseException("Hour must be 1-12", text, 0);
            }
            hour = (hour % 12) + (pm ? 12 : 0);
            return LocalTime.of(hour, minute);
        }
        if (t.matches("\\d{1,2}")) {
            t = t + ":00";
        }
        return LocalTime.parse(t.length() == 4 ? "0" + t : t);
    }

    /** Converts "mon", "tuesday" ... into a DayOfWeek or null. */
    public static DayOfWeek parseDay(String word) {
        if (word == null || word.length() < 3) {
            return null;
        }
        String w = word.toLowerCase();
        for (DayOfWeek d : DayOfWeek.values()) {
            if (d.name().toLowerCase().startsWith(w)) {
                return d;
            }
        }
        return null;
    }

    /** The next date (strictly after today) that falls on the given weekday. */
    public static LocalDate nextWeekday(DayOfWeek day) {
        LocalDate d = LocalDate.now().plusDays(1);
        while (d.getDayOfWeek() != day) {
            d = d.plusDays(1);
        }
        return d;
    }
}

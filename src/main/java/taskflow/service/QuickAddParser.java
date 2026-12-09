package taskflow.service;

import taskflow.exception.InvalidTaskException;
import taskflow.model.Category;
import taskflow.model.Priority;
import taskflow.model.Recurrence;
import taskflow.model.Status;
import taskflow.model.Task;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import static taskflow.util.DateUtil.nextWeekday;
import static taskflow.util.DateUtil.parseDay;
import static taskflow.util.DateUtil.parseTime;

/**
 * Turns a sentence such as
 *      "Submit AAT report friday 6pm !high #study"
 * into a complete Task. Uses only String methods, loops, switch, labelled continue and
 * exception handling - no external libraries.
 *
 * Words understood: today, tomorrow, next week, monday..sunday, in 3 days, 15/12,
 * 6pm, 18:30, !low !medium !high !critical, #category, @tag, daily, weekly, monthly.
 */
public final class QuickAddParser {

    private QuickAddParser() { }

    public static Task parse(String input) throws InvalidTaskException {
        if (input == null || input.trim().isEmpty()) {
            throw new InvalidTaskException("title", "Type a task first, for example: Buy books tomorrow !high #study");
        }
        String[] words = input.trim().split("\\s+");
        LocalDate today = LocalDate.now();

        Priority priority = Priority.MEDIUM;
        Category category = Category.OTHER;
        Recurrence recurrence = Recurrence.NONE;
        LocalDate date = null;
        LocalTime time = null;
        List<String> tags = new ArrayList<>();
        StringBuilder title = new StringBuilder();

        outer:
        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            String lower = word.toLowerCase();

            if (lower.startsWith("!")) {
                Priority p = Priority.fromText(lower.substring(1));
                if (p != null) {
                    priority = p;
                    continue outer;                       // labelled continue
                }
            } else if (lower.startsWith("#")) {
                Category c = Category.fromText(lower.substring(1));
                if (c != null) {
                    category = c;
                    continue outer;
                }
            } else if (lower.startsWith("@") && lower.length() > 1) {
                tags.add(lower.substring(1));
                continue outer;
            }

            switch (lower) {
                case "today":
                    date = today;
                    continue outer;
                case "tomorrow":
                case "tmrw":
                    date = today.plusDays(1);
                    continue outer;
                case "daily":
                    recurrence = Recurrence.DAILY;
                    continue outer;
                case "weekly":
                    recurrence = Recurrence.WEEKLY;
                    continue outer;
                case "monthly":
                    recurrence = Recurrence.MONTHLY;
                    continue outer;
                case "every":
                    continue outer;
                case "next":
                    if (i + 1 < words.length && words[i + 1].equalsIgnoreCase("week")) {
                        date = today.plusWeeks(1);
                        i++;
                        continue outer;
                    }
                    break;
                case "in":
                    if (i + 2 < words.length && isNumber(words[i + 1])) {
                        int n = Integer.parseInt(words[i + 1]);
                        String unit = words[i + 2].toLowerCase();
                        if (unit.startsWith("day")) {
                            date = today.plusDays(n);
                            i += 2;
                            continue outer;
                        } else if (unit.startsWith("week")) {
                            date = today.plusWeeks(n);
                            i += 2;
                            continue outer;
                        }
                    }
                    break;
                default:
                    break;
            }

            DayOfWeek day = parseDay(lower);
            if (day != null) {
                date = nextWeekday(day);
                continue;
            }
            if (looksLikeTime(lower)) {
                try {
                    time = parseTime(lower);
                    continue;
                } catch (DateTimeParseException | NumberFormatException e) {
                    // not a real time - treat the word as part of the title
                }
            }
            LocalDate dm = parseDayMonth(lower, today);
            if (dm != null) {
                date = dm;
                continue;
            }
            title.append(title.length() == 0 ? "" : " ").append(word);
        }

        if (title.length() == 0) {
            throw new InvalidTaskException("title", "The sentence only contained keywords - add a title too.");
        }
        if (time != null && date == null) {
            date = today;
        }
        Task t = Task.restore(0, title.toString(), "", category, priority, Status.PENDING,
                date, time, recurrence, LocalDateTime.now());
        t.getTags().addAll(tags);
        return t;
    }

    /** One-line explanation of what the parser understood (used as a live preview). */
    public static String preview(Task t) {
        StringBuilder sb = new StringBuilder("\u2192 ").append(t.getTitle());
        sb.append("  |  ").append(t.getPriority()).append("  |  ").append(t.getCategory());
        if (t.getDueDate() != null) {
            sb.append("  |  ").append(taskflow.util.DateUtil.friendly(t.getDueDate()));
            if (t.getDueTime() != null) {
                sb.append(" ").append(t.getDueTime());
            }
        }
        if (t.getRecurrence() != Recurrence.NONE) {
            sb.append("  |  ").append(t.getRecurrence());
        }
        return sb.toString();
    }

    private static boolean isNumber(String s) {
        if (s.isEmpty()) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) {         // Character wrapper class
                return false;
            }
        }
        return true;
    }

    private static boolean looksLikeTime(String s) {
        if (s.isEmpty() || !Character.isDigit(s.charAt(0))) {
            return false;
        }
        return s.endsWith("am") || s.endsWith("pm") || s.contains(":");
    }

    /** Understands 15/12 or 15-12 (day/month). A date already past moves to next year. */
    private static LocalDate parseDayMonth(String s, LocalDate today) {
        String[] parts = s.contains("/") ? s.split("/") : s.split("-");
        if (parts.length != 2 || !isNumber(parts[0]) || !isNumber(parts[1])) {
            return null;
        }
        try {
            LocalDate d = LocalDate.of(today.getYear(), Integer.parseInt(parts[1]), Integer.parseInt(parts[0]));
            return d.isBefore(today) ? d.plusYears(1) : d;
        } catch (DateTimeException e) {
            return null;
        }
    }
}

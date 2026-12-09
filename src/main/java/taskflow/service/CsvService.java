package taskflow.service;

import taskflow.exception.InvalidTaskException;
import taskflow.model.Category;
import taskflow.model.Priority;
import taskflow.model.Recurrence;
import taskflow.model.Status;
import taskflow.model.SubTask;
import taskflow.model.Task;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** File I/O: export / import CSV and a printable text report. Uses try-with-resources. */
public final class CsvService {

    private static final String HEADER =
            "title,notes,category,priority,status,due_date,due_time,recurrence,tags,created_at,completed_at,focus_minutes,subtasks";

    private CsvService() { }

    /** Result of an import: the good tasks and a list of problems (one message per bad line). */
    public static class ImportResult {
        public final List<Task> tasks = new ArrayList<>();
        public final List<String> errors = new ArrayList<>();
    }

    // ------------------------------------------------------------------ export

    public static void exportCsv(File file, List<Task> tasks) throws IOException {
        try (BufferedWriter out = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            out.write(HEADER);
            out.newLine();
            for (Task t : tasks) {
                out.write(toLine(t));
                out.newLine();
            }
        }
    }

    private static String toLine(Task t) {
        List<String> f = new ArrayList<>();
        f.add(t.getTitle());
        f.add(t.getNotes() == null ? "" : t.getNotes().replace("\r", "").replace("\n", "\\n"));
        f.add(t.getCategory().name());
        f.add(t.getPriority().name());
        f.add(t.getStatus().name());
        f.add(t.getDueDate() == null ? "" : t.getDueDate().toString());
        f.add(t.getDueTime() == null ? "" : t.getDueTime().toString());
        f.add(t.getRecurrence().name());
        f.add(String.join(";", t.getTags()));
        f.add(t.getCreatedAt().toString());
        f.add(t.getCompletedAt() == null ? "" : t.getCompletedAt().toString());
        f.add(String.valueOf(t.getFocusMinutes()));
        StringBuilder subs = new StringBuilder();
        for (SubTask s : t.getSubTasks()) {
            flatten(s, 0, subs);
        }
        f.add(subs.toString());
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < f.size(); i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(quote(f.get(i)));
        }
        return line.toString();
    }

    /** Recursion: writes a sub-task tree as depth~done~text entries separated by '|'. */
    private static void flatten(SubTask s, int depth, StringBuilder out) {
        if (out.length() > 0) {
            out.append('|');
        }
        out.append(depth).append('~').append(s.isDone() ? 1 : 0).append('~')
           .append(s.getText().replace("|", " ").replace("~", " "));
        for (SubTask child : s.getChildren()) {
            flatten(child, depth + 1, out);
        }
    }

    private static String quote(String s) {
        if (s.contains(",") || s.contains("\"")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    // ------------------------------------------------------------------ import

    public static ImportResult importCsv(File file) throws IOException {
        var result = new ImportResult();
        try (BufferedReader in = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            String line = in.readLine();            // header
            int number = 1;
            while ((line = in.readLine()) != null) {
                number++;
                if (line.trim().isEmpty()) {
                    continue;
                }
                try {
                    result.tasks.add(fromLine(line));
                } catch (InvalidTaskException | IllegalArgumentException | IndexOutOfBoundsException e) {
                    result.errors.add("Line " + number + ": " + e.getMessage());
                }
            }
        }
        return result;
    }

    private static Task fromLine(String line) throws InvalidTaskException {
        List<String> f = split(line);
        if (f.size() < 12) {
            throw new InvalidTaskException("csv", "expected at least 12 columns but found " + f.size());
        }
        Task t = Task.restore(0, f.get(0), f.get(1).replace("\\n", "\n"),
                Category.valueOf(f.get(2)), Priority.valueOf(f.get(3)), Status.valueOf(f.get(4)),
                f.get(5).isEmpty() ? null : LocalDate.parse(f.get(5)),
                f.get(6).isEmpty() ? null : LocalTime.parse(f.get(6)),
                Recurrence.valueOf(f.get(7)),
                f.get(9).isEmpty() ? LocalDateTime.now() : LocalDateTime.parse(f.get(9)));
        if (!f.get(8).isEmpty()) {
            for (String tag : f.get(8).split(";")) {
                t.getTags().add(tag);
            }
        }
        if (!f.get(10).isEmpty()) {
            t.setCompletedAt(LocalDateTime.parse(f.get(10)));
        }
        t.setFocusMinutes(Integer.parseInt(f.get(11)));
        if (f.size() > 12 && !f.get(12).isEmpty()) {
            rebuildSubTasks(t, f.get(12));
        }
        return t;
    }

    private static void rebuildSubTasks(Task t, String encoded) {
        List<SubTask> path = new ArrayList<>();           // path[d] = last node seen at depth d
        for (String entry : encoded.split("\\|")) {
            String[] p = entry.split("~", 3);
            int depth = Integer.parseInt(p[0]);
            SubTask node = new SubTask(p[2], "1".equals(p[1]));
            if (depth == 0) {
                t.getSubTasks().add(node);
            } else {
                path.get(depth - 1).addChild(node);
            }
            while (path.size() > depth) {
                path.remove(path.size() - 1);
            }
            path.add(node);
        }
    }

    /** Splits one CSV line; understands "quoted, fields" and doubled quotes. */
    static List<String> split(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        fields.add(cur.toString());
        return fields;
    }

    // ------------------------------------------------------------------ text report

    public static void exportReport(File file, List<Task> tasks, Stats s) throws IOException {
        try (BufferedWriter out = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            out.write("TASKFLOW - PRODUCTIVITY REPORT");
            out.newLine();
            out.write("Generated: " + LocalDateTime.now().withNano(0));
            out.newLine();
            out.write("=".repeat(60));
            out.newLine();
            out.write(String.format("Total %d | Done %d | In progress %d | To do %d | Overdue %d%n",
                    s.total, s.completed, s.inProgress, s.pending, s.overdue));
            out.write(String.format("Completion %.0f%% | Streak %d day(s) | Focus time %d min%n",
                    s.completionRate * 100, s.streakDays, s.focusMinutes));
            out.write("-".repeat(60));
            out.newLine();
            for (Task t : tasks) {
                out.write((t.isCompleted() ? "[x] " : "[ ] ") + t.describe());
                out.newLine();
            }
        }
    }
}

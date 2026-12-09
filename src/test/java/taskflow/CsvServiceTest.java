package taskflow;

import org.junit.jupiter.api.Test;
import taskflow.model.*;
import taskflow.service.CsvService;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvServiceTest {

    @Test
    void exportThenImportKeepsEverything() throws Exception {
        Task t = new Task("Title, with comma and \"quotes\"", Category.WORK, Priority.CRITICAL, LocalDate.of(2026, 12, 25));
        t.setNotes("line1\nline2");
        t.getTags().add("x");
        SubTask s = new SubTask("parent", true);
        s.addChild(new SubTask("child"));
        t.getSubTasks().add(s);
        File f = File.createTempFile("tasks", ".csv");
        f.deleteOnExit();
        CsvService.exportCsv(f, List.of(t));

        CsvService.ImportResult r = CsvService.importCsv(f);
        assertTrue(r.errors.isEmpty());
        Task back = r.tasks.get(0);
        assertEquals(t.getTitle(), back.getTitle());
        assertEquals("line1\nline2", back.getNotes());
        assertEquals(Priority.CRITICAL, back.getPriority());
        assertEquals(2, back.totalSubTasks());
        assertEquals(1, back.doneSubTasks());
    }

    @Test
    void badLinesAreReportedNotFatal() throws Exception {
        File f = File.createTempFile("bad", ".csv");
        f.deleteOnExit();
        Files.writeString(f.toPath(), "header\nonly,three,columns\n");
        CsvService.ImportResult r = CsvService.importCsv(f);
        assertEquals(0, r.tasks.size());
        assertEquals(1, r.errors.size());
    }
}

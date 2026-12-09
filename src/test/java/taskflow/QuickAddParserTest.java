package taskflow;

import org.junit.jupiter.api.Test;
import taskflow.exception.InvalidTaskException;
import taskflow.model.Category;
import taskflow.model.Priority;
import taskflow.model.Recurrence;
import taskflow.model.Task;
import taskflow.service.QuickAddParser;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class QuickAddParserTest {

    @Test
    void parsesPriorityCategoryTagsDateAndTime() throws Exception {
        Task t = QuickAddParser.parse("Submit AAT report tomorrow 6pm !high #study @java");
        assertEquals("Submit AAT report", t.getTitle());
        assertEquals(Priority.HIGH, t.getPriority());
        assertEquals(Category.STUDY, t.getCategory());
        assertEquals(LocalDate.now().plusDays(1), t.getDueDate());
        assertEquals(LocalTime.of(18, 0), t.getDueTime());
        assertTrue(t.getTags().contains("java"));
    }

    @Test
    void understandsRecurrenceAndRelativeDates() throws Exception {
        Task t = QuickAddParser.parse("Water plants every daily in 3 days");
        assertEquals(Recurrence.DAILY, t.getRecurrence());
        assertEquals(LocalDate.now().plusDays(3), t.getDueDate());
        assertEquals("Water plants", t.getTitle());
    }

    @Test
    void timeWithoutDateMeansToday() throws Exception {
        Task t = QuickAddParser.parse("Call mom 18:30");
        assertEquals(LocalDate.now(), t.getDueDate());
        assertEquals(LocalTime.of(18, 30), t.getDueTime());
    }

    @Test
    void emptyInputThrowsCheckedException() {
        assertThrows(InvalidTaskException.class, () -> QuickAddParser.parse("   "));
    }

    @Test
    void onlyKeywordsIsRejected() {
        assertThrows(InvalidTaskException.class, () -> QuickAddParser.parse("tomorrow !high"));
    }

    @Test
    void unknownCategoryStaysInTitle() throws Exception {
        Task t = QuickAddParser.parse("Fix issue #123");
        assertEquals("Fix issue #123", t.getTitle());
    }
}

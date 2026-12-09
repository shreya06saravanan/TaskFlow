package taskflow;

import org.junit.jupiter.api.*;
import taskflow.db.DatabaseManager;
import taskflow.db.JdbcTaskRepository;
import taskflow.exception.DatabaseException;
import taskflow.model.*;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JdbcTaskRepositoryTest {

    private File dbFile;
    private JdbcTaskRepository repo;

    @BeforeEach
    void setUp() throws Exception {
        dbFile = File.createTempFile("taskflow-test", ".db");
        DatabaseManager db = DatabaseManager.configure("jdbc:sqlite:" + dbFile.getAbsolutePath());
        db.initialise();
        repo = new JdbcTaskRepository(db);
    }

    @AfterEach
    void tearDown() {
        dbFile.delete();
    }

    @Test
    void createReadUpdateDelete() throws Exception {
        Task t = new Task("Write report", Category.STUDY, Priority.HIGH, LocalDate.of(2026, 12, 20));
        t.setNotes("with 'quotes' and ; semicolons");           // parameterised query handles these safely
        t.getTags().add("aat");
        repo.save(t);
        assertTrue(t.getId() > 0);

        Task loaded = repo.findById(t.getId()).orElseThrow();
        assertEquals("Write report", loaded.getTitle());
        assertEquals(Priority.HIGH, loaded.getPriority());
        assertEquals("with 'quotes' and ; semicolons", loaded.getNotes());
        assertEquals(List.of("aat"), loaded.getTags());

        loaded.setTitle("Write final report");
        loaded.setStatus(Status.IN_PROGRESS);
        repo.update(loaded);
        assertEquals("Write final report", repo.findById(t.getId()).get().getTitle());
        assertEquals(Status.IN_PROGRESS, repo.findById(t.getId()).get().getStatus());

        assertTrue(repo.deleteById(t.getId()));
        assertEquals(Optional.empty(), repo.findById(t.getId()));
        assertFalse(repo.deleteById(t.getId()));
    }

    @Test
    void subTaskTreeSurvivesRoundTrip() throws Exception {
        Task t = new Task("tree");
        SubTask a = new SubTask("a", true);
        a.addChild(new SubTask("a1"));
        a.getChildren().get(0).addChild(new SubTask("a1x", true));
        t.getSubTasks().add(a);
        t.getSubTasks().add(new SubTask("b"));
        repo.save(t);

        Task loaded = repo.findById(t.getId()).orElseThrow();
        assertEquals(4, loaded.totalSubTasks());
        assertEquals(2, loaded.doneSubTasks());
        assertEquals("a1x", loaded.getSubTasks().get(0).getChildren().get(0).getChildren().get(0).getText());
    }

    @Test
    void recurringTaskKeepsItsType() throws Exception {
        Task t = Task.restore(0, "gym", "", Category.HEALTH, Priority.LOW, Status.PENDING, null, null,
                Recurrence.WEEKLY, java.time.LocalDateTime.now());
        repo.save(t);
        assertTrue(repo.findById(t.getId()).get() instanceof RecurringTask);
    }

    @Test
    void failedBatchIsRolledBackCompletely() {
        List<Task> batch = new ArrayList<>();
        batch.add(new Task("good 1"));
        Task bad = new Task("will fail");
        bad.setTitle(null);                                       // violates NOT NULL -> SQLException
        batch.add(bad);
        batch.add(new Task("good 2"));
        assertThrows(DatabaseException.class, () -> repo.saveAll(batch));
        assertDoesNotThrow(() -> assertEquals(0, repo.count()));  // rollback: even "good 1" was undone
    }

    @Test
    void saveAllCommitsEverything() throws Exception {
        List<Task> batch = List.of(new Task("one"), new Task("two"), new Task("three"));
        assertEquals(3, repo.saveAll(batch));
        assertEquals(3, repo.count());
    }

    @Test
    void missingDriverOrBadPathRaisesDatabaseException() {
        DatabaseManager bad = DatabaseManager.configure("jdbc:sqlite:/no/such/folder/x.db");
        assertThrows(DatabaseException.class, bad::initialise);
    }
}

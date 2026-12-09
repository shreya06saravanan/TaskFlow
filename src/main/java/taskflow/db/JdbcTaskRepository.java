package taskflow.db;

import taskflow.exception.DatabaseException;
import taskflow.model.Category;
import taskflow.model.Priority;
import taskflow.model.Recurrence;
import taskflow.model.Status;
import taskflow.model.SubTask;
import taskflow.model.Task;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * JDBC implementation of the CRUD operations (Module IV).
 *  - PreparedStatement with ? placeholders (parameterised queries, no SQL injection)
 *  - ResultSet to read rows
 *  - try-with-resources so connections are always closed
 *  - transactions: setAutoCommit(false), commit() and rollback()
 */
public class JdbcTaskRepository implements Repository<Task, Integer> {

    private static final String COLUMNS =
            "title, notes, category, priority, status, due_date, due_time, recurrence, tags, created_at, completed_at, focus_minutes";
    private static final String INSERT = "INSERT INTO tasks(" + COLUMNS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
    private static final String INSERT_WITH_ID = "INSERT INTO tasks(id, " + COLUMNS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)";
    private static final String UPDATE = "UPDATE tasks SET title=?, notes=?, category=?, priority=?, status=?, "
            + "due_date=?, due_time=?, recurrence=?, tags=?, created_at=?, completed_at=?, focus_minutes=? WHERE id=?";

    private final DatabaseManager db;

    public JdbcTaskRepository(DatabaseManager db) {
        this.db = db;
    }

    /** A piece of SQL work that runs inside a transaction (functional interface). */
    @FunctionalInterface
    private interface SqlWork {
        void run(Connection con) throws SQLException;
    }

    /**
     * Runs the work inside a transaction: commit when everything worked,
     * rollback when any statement fails.
     */
    private void inTransaction(SqlWork work) throws DatabaseException {
        try (Connection con = db.getConnection()) {
            try {
                con.setAutoCommit(false);
                work.run(con);
                con.commit();
            } catch (SQLException e) {
                try {
                    con.rollback();                      // undo every change made so far
                } catch (SQLException rollbackError) {   // nested try / catch
                    e.addSuppressed(rollbackError);
                }
                throw new DatabaseException("Database error (rolled back): " + e.getMessage(), e);
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Database error: " + e.getMessage(), e);
        }
    }

    // ---------------------------------------------------------------- Create

    @Override
    public Task save(Task task) throws DatabaseException {
        inTransaction(con -> insertTask(con, task));
        return task;
    }

    @Override
    public int saveAll(List<Task> tasks) throws DatabaseException {
        inTransaction(con -> {
            for (Task t : tasks) {
                insertTask(con, t);
            }
        });
        return tasks.size();
    }

    private void insertTask(Connection con, Task task) throws SQLException {
        boolean explicitId = task.getId() > 0;       // undo/redo re-inserts with the old id
        String sql = explicitId ? INSERT_WITH_ID : INSERT;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            int next = 1;
            if (explicitId) {
                ps.setInt(next++, task.getId());
            }
            bind(ps, task, next);
            ps.executeUpdate();
        }
        if (!explicitId) {
            task.setId(lastInsertId(con));
        }
        insertSubTasks(con, task.getId(), 0, task.getSubTasks());
    }

    /** Recursion: stores a tree of sub-tasks; children receive their parent's generated id. */
    private void insertSubTasks(Connection con, int taskId, int parentId, List<SubTask> list) throws SQLException {
        String sql = "INSERT INTO subtasks(task_id, parent_id, text, done) VALUES (?,?,?,?)";
        for (SubTask s : list) {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, taskId);
                ps.setInt(2, parentId);
                ps.setString(3, s.getText());
                ps.setInt(4, s.isDone() ? 1 : 0);
                ps.executeUpdate();
            }
            int newId = lastInsertId(con);
            insertSubTasks(con, taskId, newId, s.getChildren());
        }
    }

    /** Reads the id SQLite generated for the row inserted last on this connection. */
    private int lastInsertId(Connection con) throws SQLException {
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private int bind(PreparedStatement ps, Task t, int i) throws SQLException {
        ps.setString(i++, t.getTitle());
        ps.setString(i++, t.getNotes());
        ps.setString(i++, t.getCategory().name());
        ps.setString(i++, t.getPriority().name());
        ps.setString(i++, t.getStatus().name());
        ps.setString(i++, t.getDueDate() == null ? null : t.getDueDate().toString());
        ps.setString(i++, t.getDueTime() == null ? null : t.getDueTime().toString());
        ps.setString(i++, t.getRecurrence().name());
        ps.setString(i++, String.join(",", t.getTags()));
        ps.setString(i++, t.getCreatedAt().toString());
        ps.setString(i++, t.getCompletedAt() == null ? null : t.getCompletedAt().toString());
        ps.setInt(i++, t.getFocusMinutes());
        return i;
    }

    // ---------------------------------------------------------------- Read

    @Override
    public List<Task> findAll() throws DatabaseException {
        List<Task> result = new ArrayList<>();
        try (Connection con = db.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM tasks ORDER BY id")) {
            while (rs.next()) {
                Task t = mapRow(rs);
                t.getSubTasks().addAll(loadSubTasks(con, t.getId()));
                result.add(t);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not read tasks: " + e.getMessage(), e);
        }
        return result;
    }

    @Override
    public Optional<Task> findById(Integer id) throws DatabaseException {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM tasks WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Task t = mapRow(rs);
                    t.getSubTasks().addAll(loadSubTasks(con, id));
                    return Optional.of(t);
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not read task " + id + ": " + e.getMessage(), e);
        }
        return Optional.empty();
    }

    /** Converts the current row of the ResultSet into a Task object. */
    private Task mapRow(ResultSet rs) throws SQLException {
        String dueDate = rs.getString("due_date");
        String dueTime = rs.getString("due_time");
        String completed = rs.getString("completed_at");
        Task t = Task.restore(
                rs.getInt("id"),
                rs.getString("title"),
                rs.getString("notes"),
                enumOr(Category.class, rs.getString("category"), Category.OTHER),
                enumOr(Priority.class, rs.getString("priority"), Priority.MEDIUM),
                enumOr(Status.class, rs.getString("status"), Status.PENDING),
                dueDate == null ? null : LocalDate.parse(dueDate),
                dueTime == null ? null : LocalTime.parse(dueTime),
                enumOr(Recurrence.class, rs.getString("recurrence"), Recurrence.NONE),
                LocalDateTime.parse(rs.getString("created_at")));
        if (completed != null) {
            t.setCompletedAt(LocalDateTime.parse(completed));
        }
        t.setFocusMinutes(rs.getInt("focus_minutes"));
        String tags = rs.getString("tags");
        if (tags != null && !tags.isEmpty()) {
            for (String tag : tags.split(",")) {
                t.getTags().add(tag);
            }
        }
        return t;
    }

    /** Generic method: Enum.valueOf with a safe default. */
    private static <E extends Enum<E>> E enumOr(Class<E> type, String text, E fallback) {
        try {
            return Enum.valueOf(type, text);
        } catch (IllegalArgumentException | NullPointerException e) {   // multi-catch
            return fallback;
        }
    }

    /** Rebuilds the sub-task tree from the flat rows (id, parent_id). */
    private List<SubTask> loadSubTasks(Connection con, int taskId) throws SQLException {
        List<SubTask> roots = new ArrayList<>();
        Map<Integer, SubTask> byId = new HashMap<>();
        String sql = "SELECT id, parent_id, text, done FROM subtasks WHERE task_id = ? ORDER BY id";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, taskId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SubTask s = new SubTask(rs.getString("text"), rs.getInt("done") == 1);
                    byId.put(rs.getInt("id"), s);
                    SubTask parent = byId.get(rs.getInt("parent_id"));
                    if (parent == null) {
                        roots.add(s);
                    } else {
                        parent.addChild(s);
                    }
                }
            }
        }
        return roots;
    }

    // ---------------------------------------------------------------- Update

    @Override
    public void update(Task task) throws DatabaseException {
        inTransaction(con -> {
            int rows;
            try (PreparedStatement ps = con.prepareStatement(UPDATE)) {
                int next = bind(ps, task, 1);
                ps.setInt(next, task.getId());
                rows = ps.executeUpdate();
            }
            if (rows == 0) {
                throw new SQLException("task " + task.getId() + " does not exist");
            }
            deleteSubTasks(con, task.getId());
            insertSubTasks(con, task.getId(), 0, task.getSubTasks());
        });
    }

    // ---------------------------------------------------------------- Delete

    @Override
    public boolean deleteById(Integer id) throws DatabaseException {
        int[] affected = new int[1];
        inTransaction(con -> {
            deleteSubTasks(con, id);
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM tasks WHERE id = ?")) {
                ps.setInt(1, id);
                affected[0] = ps.executeUpdate();
            }
        });
        return affected[0] > 0;
    }

    private void deleteSubTasks(Connection con, int taskId) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("DELETE FROM subtasks WHERE task_id = ?")) {
            ps.setInt(1, taskId);
            ps.executeUpdate();
        }
    }

    @Override
    public String name() {
        return "SQLite database";
    }
}

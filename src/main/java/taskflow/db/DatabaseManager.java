package taskflow.db;

import taskflow.exception.DatabaseException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * JDBC architecture (Module IV): Application -> DriverManager -> JDBC driver -> database.
 * This class is a singleton: only one instance exists and it hands out Connection objects.
 */
public final class DatabaseManager {

    public static final String DEFAULT_URL = "jdbc:sqlite:taskflow.db";
    private static final String DRIVER = "org.sqlite.JDBC";

    private static DatabaseManager instance;
    private final String url;

    private DatabaseManager(String url) {
        this.url = url;
    }

    /** Lazily creates the single instance (synchronized: safe when called from many threads). */
    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager(DEFAULT_URL);
        }
        return instance;
    }

    /** Lets tests point the singleton to another database file. */
    public static synchronized DatabaseManager configure(String url) {
        instance = new DatabaseManager(url);
        return instance;
    }

    /** Loads the driver and opens a Connection using DriverManager. */
    public Connection getConnection() throws DatabaseException {
        try {
            Class.forName(DRIVER);
            return DriverManager.getConnection(url);
        } catch (ClassNotFoundException e) {
            throw new DatabaseException("SQLite JDBC driver (sqlite-jdbc jar) was not found on the classpath.", e);
        } catch (SQLException e) {
            throw new DatabaseException("Could not open the database: " + e.getMessage(), e);
        }
    }

    /** Creates the two tables when they do not exist yet. */
    public void initialise() throws DatabaseException {
        String tasks = "CREATE TABLE IF NOT EXISTS tasks ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT NOT NULL,"
                + "notes TEXT,"
                + "category TEXT NOT NULL,"
                + "priority TEXT NOT NULL,"
                + "status TEXT NOT NULL,"
                + "due_date TEXT,"
                + "due_time TEXT,"
                + "recurrence TEXT NOT NULL,"
                + "tags TEXT,"
                + "created_at TEXT NOT NULL,"
                + "completed_at TEXT,"
                + "focus_minutes INTEGER DEFAULT 0)";
        String subtasks = "CREATE TABLE IF NOT EXISTS subtasks ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "task_id INTEGER NOT NULL,"
                + "parent_id INTEGER NOT NULL DEFAULT 0,"
                + "text TEXT NOT NULL,"
                + "done INTEGER NOT NULL DEFAULT 0)";
        // try-with-resources closes Connection and Statement automatically
        try (Connection con = getConnection(); Statement st = con.createStatement()) {
            st.execute(tasks);
            st.execute(subtasks);
        } catch (SQLException e) {
            throw new DatabaseException("Could not create tables: " + e.getMessage(), e);
        }
    }

    public String getUrl() {
        return url;
    }
}

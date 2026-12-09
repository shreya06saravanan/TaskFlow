package taskflow.db;

import taskflow.exception.DatabaseException;

import java.util.List;
import java.util.Optional;

/**
 * Generic interface (Module III - Generics). T is the entity type, ID the key type.
 * The TaskManager talks only to this interface, so the data can live in a SQLite
 * database (JdbcTaskRepository) or in memory (InMemoryRepository) without any change.
 */
public interface Repository<T, ID> {

    T save(T item) throws DatabaseException;

    void update(T item) throws DatabaseException;

    boolean deleteById(ID id) throws DatabaseException;

    Optional<T> findById(ID id) throws DatabaseException;

    List<T> findAll() throws DatabaseException;

    /** Saves many items in ONE transaction: either all are stored or none. */
    int saveAll(List<T> items) throws DatabaseException;

    /** default method */
    default int count() throws DatabaseException {
        return findAll().size();
    }

    /** static generic method */
    static <E> boolean isNullOrEmpty(List<E> list) {
        return list == null || list.isEmpty();
    }

    /** Short text for the status bar, e.g. "SQLite database". */
    String name();
}

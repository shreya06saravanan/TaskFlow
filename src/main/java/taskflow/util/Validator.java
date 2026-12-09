package taskflow.util;

import taskflow.exception.InvalidTaskException;
import taskflow.model.Task;

/** Central place for input rules; throws InvalidTaskException (checked) on failure. */
public final class Validator {

    public static final int MAX_TITLE = 100;

    private Validator() { }

    public static void validate(Task task) throws InvalidTaskException {
        String title = task.getTitle();
        if (title == null || title.trim().isEmpty()) {
            throw new InvalidTaskException("title", "Please type a title for the task.");
        }
        if (title.length() > MAX_TITLE) {
            throw new InvalidTaskException("title", "Title is too long (max " + MAX_TITLE + " characters).");
        }
        if (task.getDueTime() != null && task.getDueDate() == null) {
            throw new InvalidTaskException("due", "A due time needs a due date as well.");
        }
        for (String tag : task.getTags()) {
            if (tag.contains(",") || tag.contains(" ")) {
                throw new InvalidTaskException("tags", "Tags cannot contain spaces or commas: " + tag);
            }
        }
    }
}

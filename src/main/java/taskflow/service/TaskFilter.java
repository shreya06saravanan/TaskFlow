package taskflow.service;

import taskflow.model.Category;
import taskflow.model.Priority;
import taskflow.model.Task;

import java.time.LocalDate;

/** Holds the current search / filter choices of the user and tests tasks against them. */
public class TaskFilter {

    private SmartList smartList = SmartList.ALL;
    private Category category;          // null = every category
    private Priority priority;          // null = every priority
    private String search = "";
    private boolean hideCompleted;

    public boolean matches(Task t) {
        if (!smartList.matches(t, LocalDate.now())) {
            return false;
        }
        if (category != null && t.getCategory() != category) {
            return false;
        }
        if (priority != null && t.getPriority() != priority) {
            return false;
        }
        if (hideCompleted && t.isCompleted() && smartList != SmartList.COMPLETED) {
            return false;
        }
        if (!search.isEmpty()) {
            String q = search.toLowerCase();
            boolean hit = t.getTitle().toLowerCase().contains(q)
                    || (t.getNotes() != null && t.getNotes().toLowerCase().contains(q))
                    || t.getCategory().getLabel().toLowerCase().contains(q);
            for (String tag : t.getTags()) {          // for-each over the tag list
                hit = hit || tag.toLowerCase().contains(q);
            }
            return hit;
        }
        return true;
    }

    public SmartList getSmartList() { return smartList; }
    public void setSmartList(SmartList smartList) { this.smartList = smartList; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public String getSearch() { return search; }
    public void setSearch(String search) { this.search = search == null ? "" : search.trim(); }
    public boolean isHideCompleted() { return hideCompleted; }
    public void setHideCompleted(boolean hideCompleted) { this.hideCompleted = hideCompleted; }
}

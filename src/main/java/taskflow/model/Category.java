package taskflow.model;

/** Enumeration of task categories; each has a display label and a colour. */
public enum Category {
    WORK("Work", "#3F51B5"),
    STUDY("Study", "#00897B"),
    PERSONAL("Personal", "#8E24AA"),
    HEALTH("Health", "#D81B60"),
    FINANCE("Finance", "#6D4C41"),
    SHOPPING("Shopping", "#F4511E"),
    OTHER("Other", "#607D8B");

    private final String label;
    private final String hex;

    Category(String label, String hex) {
        this.label = label;
        this.hex = hex;
    }

    public String getLabel() { return label; }
    public String getHex() { return hex; }

    /** Matches "study", "stu" or "STUDY" (at least 3 letters for a prefix match). */
    public static Category fromText(String text) {
        if (text == null || text.length() < 3) {
            return null;
        }
        String t = text.trim().toLowerCase();
        for (Category c : values()) {
            if (c.name().toLowerCase().startsWith(t)) {
                return c;
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return label;
    }
}

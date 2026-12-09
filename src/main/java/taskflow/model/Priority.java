package taskflow.model;

/**
 * Enumeration (Module V) describing how important a task is.
 * Each constant carries a label, a numeric weight and a colour (hex string),
 * so an enum behaves like a full class with fields, a constructor and methods.
 */
public enum Priority {
    LOW("Low", 1, "#43A047"),
    MEDIUM("Medium", 2, "#FFB300"),
    HIGH("High", 3, "#FB8C00"),
    CRITICAL("Critical", 4, "#E53935");

    private final String label;
    private final int weight;
    private final String hex;

    Priority(String label, int weight, String hex) {
        this.label = label;
        this.weight = weight;
        this.hex = hex;
    }

    public String getLabel() { return label; }
    public int getWeight() { return weight; }
    public String getHex() { return hex; }

    /**
     * Converts free text such as "h", "high" or "CRITICAL" into a Priority.
     * Uses values() to walk over every constant and valueOf() as a fast path.
     *
     * @return the matching priority, or null when the text means nothing
     */
    public static Priority fromText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Priority.valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            // not an exact constant name - fall through to the prefix match
        }
        String t = text.trim().toLowerCase();
        for (Priority p : values()) {
            if (p.name().toLowerCase().startsWith(t)) {
                return p;
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return label;
    }
}

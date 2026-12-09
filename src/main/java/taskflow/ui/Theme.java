package taskflow.ui;

import javafx.scene.paint.Color;

/** Colour themes. The whole interface is coloured from these values in Java code (no CSS). */
public enum Theme {
    OCEAN("Ocean", "#1E88E5", "#0B3C6D", "#E3F2FD"),
    SUNSET("Sunset", "#F4511E", "#7F2A0F", "#FBE9E7"),
    FOREST("Forest", "#2E9E5B", "#14452A", "#E4F5EA"),
    VIOLET("Violet", "#7E57C2", "#3B2273", "#EDE7F6"),
    SLATE("Slate", "#546E7A", "#1F2D34", "#ECEFF1");

    private final String label;
    private final Color primary;
    private final Color dark;
    private final Color tint;

    Theme(String label, String primary, String dark, String tint) {
        this.label = label;
        this.primary = Color.web(primary);
        this.dark = Color.web(dark);
        this.tint = Color.web(tint);
    }

    public String getLabel() { return label; }
    public Color getPrimary() { return primary; }
    public Color getDark() { return dark; }
    public Color getTint() { return tint; }

    public static Theme fromName(String name) {
        for (Theme t : values()) {
            if (t.name().equalsIgnoreCase(name)) {
                return t;
            }
        }
        return OCEAN;
    }

    @Override
    public String toString() {
        return label;
    }
}

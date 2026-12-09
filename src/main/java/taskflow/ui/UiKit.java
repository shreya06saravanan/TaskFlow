package taskflow.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Factory of styled controls. Every colour, font, border and shadow is created with JavaFX
 * API calls (Background, Border, DropShadow ...) - no CSS or other web technology is used.
 * Many methods are OVERLOADED (button(text) / button(text, colour)).
 */
public final class UiKit {

    public static final Color TEXT = Color.web("#1F2933");
    public static final Color MUTED = Color.web("#6B7785");
    public static final Color PAGE = Color.web("#F3F5F8");
    public static final Color LINE = Color.web("#DDE2E8");
    public static final Color DANGER = Color.web("#D32F2F");
    public static final Color SUCCESS = Color.web("#2E9E5B");

    private static Theme theme = Theme.OCEAN;

    private UiKit() { }

    public static Theme theme() { return theme; }

    public static void setTheme(Theme t) { theme = t; }

    // ------------------------------------------------------------------ primitives

    public static Color color(String hex) {
        return Color.web(hex);
    }

    public static Font font(double size) {
        return Font.font("System", size);
    }

    public static Font bold(double size) {
        return Font.font("System", FontWeight.BOLD, size);
    }

    public static Background fill(Color c, double radius) {
        return new Background(new BackgroundFill(c, new CornerRadii(radius), Insets.EMPTY));
    }

    public static Border outline(Color c, double radius, double width) {
        return new Border(new BorderStroke(c, BorderStrokeStyle.SOLID, new CornerRadii(radius), new BorderWidths(width)));
    }

    /** A border that is drawn on the left edge only (used as a coloured priority stripe). */
    public static Border leftStripe(Color c, double width) {
        return new Border(new BorderStroke(Color.TRANSPARENT, Color.TRANSPARENT, Color.TRANSPARENT, c,
                BorderStrokeStyle.SOLID, BorderStrokeStyle.SOLID, BorderStrokeStyle.SOLID, BorderStrokeStyle.SOLID,
                CornerRadii.EMPTY, new BorderWidths(0, 0, 0, width), Insets.EMPTY));
    }

    public static Color alpha(Color c, double opacity) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), opacity);
    }

    public static Color darker(Color c) {
        return c.deriveColor(0, 1, 0.85, 1);
    }

    // ------------------------------------------------------------------ labels

    public static Label label(String text, double size, boolean bold, Color color) {
        Label l = new Label(text);
        l.setFont(bold ? bold(size) : font(size));
        l.setTextFill(color);
        return l;
    }

    public static Label label(String text) {
        return label(text, 13, false, TEXT);
    }

    public static Label heading(String text) {
        return label(text, 18, true, TEXT);
    }

    public static Label muted(String text) {
        return label(text, 12, false, MUTED);
    }

    /** Small rounded "pill" with a tinted background. */
    public static Label chip(String text, Color c) {
        Label l = label(text, 11, true, c);
        l.setPadding(new Insets(1, 8, 1, 8));
        l.setBackground(fill(alpha(c, 0.14), 10));
        return l;
    }

    // ------------------------------------------------------------------ buttons

    public static Button button(String text) {
        return button(text, theme.getPrimary());
    }

    public static Button button(String text, Color base) {
        Button b = new Button(text);
        b.setFont(bold(12));
        b.setTextFill(Color.WHITE);
        b.setPadding(new Insets(7, 14, 7, 14));
        b.setCursor(Cursor.HAND);
        b.setBackground(fill(base, 7));
        b.setOnMouseEntered(e -> b.setBackground(fill(darker(base), 7)));
        b.setOnMouseExited(e -> b.setBackground(fill(base, 7)));
        return b;
    }

    /** Outlined button for secondary actions. */
    public static Button ghost(String text) {
        Color base = theme.getPrimary();
        Button b = new Button(text);
        b.setFont(bold(12));
        b.setTextFill(base);
        b.setPadding(new Insets(6, 12, 6, 12));
        b.setCursor(Cursor.HAND);
        b.setBackground(fill(Color.WHITE, 7));
        b.setBorder(outline(alpha(base, 0.6), 7, 1));
        b.setOnMouseEntered(e -> b.setBackground(fill(theme.getTint(), 7)));
        b.setOnMouseExited(e -> b.setBackground(fill(Color.WHITE, 7)));
        return b;
    }

    // ------------------------------------------------------------------ containers

    /** White rounded card with a soft shadow. */
    public static VBox card(double spacing) {
        VBox box = new VBox(spacing);
        box.setPadding(new Insets(14));
        box.setBackground(fill(Color.WHITE, 12));
        box.setBorder(outline(LINE, 12, 1));
        box.setEffect(new DropShadow(8, 0, 2, alpha(Color.BLACK, 0.07)));
        return box;
    }

    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    public static HBox row(double spacing, javafx.scene.Node... nodes) {
        HBox box = new HBox(spacing, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }
}

package taskflow.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/** Remembers the chosen theme and reminder settings between runs in taskflow.properties. */
public class SettingsStore {

    private static final Path FILE = Paths.get("taskflow.properties");
    private final Properties props = new Properties();

    public SettingsStore() {
        if (Files.exists(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) {
                props.load(in);
            } catch (IOException e) {
                System.err.println("Could not read settings: " + e.getMessage());
            }
        }
    }

    public String get(String key, String fallback) {
        return props.getProperty(key, fallback);
    }

    public int getInt(String key, int fallback) {
        try {
            return Integer.parseInt(props.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** Uses the wrapper class Boolean to turn stored text into a flag. */
    public boolean getBoolean(String key, boolean fallback) {
        Boolean value = Boolean.valueOf(props.getProperty(key, String.valueOf(fallback)));   // autoboxing
        return value;                                                                         // auto-unboxing
    }

    public void set(String key, String value) {
        props.setProperty(key, value);
        try (OutputStream out = Files.newOutputStream(FILE)) {
            props.store(out, "TaskFlow settings");
        } catch (IOException e) {
            System.err.println("Could not save settings: " + e.getMessage());
        }
    }
}

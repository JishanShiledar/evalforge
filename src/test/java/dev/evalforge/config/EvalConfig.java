package dev.evalforge.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/**
 * Settings from src/test/resources/eval.properties.
 * A system property with the same name wins, so anything can be changed with -D on the command line.
 */
public class EvalConfig {

    public enum Mode { REPLAY, LIVE, RECORD }

    private final Properties properties = new Properties();

    public EvalConfig() {
        try (InputStream in = getClass().getResourceAsStream("/eval.properties")) {
            properties.load(in);
        } catch (IOException | NullPointerException e) {
            throw new IllegalStateException("eval.properties not found on the classpath", e);
        }
    }

    public String get(String key) {
        String value = System.getProperty(key);
        if (value == null || value.isBlank()) {
            value = properties.getProperty(key);
        }
        if (value == null) {
            throw new IllegalStateException("Missing setting: " + key);
        }
        return value.trim();
    }

    public int getInt(String key) {
        return Integer.parseInt(get(key));
    }

    public double getDouble(String key) {
        return Double.parseDouble(get(key));
    }

    public List<String> getList(String key) {
        return Arrays.stream(get(key).split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public Mode mode() {
        return Mode.valueOf(get("eval.mode").toUpperCase());
    }

    public boolean callsRealApi() {
        return mode() != Mode.REPLAY;
    }

    public String baseUrl() {
        return get("eval.baseUrl").replaceAll("/+$", "");
    }

    public List<String> promptVersions() {
        return getList("eval.promptVersions");
    }

    public String gatedVersion() {
        return get("eval.gatedVersion");
    }
}

package com.ebookconverter.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.*;
import java.util.HashMap;
import java.util.Map;

/**
 * Application configuration backed by a JSON file in the user's home directory.
 */
public class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    private static final String CONFIG_DIR  = System.getProperty("user.home") + "/.ebookconverter";
    private static final String CONFIG_FILE = CONFIG_DIR + "/settings.json";

    // Settings with defaults
    private boolean darkMode = false;
    private boolean autoRepair = true;
    private boolean autoValidate = true;
    private boolean resumeOnStartup = true;
    private int threadCount = Math.max(2, Runtime.getRuntime().availableProcessors() / 2);
    private String tempDirectory = System.getProperty("java.io.tmpdir") + "/ebookconverter";
    private String outputDirectory = System.getProperty("user.home") + "/Documents/EbookOutput";
    private String calibrePath = "";
    private String tesseractPath = "";
    private int historyRetentionDays = 90;
    private long maxInMemoryFileSizeMb = 512;
    private String defaultOutputFormat = "EPUB3";
    private String appVersion = "1.0.0";

    private final ObjectMapper mapper;

    public AppConfig() {
        mapper = new ObjectMapper();
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        mapper.findAndRegisterModules();
    }

    public void load() {
        Path configFile = Path.of(CONFIG_FILE);
        if (!Files.exists(configFile)) {
            log.info("No config file found, using defaults");
            save();
            return;
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> settings = mapper.readValue(configFile.toFile(), Map.class);
            darkMode             = getBool(settings, "darkMode", darkMode);
            autoRepair           = getBool(settings, "autoRepair", autoRepair);
            autoValidate         = getBool(settings, "autoValidate", autoValidate);
            resumeOnStartup      = getBool(settings, "resumeOnStartup", resumeOnStartup);
            threadCount          = getInt(settings, "threadCount", threadCount);
            tempDirectory        = getString(settings, "tempDirectory", tempDirectory);
            outputDirectory      = getString(settings, "outputDirectory", outputDirectory);
            calibrePath          = getString(settings, "calibrePath", calibrePath);
            tesseractPath        = getString(settings, "tesseractPath", tesseractPath);
            historyRetentionDays = getInt(settings, "historyRetentionDays", historyRetentionDays);
            maxInMemoryFileSizeMb = getLong(settings, "maxInMemoryFileSizeMb", maxInMemoryFileSizeMb);
            defaultOutputFormat  = getString(settings, "defaultOutputFormat", defaultOutputFormat);
            log.info("Configuration loaded from {}", configFile);
        } catch (IOException e) {
            log.warn("Failed to load config, using defaults: {}", e.getMessage());
        }
    }

    public void save() {
        try {
            Files.createDirectories(Path.of(CONFIG_DIR));
            Map<String, Object> settings = new HashMap<>();
            settings.put("darkMode", darkMode);
            settings.put("autoRepair", autoRepair);
            settings.put("autoValidate", autoValidate);
            settings.put("resumeOnStartup", resumeOnStartup);
            settings.put("threadCount", threadCount);
            settings.put("tempDirectory", tempDirectory);
            settings.put("outputDirectory", outputDirectory);
            settings.put("calibrePath", calibrePath);
            settings.put("tesseractPath", tesseractPath);
            settings.put("historyRetentionDays", historyRetentionDays);
            settings.put("maxInMemoryFileSizeMb", maxInMemoryFileSizeMb);
            settings.put("defaultOutputFormat", defaultOutputFormat);
            settings.put("appVersion", appVersion);
            mapper.writeValue(Path.of(CONFIG_FILE).toFile(), settings);
            log.debug("Configuration saved to {}", CONFIG_FILE);
        } catch (IOException e) {
            log.error("Failed to save config: {}", e.getMessage());
        }
    }

    public void resetToDefaults() {
        darkMode = false;
        autoRepair = true;
        autoValidate = true;
        resumeOnStartup = true;
        threadCount = Math.max(2, Runtime.getRuntime().availableProcessors() / 2);
        tempDirectory = System.getProperty("java.io.tmpdir") + "/ebookconverter";
        calibrePath = "";
        tesseractPath = "";
        historyRetentionDays = 90;
        maxInMemoryFileSizeMb = 512;
        defaultOutputFormat = "EPUB3";
        save();
    }

    public Path getDataDirectory() {
        return Path.of(CONFIG_DIR);
    }

    // ---- Getters / Setters ----

    public boolean isDarkMode() { return darkMode; }
    public void setDarkMode(boolean v) { this.darkMode = v; }

    public boolean isAutoRepair() { return autoRepair; }
    public void setAutoRepair(boolean v) { this.autoRepair = v; }

    public boolean isAutoValidate() { return autoValidate; }
    public void setAutoValidate(boolean v) { this.autoValidate = v; }

    public boolean isResumeOnStartup() { return resumeOnStartup; }
    public void setResumeOnStartup(boolean v) { this.resumeOnStartup = v; }

    public int getThreadCount() { return threadCount; }
    public void setThreadCount(int v) { this.threadCount = v; }

    public String getTempDirectory() { return tempDirectory; }
    public void setTempDirectory(String v) { this.tempDirectory = v; }

    public String getOutputDirectory() { return outputDirectory; }
    public void setOutputDirectory(String v) { this.outputDirectory = v; }

    public String getCalibrePath() { return calibrePath; }
    public void setCalibrePath(String v) { this.calibrePath = v; }

    public String getTesseractPath() { return tesseractPath; }
    public void setTesseractPath(String v) { this.tesseractPath = v; }

    public int getHistoryRetentionDays() { return historyRetentionDays; }
    public void setHistoryRetentionDays(int v) { this.historyRetentionDays = v; }

    public long getMaxInMemoryFileSizeMb() { return maxInMemoryFileSizeMb; }
    public void setMaxInMemoryFileSizeMb(long v) { this.maxInMemoryFileSizeMb = v; }

    public String getDefaultOutputFormat() { return defaultOutputFormat; }
    public void setDefaultOutputFormat(String v) { this.defaultOutputFormat = v; }

    public String getAppVersion() { return appVersion; }

    // ---- Helpers ----
    private boolean getBool(Map<String, Object> m, String key, boolean def) {
        Object v = m.get(key); return v instanceof Boolean ? (Boolean) v : def;
    }
    private int getInt(Map<String, Object> m, String key, int def) {
        Object v = m.get(key); return v instanceof Number ? ((Number) v).intValue() : def;
    }
    private long getLong(Map<String, Object> m, String key, long def) {
        Object v = m.get(key); return v instanceof Number ? ((Number) v).longValue() : def;
    }
    private String getString(Map<String, Object> m, String key, String def) {
        Object v = m.get(key); return v instanceof String ? (String) v : def;
    }
}

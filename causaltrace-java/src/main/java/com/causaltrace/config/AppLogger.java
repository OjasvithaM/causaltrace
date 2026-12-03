package com.causaltrace.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Configures seamless local file logging (logs/causaltrace.log) and console output.
 */
public final class AppLogger {
    private static final Logger ROOT_LOGGER = Logger.getLogger("com.causaltrace");
    private static volatile boolean initialized = false;
    private static String activeLogPath = "logs/causaltrace.log";

    private AppLogger() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        try {
            Path logDir = Paths.get("logs");
            Files.createDirectories(logDir);
            Path logFile = logDir.resolve("causaltrace.log");
            activeLogPath = logFile.toAbsolutePath().toString();

            ROOT_LOGGER.setUseParentHandlers(false);
            ROOT_LOGGER.setLevel(Level.INFO);

            for (Handler h : ROOT_LOGGER.getHandlers()) {
                ROOT_LOGGER.removeHandler(h);
            }

            ConsoleHandler consoleHandler = new ConsoleHandler();
            consoleHandler.setLevel(Level.INFO);
            consoleHandler.setFormatter(new SimpleFormatter());
            ROOT_LOGGER.addHandler(consoleHandler);

            FileHandler fileHandler = new FileHandler(logFile.toString(), 5 * 1024 * 1024, 3, true);
            fileHandler.setLevel(Level.ALL);
            fileHandler.setFormatter(new SimpleFormatter());
            ROOT_LOGGER.addHandler(fileHandler);

            initialized = true;
            ROOT_LOGGER.info("CausalTrace logger initialized at " + activeLogPath);
        } catch (IOException e) {
            System.err.println("Warning: Failed to initialize local file logger: " + e.getMessage());
        }
    }

    public static Logger getLogger(Class<?> clazz) {
        if (!initialized) {
            init();
        }
        return Logger.getLogger(clazz.getName());
    }

    public static String getActiveLogPath() {
        return activeLogPath;
    }
}

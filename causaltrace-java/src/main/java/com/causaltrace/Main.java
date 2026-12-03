package com.causaltrace;

import com.causaltrace.config.AppLogger;
import com.causaltrace.config.DatabaseManager;
import com.causaltrace.service.InvestigationService;
import com.causaltrace.ui.MainFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.util.logging.Logger;

/**
 * Application entry point for CausalTrace – The Digital Event Investigation & Counterfactual Simulation Laboratory.
 */
public class Main {
    private static final Logger LOGGER = AppLogger.getLogger(Main.class);

    public static void main(String[] args) {
        AppLogger.init();
        LOGGER.info("Booting CausalTrace Desktop Laboratory...");

        DatabaseManager databaseManager = new DatabaseManager();
        databaseManager.initializeDatabase();

        InvestigationService service = new InvestigationService(databaseManager);
        service.seedDefaultScenariosIfEmpty();

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception ignored) {
            }
            MainFrame frame = new MainFrame(service);
            frame.setVisible(true);
        });
    }
}

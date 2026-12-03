package com.causaltrace.controller;

import com.causaltrace.model.Investigation;
import com.causaltrace.service.InvestigationService;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Coordinates active investigation selection, navigation routing, and background task progress callbacks.
 */
public class InvestigationController {
    private final InvestigationService service;
    private Investigation activeInvestigation;
    private final List<Consumer<Investigation>> activeListeners = new ArrayList<>();
    private Consumer<String> navigationHandler;
    private Consumer<Boolean> busyHandler;
    private Consumer<String> statusHandler;

    public InvestigationController(InvestigationService service) {
        this.service = service;
    }

    public InvestigationService getService() {
        return service;
    }

    public Investigation getActiveInvestigation() {
        return activeInvestigation;
    }

    public void setActiveInvestigation(Investigation investigation) {
        this.activeInvestigation = investigation;
        for (Consumer<Investigation> listener : activeListeners) {
            listener.accept(investigation);
        }
    }

    public void addActiveInvestigationListener(Consumer<Investigation> listener) {
        activeListeners.add(listener);
    }

    public void setNavigationHandler(Consumer<String> navigationHandler) {
        this.navigationHandler = navigationHandler;
    }

    public void navigateTo(String viewKey) {
        if (navigationHandler != null) {
            navigationHandler.accept(viewKey);
        }
    }

    public void setBusyHandler(Consumer<Boolean> busyHandler) {
        this.busyHandler = busyHandler;
    }

    public void setStatusHandler(Consumer<String> statusHandler) {
        this.statusHandler = statusHandler;
    }

    public void setBusy(boolean busy, String message) {
        if (busyHandler != null) {
            busyHandler.accept(busy);
        }
        if (statusHandler != null && message != null) {
            statusHandler.accept(message);
        }
    }
}

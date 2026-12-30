package com.pulseip.settings;

public enum ThemeMode {
    SYSTEM("System Default"),
    LIGHT("Classic Light"),
    DARK("Dark");

    private final String label;

    ThemeMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}


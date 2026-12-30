package com.pulseip.export;

public enum ExportFormat {
    CSV("CSV (*.csv)", "*.csv", ".csv"),
    TXT("Text Table (*.txt)", "*.txt", ".txt"),
    JSON_SESSION("Kagescan Scan Session (*.kagescan.json)", "*.kagescan.json;*.json", ".kagescan.json");

    private final String filterName;
    private final String filterExtension;
    private final String defaultExtension;

    ExportFormat(String filterName, String filterExtension, String defaultExtension) {
        this.filterName = filterName;
        this.filterExtension = filterExtension;
        this.defaultExtension = defaultExtension;
    }

    public String getFilterName() {
        return filterName;
    }

    public String getFilterExtension() {
        return filterExtension;
    }

    public String getDefaultExtension() {
        return defaultExtension;
    }
}


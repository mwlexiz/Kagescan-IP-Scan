package com.pulseip.export;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.pulseip.results.HostResult;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

public final class ExportManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    public void exportCsv(
            Path file,
            List<HostResult> results,
            List<String> columnIds,
            Map<String, String> columnLabels,
            String delimiter,
            boolean includeHeaders
    ) throws IOException {
        String sep = (delimiter == null || delimiter.isEmpty()) ? "," : delimiter;
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            if (includeHeaders) {
                for (int i = 0; i < columnIds.size(); i++) {
                    if (i > 0) writer.write(sep);
                    String label = columnLabels.getOrDefault(columnIds.get(i), columnIds.get(i));
                    writer.write(escapeCsv(label, sep));
                }
                writer.newLine();
            }
            for (HostResult r : results) {
                for (int i = 0; i < columnIds.size(); i++) {
                    if (i > 0) writer.write(sep);
                    writer.write(escapeCsv(r.getValue(columnIds.get(i)), sep));
                }
                writer.newLine();
            }
        }
    }

    public void exportTxt(
            Path file,
            List<HostResult> results,
            List<String> columnIds,
            Map<String, String> columnLabels,
            String rangeDescription,
            boolean includeHeaders
    ) throws IOException {
        int[] widths = new int[columnIds.size()];
        for (int c = 0; c < columnIds.size(); c++) {
            String label = columnLabels.getOrDefault(columnIds.get(c), columnIds.get(c));
            widths[c] = label.length();
        }
        for (HostResult r : results) {
            for (int c = 0; c < columnIds.size(); c++) {
                String val = r.getValue(columnIds.get(c));
                if (val.length() > widths[c]) {
                    widths[c] = Math.min(val.length(), 60);
                }
            }
        }

        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("Kagescan IP Scan — Scan Results");
            writer.newLine();
            writer.write("Generated: " + DATE_FORMAT.format(Instant.now()));
            if (rangeDescription != null && !rangeDescription.isBlank()) {
                writer.write("  |  Target: " + rangeDescription);
            }
            long aliveCount = results.stream().filter(HostResult::isAlive).count();
            writer.write("  |  Hosts: " + results.size() + " (Alive: " + aliveCount + ")");
            writer.newLine();
            writer.newLine();

            if (includeHeaders) {
                StringBuilder headerLine = new StringBuilder();
                StringBuilder sepLine = new StringBuilder();
                for (int c = 0; c < columnIds.size(); c++) {
                    String label = columnLabels.getOrDefault(columnIds.get(c), columnIds.get(c));
                    headerLine.append(padRight(label, widths[c] + 2));
                    sepLine.append("-".repeat(widths[c])).append("  ");
                }
                writer.write(headerLine.toString().stripTrailing());
                writer.newLine();
                writer.write(sepLine.toString().stripTrailing());
                writer.newLine();
            }

            for (HostResult r : results) {
                StringBuilder row = new StringBuilder();
                for (int c = 0; c < columnIds.size(); c++) {
                    String val = r.getValue(columnIds.get(c));
                    row.append(padRight(val, widths[c] + 2));
                }
                writer.write(row.toString().stripTrailing());
                writer.newLine();
            }
        }
    }

    public void saveSession(Path file, ScanSessionData session) throws IOException {
        String json = GSON.toJson(session);
        Files.writeString(file, json, StandardCharsets.UTF_8);
    }

    public ScanSessionData loadSession(Path file) throws IOException {
        String json = Files.readString(file, StandardCharsets.UTF_8);
        ScanSessionData session = GSON.fromJson(json, ScanSessionData.class);
        if (session == null) {
            throw new IOException("Scan session file is empty or corrupted.");
        }
        return session;
    }

    private static String escapeCsv(String value, String delimiter) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(delimiter)
                || value.contains("\"")
                || value.contains("\n")
                || value.contains("\r");
        if (!needsQuotes) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static String padRight(String value, int width) {
        String v = value == null ? "" : value;
        if (v.length() >= width) {
            return v + "  ";
        }
        return v + " ".repeat(width - v.length());
    }
}


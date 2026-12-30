package com.pulseip.net;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class OuiDatabase {

    private static final Pattern IEEE_HEX_PATTERN = Pattern.compile("^([0-9A-Fa-f]{2}[-:][0-9A-Fa-f]{2}[-:][0-9A-Fa-f]{2})\\s+\\(hex\\)\\s+(.+)$");
    private static final Pattern SIMPLE_PATTERN = Pattern.compile("^([0-9A-Fa-f]{6})[=\\t,; ]+(.+)$");

    private final Map<String, String> prefixToVendor = new HashMap<>();

    public OuiDatabase() {
        loadBundledResource();
        loadUserOverrideIfPresent();
    }

    private void loadBundledResource() {
        try (InputStream is = OuiDatabase.class.getResourceAsStream("/oui.txt")) {
            if (is == null) {
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                parseStream(reader);
            }
        } catch (IOException ignored) {
        }
    }

    private void loadUserOverrideIfPresent() {
        Path customOui = Path.of(System.getProperty("user.home"), ".kagescan-ip-scan", "oui.txt");
        if (Files.isReadable(customOui)) {
            try (BufferedReader reader = Files.newBufferedReader(customOui, StandardCharsets.UTF_8)) {
                parseStream(reader);
            } catch (IOException ignored) {
            }
        }
    }

    private void parseStream(BufferedReader reader) throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            Matcher ieee = IEEE_HEX_PATTERN.matcher(trimmed);
            if (ieee.matches()) {
                String prefix = ieee.group(1).replace("-", "").replace(":", "").toUpperCase(Locale.ROOT);
                prefixToVendor.put(prefix, ieee.group(2).trim());
                continue;
            }
            Matcher simple = SIMPLE_PATTERN.matcher(trimmed);
            if (simple.matches()) {
                String prefix = simple.group(1).toUpperCase(Locale.ROOT);
                prefixToVendor.put(prefix, simple.group(2).trim());
            }
        }
    }

    public String lookupVendor(String macAddress) {
        if (macAddress == null || macAddress.isBlank()) {
            return "";
        }
        String hex = macAddress.replace(":", "").replace("-", "").replace(".", "").trim().toUpperCase(Locale.ROOT);
        if (hex.length() < 6) {
            return "";
        }
        String prefix = hex.substring(0, 6);
        String vendor = prefixToVendor.get(prefix);
        if (vendor != null) {
            return vendor;
        }

        try {
            int firstByte = Integer.parseInt(hex.substring(0, 2), 16);
            if ((firstByte & 0x02) != 0) {
                return "Locally Administered / Private MAC";
            }
        } catch (NumberFormatException ignored) {
        }
        return "";
    }

    public int size() {
        return prefixToVendor.size();
    }
}


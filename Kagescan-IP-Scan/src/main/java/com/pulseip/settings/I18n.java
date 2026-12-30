package com.pulseip.settings;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

public final class I18n {

    private static volatile ResourceBundle bundle = loadBundle("en");
    private static volatile String currentLanguage = "en";

    private I18n() {
    }

    public static void setLanguage(String languageCode) {
        String code = ("it".equalsIgnoreCase(languageCode)) ? "it" : "en";
        currentLanguage = code;
        bundle = loadBundle(code);
    }

    public static String getCurrentLanguage() {
        return currentLanguage;
    }

    private static ResourceBundle loadBundle(String code) {
        Locale locale = Locale.forLanguageTag(code);
        return ResourceBundle.getBundle("messages", locale);
    }

    public static String t(String key) {
        try {
            return bundle.getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
    }

    public static String t(String key, Object... args) {
        return MessageFormat.format(t(key), args);
    }
}


package com.feedback.enums;

import com.feedback.exception.BadRequestException;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Modules of the college admin area that a super admin can show or hide per college.
 */
public enum AdminModule {
    DASHBOARD("dashboard"),
    FORMS("forms"),
    RESPONSES("responses"),
    ANALYTICS("analytics"),
    REPORTS("reports");

    private final String key;

    AdminModule(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    public static List<String> allKeys() {
        return Arrays.stream(values()).map(AdminModule::getKey).toList();
    }

    public static AdminModule fromKey(String key) {
        if (key == null) {
            return null;
        }
        String normalized = key.trim().toLowerCase(Locale.ROOT);
        for (AdminModule module : values()) {
            if (module.key.equals(normalized)) {
                return module;
            }
        }
        return null;
    }

    /**
     * Null means the college has no explicit setting yet, so every module stays enabled.
     */
    public static List<String> enabledKeys(String stored) {
        if (stored == null) {
            return allKeys();
        }
        Set<AdminModule> selected = new LinkedHashSet<>();
        if (!stored.isBlank()) {
            for (String part : stored.split(",")) {
                AdminModule module = fromKey(part);
                if (module != null) {
                    selected.add(module);
                }
            }
        }
        return Arrays.stream(values())
                .filter(selected::contains)
                .map(AdminModule::getKey)
                .toList();
    }

    /**
     * Validates the requested keys and returns the value stored in the database, in enum order.
     */
    public static String toStoredValue(Collection<String> keys) {
        if (keys == null) {
            return "";
        }
        Set<AdminModule> selected = new LinkedHashSet<>();
        for (String key : keys) {
            AdminModule module = fromKey(key);
            if (module == null) {
                throw new BadRequestException("Unknown module: " + key);
            }
            selected.add(module);
        }
        return Arrays.stream(values())
                .filter(selected::contains)
                .map(AdminModule::getKey)
                .collect(Collectors.joining(","));
    }
}

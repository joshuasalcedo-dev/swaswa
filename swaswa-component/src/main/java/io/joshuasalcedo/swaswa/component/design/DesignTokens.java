package io.joshuasalcedo.swaswa.component.design;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/** Root CSS variables supplied by a design preset, with independent light and dark palettes. */
public record DesignTokens(Map<String, String> light, Map<String, String> dark) {
    private static final Pattern NAME = Pattern.compile("--[A-Za-z0-9_-]+");

    public DesignTokens {
        light = validated(light);
        dark = validated(dark);
        if (light.isEmpty() || dark.isEmpty()) throw new IllegalArgumentException("each color palette must contain tokens");
    }

    /** Resolves a palette; System uses CSS light-dark() so the platform preference remains live. */
    public Map<String, String> forMode(ColorMode mode) {
        Objects.requireNonNull(mode, "mode");
        if (mode == ColorMode.LIGHT) return light;
        if (mode == ColorMode.DARK) return dark;
        Map<String, String> system = new LinkedHashMap<>();
        light.forEach((name, value) -> {
            String darkValue = dark.get(name);
            system.put(name, darkValue == null ? value : "light-dark(" + value + ", " + darkValue + ")");
        });
        return Collections.unmodifiableMap(system);
    }

    private static Map<String, String> validated(Map<String, String> source) {
        Objects.requireNonNull(source, "tokens");
        Map<String, String> result = new LinkedHashMap<>();
        source.forEach((name, value) -> {
            if (name == null || !NAME.matcher(name).matches()) throw new IllegalArgumentException("invalid design token: " + name);
            Objects.requireNonNull(value, "token value");
            if (value.indexOf(';') >= 0 || value.indexOf('{') >= 0 || value.indexOf('}') >= 0 || value.contains("/*"))
                throw new IllegalArgumentException("invalid CSS value for " + name);
            result.put(name, value.strip());
        });
        return Collections.unmodifiableMap(result);
    }
}


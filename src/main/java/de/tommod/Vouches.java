package de.tommod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;

/** Deine Bewertungen, gespeichert nur auf deinem PC. */
final class Vouches {
    enum Type {
        UP("§a§l👍 VOUCH"),
        DOWN("§c§l👎 NICHT EMPFOHLEN"),
        SCAMMER("§4§l⚠ SCAMMER ⚠");

        final String tag;

        Type(String tag) {
            this.tag = tag;
        }
    }

    private static final Map<String, Type> ENTRIES = new TreeMap<>();

    private Vouches() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("tommod-vouches.txt");
    }

    static void load() {
        try {
            for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                String[] parts = line.split("=", 2);
                for (Type type : Type.values()) {
                    if (parts.length == 2 && type.name().equals(parts[1])) {
                        ENTRIES.put(parts[0], type);
                    }
                }
            }
        } catch (IOException ignored) {
            // noch keine Bewertungen gespeichert
        }
    }

    static boolean isValidName(String name) {
        return name.matches("[.*]?[A-Za-z0-9_]{1,16}");
    }

    static Type get(String name) {
        return ENTRIES.get(name.toLowerCase(Locale.ROOT));
    }

    /** type == null löscht die Bewertung. */
    static void set(String name, Type type) {
        if (type == null) {
            ENTRIES.remove(name.toLowerCase(Locale.ROOT));
        } else {
            ENTRIES.put(name.toLowerCase(Locale.ROOT), type);
        }
        List<String> lines = ENTRIES.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue().name()).toList();
        try {
            Files.write(file(), lines, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // dann gilt die Bewertung nur bis zum Neustart
        }
    }
}

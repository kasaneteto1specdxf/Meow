package com.example.auratrainer;

import net.minecraft.entity.player.EntityPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;

public final class FriendManager {
    private static final Logger LOGGER = LogManager.getLogger("AuraTrainer");
    private static final Set<String> FRIENDS = new ConcurrentSkipListSet<String>();

    private static Path file;

    private FriendManager() {
    }

    public static void load(Path configDir) {
        file = configDir.resolve("killaura_friends.txt");
        FRIENDS.clear();
        if (!Files.exists(file)) {
            return;
        }
        try {
            String content = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            for (String line : content.split("\\r?\\n")) {
                String name = FriendNames.normalize(line);
                if (!name.isEmpty()) {
                    FRIENDS.add(name);
                }
            }
        } catch (IOException e) {
            LOGGER.warn("Cannot read friends", e);
        }
    }

    public static void save() {
        if (file == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            // Сохраняем стабильный снимок списка, чтобы изменения из GUI/команды
            // не приводили к частично записанному файлу.
            Files.write(file, new java.util.ArrayList<String>(FRIENDS), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Cannot save friends", e);
        }
    }

    public static boolean add(String name) {
        String normalized = FriendNames.normalize(name);
        if (normalized.isEmpty() || !FRIENDS.add(normalized)) {
            return false;
        }
        save();
        return true;
    }

    public static boolean remove(String name) {
        String normalized = FriendNames.normalize(name);
        if (normalized.isEmpty() || !FRIENDS.remove(normalized)) {
            return false;
        }
        save();
        return true;
    }

    public static void clear() {
        FRIENDS.clear();
        save();
    }

    public static boolean contains(String name) {
        return FriendNames.matches(FRIENDS, name);
    }

    /** Для игроков проверяем и стабильный профильный ник, и отображаемое имя. */
    public static boolean containsPlayer(EntityPlayer player) {
        if (player == null) {
            return false;
        }
        if (contains(player.getGameProfile().getName())) {
            return true;
        }
        return player.getDisplayName() != null
                && contains(player.getDisplayName().getUnformattedText());
    }

    public static Set<String> getFriends() {
        return Collections.unmodifiableSet(FRIENDS);
    }
}

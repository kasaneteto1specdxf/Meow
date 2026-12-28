package com.example.auratrainer;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

/** Нормализация и сравнение имён; без классов Minecraft, чтобы это можно было тестировать. */
final class FriendNames {
    /** § и любой следующий символ, включая некорректные коды и одиночный § в конце. */
    private static final Pattern FORMATTING = Pattern.compile("\u00A7.?");
    private static final Pattern INVISIBLE = Pattern.compile("[\u200B\u200C\u200D\uFEFF]");
    private static final Pattern SPACES = Pattern.compile("[\\s\u00A0]+");
    /** Метки рангов и кланов: [VIP], [20]. */
    private static final Pattern TAGS = Pattern.compile("\\[[^\\]]*\\]");
    private static final Pattern NOT_NICK = Pattern.compile("[^a-z0-9_]+");

    private FriendNames() {
    }

    static String normalize(String name) {
        if (name == null) {
            return "";
        }
        String plain = FORMATTING.matcher(name).replaceAll("");
        plain = INVISIBLE.matcher(plain).replaceAll("");
        return SPACES.matcher(plain).replaceAll(" ").trim().toLowerCase(Locale.ROOT);
    }

    private static String withoutTags(String normalized) {
        return SPACES.matcher(TAGS.matcher(normalized).replaceAll(" ")).replaceAll(" ").trim();
    }

    /**
     * @param friends уже нормализованные записи списка
     * @param name    профильный ник или отображаемое имя игрока
     */
    static boolean matches(Collection<String> friends, String name) {
        String full = normalize(name);
        if (full.isEmpty()) {
            return false;
        }
        if (friends.contains(full)) {
            return true;
        }
        String bare = withoutTags(full);
        String[] tokens = NOT_NICK.split(bare);
        for (String friend : friends) {
            String entry = withoutTags(friend);
            if (entry.isEmpty()) {
                continue;
            }
            if (entry.equals(bare)) {
                return true;
            }
            // Ник внутри декорированного имени: "RED Steve ❤" -> steve
            for (String token : tokens) {
                if (token.length() >= 3 && entry.equals(token)) {
                    return true;
                }
            }
        }
        return false;
    }
}

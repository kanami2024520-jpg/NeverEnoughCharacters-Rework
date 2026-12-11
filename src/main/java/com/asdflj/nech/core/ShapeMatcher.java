package com.asdflj.nech.core;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Platform-independent 小鹤音形 shape matcher.
 *
 * <p>
 * 双拼固定 2 键，形码 1~2 键；反引号表示“这一键未知”。
 * </p>
 *
 * <pre>
 *   jbr;      -> 双拼 jb，形码 r（简码）
 *   jbr       -> 省略 ; 时也会尝试
 *   j`r;      -> 声母 j，韵母未知，形码 r
 *   ``r;      -> 双拼两键都未知，形码 r
 *   jb`;      -> 双拼 jb，形码第一键未知
 * </pre>
 *
 * The generated table follows “出简不出全”: a character with a 3-key short
 * code only exposes that 1-letter shape; the 4-key full shape is omitted.
 *
 * The platform adapter normally tries plain 双拼 first. If that fails, or if
 * the token contains ';'/backtick, this matcher tries all 0~2 shape keys per
 * character.
 *
 * This class must stay free of Minecraft/NEI dependencies so other loaders and
 * search mods can reuse it.
 */
public final class ShapeMatcher {

    private static final Logger LOGGER = Logger.getLogger("NeverEnoughCharacters-Core");
    private static final int MAX_SHAPE_LENGTH = 2;
    private static final int RESULT_CACHE_MAX = 4096;

    private final List<Entry> entries = new ArrayList<>();
    private final Map<Character, List<Reading>> readings = new HashMap<>();
    private final Map<String, Set<Character>> allowedCache = new ConcurrentHashMap<>();
    private final Map<String, Boolean> resultCache = new ConcurrentHashMap<>();

    private boolean available = false;

    public ShapeMatcher(InputStream shapeData) {
        load(shapeData);
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Tries all 双拼 + optional shape interpretations of the token.
     *
     * @return whether the name contains a matching sequence; {@code null} only when
     *         the shape data is unavailable or the query is null.
     */
    public Boolean match(String name, String query) {
        if (!available || query == null) {
            return null;
        }
        String token = query.toLowerCase(Locale.ROOT);
        String cacheKey = token + '\u0000' + name;
        Boolean cached = resultCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        Map<Long, Boolean> memo = new HashMap<>();
        boolean result = false;
        for (int start = 0; start < name.length(); start++) {
            if (matchFrom(token, 0, name, start, memo)) {
                result = true;
                break;
            }
        }
        if (resultCache.size() > RESULT_CACHE_MAX) {
            resultCache.clear();
        }
        resultCache.put(cacheKey, result);
        return result;
    }

    /**
     * Used by NEI highlighting. Shape queries no longer have a single plain
     * shuangpin form once the semicolon is optional.
     */
    public String toShuangpinQuery(String query) {
        return null;
    }

    public void refresh() {
        allowedCache.clear();
        resultCache.clear();
    }

    /**
     * Returns all 双拼 readings for a character, with the shape codes that
     * belong to each reading sorted from shortest to longest.
     *
     * <p>
     * The returned list is never {@code null}; an unknown character yields an
     * empty list.
     * </p>
     */
    public List<Reading> readings(char c) {
        List<Reading> list = readings.get(c);
        return list == null ? Collections.emptyList() : list;
    }

    /**
     * Number of distinct characters present in the shape table.
     */
    public int characterCount() {
        return readings.size();
    }

    private boolean matchFrom(String token, int tokenPos, String name, int namePos, Map<Long, Boolean> memo) {
        if (tokenPos == token.length()) {
            return true;
        }
        if (namePos >= name.length()) {
            return false;
        }

        long key = ((long) tokenPos << 32) | (namePos & 0xffffffffL);
        Boolean cached = memo.get(key);
        if (cached != null) {
            return cached;
        }

        char nameChar = name.charAt(namePos);

        if (tokenPos + 2 <= token.length() && isKey(token.charAt(tokenPos)) && isKey(token.charAt(tokenPos + 1))) {
            String codePattern = token.substring(tokenPos, tokenPos + 2);
            int afterCode = tokenPos + 2;

            // End form: code + shape (1~2 keys) + ';'.
            for (int len = 1; len <= MAX_SHAPE_LENGTH; len++) {
                int semi = afterCode + len;
                if (semi < token.length() && token.charAt(semi) == ';') {
                    String shapePattern = token.substring(afterCode, semi);
                    if (isKeyPattern(shapePattern)) {
                        Set<Character> allowed = allowedForUnit(codePattern, shapePattern);
                        if (!allowed.isEmpty() && allowed.contains(nameChar)
                            && matchFrom(token, semi + 1, name, namePos + 1, memo)) {
                            memo.put(key, Boolean.TRUE);
                            return true;
                        }
                    }
                }
            }

            // Optional semicolon: try code + 2 shape keys, code + 1 shape key, then code only.
            for (int len = MAX_SHAPE_LENGTH; len >= 1; len--) {
                if (afterCode + len <= token.length()) {
                    String shapePattern = token.substring(afterCode, afterCode + len);
                    if (isKeyPattern(shapePattern)) {
                        Set<Character> allowed = allowedForUnit(codePattern, shapePattern);
                        if (!allowed.isEmpty() && allowed.contains(nameChar)
                            && matchFrom(token, afterCode + len, name, namePos + 1, memo)) {
                            memo.put(key, Boolean.TRUE);
                            return true;
                        }
                    }
                }
            }

            Set<Character> allowed = allowedForUnit(codePattern, null);
            if (allowed.contains(nameChar) && matchFrom(token, afterCode, name, namePos + 1, memo)) {
                memo.put(key, Boolean.TRUE);
                return true;
            }
        }

        if (token.charAt(tokenPos) != '`'
            && Character.toLowerCase(token.charAt(tokenPos)) == Character.toLowerCase(nameChar)
            && matchFrom(token, tokenPos + 1, name, namePos + 1, memo)) {
            memo.put(key, Boolean.TRUE);
            return true;
        }

        memo.put(key, Boolean.FALSE);
        return false;
    }

    private Set<Character> allowedForUnit(String codePattern, String shapePattern) {
        String key = "U:" + codePattern + '\u0000' + (shapePattern == null ? "" : shapePattern);
        return allowedCache.computeIfAbsent(key, ignored -> {
            Set<Character> result = new HashSet<>();
            for (Entry entry : entries) {
                if (!matchesPattern(entry.shuangpin, codePattern)) {
                    continue;
                }
                if (shapePattern != null && !shapePattern.isEmpty() && !matchesPattern(entry.shape, shapePattern)) {
                    continue;
                }
                result.add(entry.ch);
            }
            return result;
        });
    }

    private static boolean matchesPattern(String value, String pattern) {
        if (value.length() != pattern.length()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char p = pattern.charAt(i);
            if (p != '`' && p != value.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isKey(char c) {
        return (c >= 'a' && c <= 'z') || c == '`';
    }

    private static boolean isKeyPattern(String s) {
        if (s.isEmpty()) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (!isKey(s.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private void load(InputStream in) {
        if (in == null) {
            LOGGER.log(Level.SEVERE, "Shape dictionary stream is null");
            return;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            Set<Character> chars = new HashSet<>();
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\t", -1);
                if (parts.length < 3 || parts[0].length() != 1) {
                    continue;
                }
                String shuangpin = parts[1];
                String shape = parts[2];
                if (shuangpin.length() != 2 || shape.length() < 1 || shape.length() > MAX_SHAPE_LENGTH) {
                    continue;
                }
                if (!isKeyPattern(shuangpin) || !isKeyPattern(shape)) {
                    continue;
                }
                if (shuangpin.indexOf('`') >= 0 || shape.indexOf('`') >= 0) {
                    continue;
                }
                char c = parts[0].charAt(0);
                entries.add(new Entry(c, shuangpin, shape));
                chars.add(c);

                List<Reading> list = readings.get(c);
                if (list == null) {
                    list = new ArrayList<>();
                    readings.put(c, list);
                }
                Reading reading = null;
                for (Reading candidate : list) {
                    if (candidate.shuangpin.equals(shuangpin)) {
                        reading = candidate;
                        break;
                    }
                }
                if (reading == null) {
                    reading = new Reading(shuangpin);
                    list.add(reading);
                }
                reading.addShape(shape);
            }
            for (List<Reading> list : readings.values()) {
                for (Reading reading : list) {
                    reading.sortShapes();
                }
            }
            available = !entries.isEmpty();
            LOGGER
                .info(() -> "Loaded shape dictionary: " + chars.size() + " characters, " + entries.size() + " entries");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to load shape dictionary", e);
        }
    }

    private static final class Entry {

        private final char ch;
        private final String shuangpin;
        private final String shape;

        private Entry(char ch, String shuangpin, String shape) {
            this.ch = ch;
            this.shuangpin = shuangpin;
            this.shape = shape;
        }
    }

    /**
     * One 双拼 reading of a character and its available shape codes.
     */
    public static final class Reading {

        private final String shuangpin;
        private final List<String> shapes = new ArrayList<>();

        private Reading(String shuangpin) {
            this.shuangpin = shuangpin;
        }

        public String shuangpin() {
            return shuangpin;
        }

        /**
         * Shape codes for this reading, ordered from shortest to longest.
         */
        public List<String> shapes() {
            return shapes;
        }

        private void addShape(String shape) {
            if (!shapes.contains(shape)) {
                shapes.add(shape);
            }
        }

        private void sortShapes() {
            shapes.sort((a, b) -> a.length() != b.length() ? Integer.compare(a.length(), b.length()) : a.compareTo(b));
        }
    }
}

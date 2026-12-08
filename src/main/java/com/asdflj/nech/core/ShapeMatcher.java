package com.asdflj.nech.core;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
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
 *   jb;ra     -> 双拼 jb，形码 ra
 *   j`;ra     -> 声母 j，韵母未知，形码 ra
 *   ``;ra     -> 双拼两键都未知，形码 ra
 *   jb;`a     -> 双拼 jb，形码第一键未知，第二键 a
 *   jb;a`     -> 双拼 jb，形码第一键 a，第二键未知
 *   jb;``     -> 双拼 jb，形码 1~2 键都未知
 * </pre>
 *
 * This class must stay free of Minecraft/NEI dependencies so other loaders and
 * search mods can reuse it.
 */
public final class ShapeMatcher {

    private static final Logger LOGGER = Logger.getLogger("NeverEnoughCharacters-Core");
    private static final int MAX_SHAPE_LENGTH = 2;

    private final Map<String, Set<Character>> codeToChars = new HashMap<>();
    private final Map<Character, Set<String>> charToShapes = new HashMap<>();
    private final Map<String, Set<Character>> shapeToChars = new HashMap<>();
    private final Map<String, Set<Character>> allowedCache = new ConcurrentHashMap<>();

    private boolean available = false;

    public ShapeMatcher(InputStream shapeData) {
        load(shapeData);
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * @return {@code null} when the token contains no shape/wildcard marker,
     *         otherwise whether the name contains a matching sequence.
     */
    public Boolean match(String name, String query) {
        if (!available || query == null) {
            return null;
        }
        String token = query.toLowerCase(Locale.ROOT);
        if (token.indexOf(';') < 0 && token.indexOf('`') < 0) {
            return null;
        }

        Map<Long, Boolean> memo = new HashMap<>();
        for (int start = 0; start < name.length(); start++) {
            if (matchFrom(token, 0, name, start, memo)) {
                return Boolean.TRUE;
            }
        }
        return Boolean.FALSE;
    }

    /**
     * Used by NEI highlighting. Backtick queries have no plain-shuangpin form.
     */
    public String toShuangpinQuery(String query) {
        if (!available || query.indexOf('`') >= 0) {
            return null;
        }
        String token = query.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < token.length();) {
            char c = token.charAt(i);
            if (c == ';' && i >= 2) {
                String code = token.substring(i - 2, i);
                int skip = 0;
                for (int len = MAX_SHAPE_LENGTH; len >= 1; len--) {
                    if (i + 1 + len <= token.length()) {
                        String shape = token.substring(i + 1, i + 1 + len);
                        if (isKeyPattern(shape) && shape.indexOf('`') < 0 && !allowedForUnit(code, shape).isEmpty()) {
                            skip = len;
                            break;
                        }
                    }
                }
                if (skip > 0) {
                    i += 1 + skip;
                    continue;
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    public void refresh() {
        allowedCache.clear();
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
            int next = tokenPos + 2;
            if (next < token.length() && token.charAt(next) == ';') {
                int shapeStart = next + 1;
                for (int len = 1; len <= MAX_SHAPE_LENGTH; len++) {
                    if (shapeStart + len > token.length()) {
                        break;
                    }
                    String shapePattern = token.substring(shapeStart, shapeStart + len);
                    if (!isKeyPattern(shapePattern)) {
                        continue;
                    }
                    Set<Character> allowed = allowedForUnit(codePattern, shapePattern);
                    if (allowed.isEmpty()) {
                        continue;
                    }
                    if (allowed.contains(nameChar) && matchFrom(token, shapeStart + len, name, namePos + 1, memo)) {
                        memo.put(key, Boolean.TRUE);
                        return true;
                    }
                }
            } else {
                Set<Character> allowed = allowedForUnit(codePattern, null);
                if (allowed.contains(nameChar) && matchFrom(token, next, name, namePos + 1, memo)) {
                    memo.put(key, Boolean.TRUE);
                    return true;
                }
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
            Set<Character> codeChars = charsForCode(codePattern);
            if (codeChars.isEmpty()) {
                return Collections.emptySet();
            }
            if (shapePattern == null || shapePattern.isEmpty()) {
                return codeChars;
            }
            Set<Character> shapeChars = charsForShape(shapePattern);
            if (shapeChars.isEmpty()) {
                return Collections.emptySet();
            }
            Set<Character> result = new HashSet<>();
            if (codeChars.size() <= shapeChars.size()) {
                for (Character c : codeChars) {
                    if (shapeChars.contains(c)) {
                        result.add(c);
                    }
                }
            } else {
                for (Character c : shapeChars) {
                    if (codeChars.contains(c)) {
                        result.add(c);
                    }
                }
            }
            return result;
        });
    }

    private Set<Character> charsForCode(String pattern) {
        if (pattern.indexOf('`') < 0) {
            Set<Character> exact = codeToChars.get(pattern);
            return exact == null ? Collections.emptySet() : exact;
        }
        String key = "C:" + pattern;
        return allowedCache.computeIfAbsent(key, ignored -> {
            Set<Character> result = new HashSet<>();
            for (Map.Entry<String, Set<Character>> entry : codeToChars.entrySet()) {
                if (matchesPattern(entry.getKey(), pattern)) {
                    result.addAll(entry.getValue());
                }
            }
            return result;
        });
    }

    private Set<Character> charsForShape(String pattern) {
        if (pattern.indexOf('`') < 0) {
            Set<Character> exact = shapeToChars.get(pattern);
            return exact == null ? Collections.emptySet() : exact;
        }
        String key = "S:" + pattern;
        return allowedCache.computeIfAbsent(key, ignored -> {
            Set<Character> result = new HashSet<>();
            for (Map.Entry<String, Set<Character>> entry : shapeToChars.entrySet()) {
                if (matchesPattern(entry.getKey(), pattern)) {
                    result.addAll(entry.getValue());
                }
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
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\t", -1);
                if (parts.length < 3 || parts[0].length() != 1) {
                    continue;
                }
                char c = parts[0].charAt(0);
                for (String shuangpin : parts[1].split(",")) {
                    if (shuangpin.length() == 2) {
                        codeToChars.computeIfAbsent(shuangpin, ignored -> new HashSet<>())
                            .add(c);
                    }
                }
                for (String shape : parts[2].split(",")) {
                    if (shape.length() >= 1 && shape.length() <= MAX_SHAPE_LENGTH) {
                        charToShapes.computeIfAbsent(c, ignored -> new HashSet<>())
                            .add(shape);
                        shapeToChars.computeIfAbsent(shape, ignored -> new HashSet<>())
                            .add(c);
                    }
                }
            }
            available = !codeToChars.isEmpty();
            LOGGER.info(
                () -> "Loaded shape dictionary: " + charToShapes.size()
                    + " characters, "
                    + codeToChars.size()
                    + " shuangpin codes");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to load shape dictionary", e);
        }
    }
}

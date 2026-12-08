package com.asdflj.nech.utils;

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

import com.asdflj.nech.integration.nei.KeyboardMode;
import com.asdflj.nech.proxy.ClientProxy;

/**
 * 小鹤音形“双拼 + 形码”标记搜索。
 *
 * <p>
 * 双拼固定 2 键，形码 1~2 键；反引号表示“这一键未知”，不是整个字通配。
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
 * 带分号或反引号的 token 才会进入这里；其他 token 仍然走原来的 PinIn 双拼/全拼逻辑。
 */
public final class ShapeSearch {

    private static final int MAX_SHAPE_LENGTH = 2;

    private static final Map<String, Set<Character>> CODE_TO_CHARS = new HashMap<>();
    private static final Map<Character, Set<String>> CHAR_TO_SHAPES = new HashMap<>();
    private static final Map<String, Set<Character>> SHAPE_TO_CHARS = new HashMap<>();
    private static final Map<String, Set<Character>> ALLOWED_CACHE = new ConcurrentHashMap<>();

    private static volatile boolean loaded = false;
    private static volatile boolean available = false;

    private ShapeSearch() {}

    public static boolean isShapeQuery(CharSequence query) {
        if (query == null) {
            return false;
        }
        String s = query.toString();
        if ((s.indexOf(';') < 0 && s.indexOf('`') < 0) || s.startsWith(";")) {
            return false;
        }
        return KeyboardMode.isShapeMarkerEnabled();
    }

    /**
     * @return {@code null} when the token is not a valid shape query, otherwise whether the
     *         name contains a matching character sequence.
     */
    public static Boolean contains(String name, CharSequence query) {
        ensureLoaded();
        if (!available) {
            return null;
        }
        String token = query.toString()
            .toLowerCase(Locale.ROOT);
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
     * Used by NEI highlighting. Backtick queries have no single plain-shuangpin form.
     */
    public static String toShuangpinQuery(String query) {
        ensureLoaded();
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

    public static void refresh() {
        ALLOWED_CACHE.clear();
    }

    /**
     * Match a token that may mix literal text and
     * [2-key 双拼 pattern][;optional 1~2-key shape pattern] units.
     */
    private static boolean matchFrom(String token, int tokenPos, String name, int namePos, Map<Long, Boolean> memo) {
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

        // A unit always starts with exactly two 双拼 keys (letter or backtick).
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

        // Literal text, e.g. the "4x" in "4xjb;raxmlj".
        if (token.charAt(tokenPos) != '`'
            && Character.toLowerCase(token.charAt(tokenPos)) == Character.toLowerCase(nameChar)
            && matchFrom(token, tokenPos + 1, name, namePos + 1, memo)) {
            memo.put(key, Boolean.TRUE);
            return true;
        }

        memo.put(key, Boolean.FALSE);
        return false;
    }

    private static Set<Character> allowedForUnit(String codePattern, String shapePattern) {
        String key = "U:" + codePattern + '\u0000' + (shapePattern == null ? "" : shapePattern);
        return ALLOWED_CACHE.computeIfAbsent(key, ignored -> {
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

    private static Set<Character> charsForCode(String pattern) {
        if (pattern.indexOf('`') < 0) {
            Set<Character> exact = CODE_TO_CHARS.get(pattern);
            return exact == null ? Collections.emptySet() : exact;
        }
        String key = "C:" + pattern;
        return ALLOWED_CACHE.computeIfAbsent(key, ignored -> {
            Set<Character> result = new HashSet<>();
            for (Map.Entry<String, Set<Character>> entry : CODE_TO_CHARS.entrySet()) {
                if (matchesPattern(entry.getKey(), pattern)) {
                    result.addAll(entry.getValue());
                }
            }
            return result;
        });
    }

    private static Set<Character> charsForShape(String pattern) {
        if (pattern.indexOf('`') < 0) {
            Set<Character> exact = SHAPE_TO_CHARS.get(pattern);
            return exact == null ? Collections.emptySet() : exact;
        }
        String key = "S:" + pattern;
        return ALLOWED_CACHE.computeIfAbsent(key, ignored -> {
            Set<Character> result = new HashSet<>();
            for (Map.Entry<String, Set<Character>> entry : SHAPE_TO_CHARS.entrySet()) {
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

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        try (InputStream in = ShapeSearch.class.getResourceAsStream("/assets/nech/shape_dict.txt")) {
            if (in == null) {
                ClientProxy.LOGGER.error("Shape dictionary not found: assets/nech/shape_dict.txt");
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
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
                        CODE_TO_CHARS.computeIfAbsent(shuangpin, ignored -> new HashSet<>())
                            .add(c);
                    }
                }
                for (String shape : parts[2].split(",")) {
                    if (shape.length() >= 1 && shape.length() <= MAX_SHAPE_LENGTH) {
                        CHAR_TO_SHAPES.computeIfAbsent(c, ignored -> new HashSet<>())
                            .add(shape);
                        SHAPE_TO_CHARS.computeIfAbsent(shape, ignored -> new HashSet<>())
                            .add(c);
                    }
                }
            }
            available = !CODE_TO_CHARS.isEmpty();
            ClientProxy.LOGGER.info(
                "Loaded shape dictionary: {} characters, {} shuangpin codes",
                CHAR_TO_SHAPES.size(),
                CODE_TO_CHARS.size());
        } catch (Exception e) {
            ClientProxy.LOGGER.error("Failed to load shape dictionary", e);
        }
    }
}

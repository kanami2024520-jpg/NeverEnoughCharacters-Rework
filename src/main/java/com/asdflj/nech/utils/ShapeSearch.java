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
 * 支持在普通双拼中给任意一个单字附加 1~2 位形码，用分号分隔：
 *
 * <pre>
 *   xl;mx        -> 想（双拼 xl，形码 mx）
 *   ds;a         -> 东（双拼 ds，形码 a）
 *   xl;mxiids;axi -> 想(xl;mx) + 吃(ii) + 东(ds;a) + 西(xi)
 *   4xjb;raxmlj  -> 字面量 4x + 金(jb;ra) + 线缆(xm lj)
 *   4x`xmlj      -> 4x + 任意一个汉字 + 线缆
 *   `ra          -> 任意一个形码为 ra 的汉字（不知道读音时用）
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
        if (!hasWildcardOrShape(token)) {
            return null;
        }

        // The token may contain literal text around the 双拼 units, e.g. 4xjb;raxmlj.
        // Memoize (tokenPos, namePos) so the literal/code alternatives stay cheap.
        Map<Long, Boolean> memo = new HashMap<>();
        for (int start = 0; start < name.length(); start++) {
            if (matchFrom(token, 0, name, start, memo)) {
                return Boolean.TRUE;
            }
        }
        return Boolean.FALSE;
    }

    /**
     * Used by NEI highlighting: drop the shape parts and keep the 双拼/literal text.
     */
    public static String toShuangpinQuery(String query) {
        ensureLoaded();
        if (!available) {
            return null;
        }
        String token = query.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < token.length();) {
            char c = token.charAt(i);
            if (c == '`') {
                int next = i + 1;
                boolean explicitShape = next < token.length() && token.charAt(next) == ';';
                int shapeStart = explicitShape ? next + 1 : next;
                int skip = 0;
                for (int len = MAX_SHAPE_LENGTH; len >= 1; len--) {
                    if (shapeStart + len <= token.length()) {
                        String shape = token.substring(shapeStart, shapeStart + len);
                        if (isAsciiLower(shape) && !allowedByShape(shape).isEmpty()) {
                            skip = len;
                            break;
                        }
                    }
                }
                if (skip > 0) {
                    i = shapeStart + skip;
                    continue;
                }
                i = next;
                continue;
            }
            if (c == ';' && i >= 2) {
                String code = token.substring(i - 2, i);
                int skip = 0;
                for (int len = MAX_SHAPE_LENGTH; len >= 1; len--) {
                    if (i + 1 + len <= token.length()) {
                        String shape = token.substring(i + 1, i + 1 + len);
                        if (isAsciiLower(shape) && !allowedChars(code, shape).isEmpty()) {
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
     * Match a token that may mix literal text and [2-letter 双拼][;optional shape] units.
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

        // Backtick forms:
        // ` -> any one Han character (whole code wildcard)
        // `ra -> any character with shape ra
        // `;ra -> same, explicit separator
        if (token.charAt(tokenPos) == '`') {
            int next = tokenPos + 1;
            boolean explicitShape = next < token.length() && token.charAt(next) == ';';
            int shapeStart = explicitShape ? next + 1 : next;
            for (int len = 1; len <= MAX_SHAPE_LENGTH; len++) {
                if (shapeStart + len > token.length()) {
                    break;
                }
                String shape = token.substring(shapeStart, shapeStart + len);
                if (!isAsciiLower(shape)) {
                    continue;
                }
                Set<Character> allowed = allowedByShape(shape);
                if (allowed.isEmpty()) {
                    continue;
                }
                if (allowed.contains(nameChar) && matchFrom(token, shapeStart + len, name, namePos + 1, memo)) {
                    memo.put(key, Boolean.TRUE);
                    return true;
                }
            }
            if (!explicitShape && CHAR_TO_SHAPES.containsKey(nameChar)
                && matchFrom(token, next, name, namePos + 1, memo)) {
                memo.put(key, Boolean.TRUE);
                return true;
            }
        }

        // Try a 双拼 unit first, so a valid code is not accidentally eaten as literal text.
        if (tokenPos + 2 <= token.length()) {
            String code = token.substring(tokenPos, tokenPos + 2);
            if (isAsciiLower(code) && CODE_TO_CHARS.containsKey(code)) {
                int next = tokenPos + 2;
                if (next < token.length() && token.charAt(next) == ';') {
                    int shapeStart = next + 1;
                    for (int len = 1; len <= MAX_SHAPE_LENGTH; len++) {
                        if (shapeStart + len > token.length()) {
                            break;
                        }
                        String shape = token.substring(shapeStart, shapeStart + len);
                        if (!isAsciiLower(shape)) {
                            continue;
                        }
                        Set<Character> allowed = allowedChars(code, shape);
                        if (allowed.isEmpty()) {
                            continue;
                        }
                        if (allowed.contains(nameChar) && matchFrom(token, shapeStart + len, name, namePos + 1, memo)) {
                            memo.put(key, Boolean.TRUE);
                            return true;
                        }
                    }
                } else {
                    Set<Character> allowed = allowedChars(code, null);
                    if (allowed.contains(nameChar) && matchFrom(token, next, name, namePos + 1, memo)) {
                        memo.put(key, Boolean.TRUE);
                        return true;
                    }
                }
            }
        }

        // Literal text, e.g. the "4x" in "4xjb;raxmlj".
        if (Character.toLowerCase(token.charAt(tokenPos)) == Character.toLowerCase(nameChar)
            && matchFrom(token, tokenPos + 1, name, namePos + 1, memo)) {
            memo.put(key, Boolean.TRUE);
            return true;
        }

        memo.put(key, Boolean.FALSE);
        return false;
    }

    private static boolean hasWildcardOrShape(String token) {
        if (token.indexOf('`') >= 0) {
            return true;
        }
        for (int i = 0; i < token.length(); i++) {
            if (token.charAt(i) != ';' || i < 2) {
                continue;
            }
            String code = token.substring(i - 2, i);
            if (!isAsciiLower(code) || !CODE_TO_CHARS.containsKey(code)) {
                continue;
            }
            for (int len = 1; len <= MAX_SHAPE_LENGTH; len++) {
                if (i + 1 + len > token.length()) {
                    break;
                }
                String shape = token.substring(i + 1, i + 1 + len);
                if (isAsciiLower(shape) && !allowedChars(code, shape).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Set<Character> allowedByShape(String shape) {
        Set<Character> chars = SHAPE_TO_CHARS.get(shape);
        return chars == null ? Collections.emptySet() : chars;
    }

    private static Set<Character> allowedChars(String code, String shape) {
        String key = code + '\u0000' + (shape == null ? "" : shape);
        return ALLOWED_CACHE.computeIfAbsent(key, ignored -> {
            Set<Character> chars = CODE_TO_CHARS.get(code);
            if (chars == null || chars.isEmpty()) {
                return Collections.emptySet();
            }
            if (shape == null || shape.isEmpty()) {
                return chars;
            }
            Set<Character> result = new HashSet<>();
            for (Character c : chars) {
                Set<String> shapes = CHAR_TO_SHAPES.get(c);
                if (shapes != null && shapes.contains(shape)) {
                    result.add(c);
                }
            }
            return result;
        });
    }

    private static boolean isAsciiLower(String s) {
        if (s.isEmpty()) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 'a' || c > 'z') {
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

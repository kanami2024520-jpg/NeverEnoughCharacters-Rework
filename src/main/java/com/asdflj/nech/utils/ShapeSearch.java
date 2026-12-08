package com.asdflj.nech.utils;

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

import com.asdflj.nech.integration.nei.ButtonConstants;
import com.asdflj.nech.integration.nei.NEIConfig;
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
 * </pre>
 *
 * 带分号的 token 才会进入这里；不带分号的 token 仍然走原来的 PinIn 双拼/全拼逻辑。
 */
public final class ShapeSearch {

    private static final int MAX_SHAPE_LENGTH = 2;
    private static final int MAX_UNITS = 16;
    private static final int MAX_PARSES = 64;

    private static final Map<String, Set<Character>> CODE_TO_CHARS = new HashMap<>();
    private static final Map<Character, Set<String>> CHAR_TO_SHAPES = new HashMap<>();
    private static final Map<String, Set<Character>> ALLOWED_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, List<List<Unit>>> PARSE_CACHE = new ConcurrentHashMap<>();

    private static volatile boolean loaded = false;
    private static volatile boolean available = false;

    private ShapeSearch() {}

    public static boolean isShapeQuery(CharSequence query) {
        if (query == null) {
            return false;
        }
        String s = query.toString();
        if (s.indexOf(';') < 0 || s.startsWith(";")) {
            return false;
        }
        try {
            return NEIConfig.getConfigValue(ButtonConstants.SHAPE_MARKER);
        } catch (Throwable ignored) {
            // NEI config may not be ready during very early startup; default to enabled.
            return true;
        }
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
        List<List<Unit>> parses = parse(token);
        if (parses.isEmpty()) {
            return null;
        }
        for (List<Unit> units : parses) {
            if (!units.isEmpty() && matches(name, units)) {
                return Boolean.TRUE;
            }
        }
        return Boolean.FALSE;
    }

    /**
     * Used by NEI highlighting: drop the shape part and keep the 双拼 codes.
     */
    public static String toShuangpinQuery(String query) {
        ensureLoaded();
        if (!available) {
            return null;
        }
        List<List<Unit>> parses = parse(query.toLowerCase(Locale.ROOT));
        if (parses.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Unit unit : parses.get(0)) {
            sb.append(unit.code);
        }
        return sb.toString();
    }

    public static void refresh() {
        PARSE_CACHE.clear();
        ALLOWED_CACHE.clear();
    }

    private static List<List<Unit>> parse(String token) {
        return PARSE_CACHE.computeIfAbsent(token, key -> {
            List<List<Unit>> result = new ArrayList<>();
            parseFrom(key, 0, new ArrayList<Unit>(), result);
            return result;
        });
    }

    private static void parseFrom(String token, int pos, List<Unit> units, List<List<Unit>> out) {
        if (out.size() >= MAX_PARSES) {
            return;
        }
        if (pos == token.length()) {
            out.add(new ArrayList<>(units));
            return;
        }
        if (units.size() >= MAX_UNITS || pos + 2 > token.length()) {
            return;
        }

        String code = token.substring(pos, pos + 2);
        if (!isAsciiLower(code) || !CODE_TO_CHARS.containsKey(code)) {
            return;
        }

        int next = pos + 2;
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
                units.add(new Unit(code, shape, allowed));
                parseFrom(token, shapeStart + len, units, out);
                units.remove(units.size() - 1);
                if (out.size() >= MAX_PARSES) {
                    return;
                }
            }
            return;
        }

        units.add(new Unit(code, null, allowedChars(code, null)));
        parseFrom(token, next, units, out);
        units.remove(units.size() - 1);
    }

    private static boolean matches(String name, List<Unit> units) {
        int nameLength = name.length();
        int unitCount = units.size();
        if (unitCount == 0 || nameLength < unitCount) {
            return false;
        }
        for (int start = 0; start + unitCount <= nameLength; start++) {
            boolean ok = true;
            for (int i = 0; i < unitCount; i++) {
                if (!units.get(i).allowed.contains(name.charAt(start + i))) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                return true;
            }
        }
        return false;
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

    private static final class Unit {

        private final String code;
        private final String shape;
        private final Set<Character> allowed;

        private Unit(String code, String shape, Set<Character> allowed) {
            this.code = code;
            this.shape = shape;
            this.allowed = allowed;
        }
    }
}

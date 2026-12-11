package com.asdflj.nech.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Resolves arbitrary text into 小鹤双拼 + 形码 candidates.
 *
 * <p>
 * This class is deliberately free of Minecraft/NEI dependencies so the
 * {@code /nech code} command, tooltips and future platform adapters can share
 * the same lookup.
 * </p>
 */
public final class CodeLookup {

    private final ShapeMatcher matcher;

    public CodeLookup(ShapeMatcher matcher) {
        this.matcher = matcher;
    }

    /**
     * Splits text into Han characters and literal runs. Unknown Han characters
     * are still returned as char units (with no readings) so callers can report
     * them.
     */
    public List<Unit> resolve(String text) {
        List<Unit> units = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        for (int i = 0; i < text.length();) {
            int codePoint = text.codePointAt(i);
            int width = Character.charCount(codePoint);
            if (isHan(codePoint) && codePoint <= Character.MAX_VALUE) {
                flushLiteral(units, literal);
                char c = (char) codePoint;
                units.add(Unit.ofChar(new String(Character.toChars(codePoint)), matcher.readings(c)));
            } else {
                literal.appendCodePoint(codePoint);
            }
            i += width;
        }
        flushLiteral(units, literal);
        return units;
    }

    /**
     * 双拼 only, using the first reading of every character.
     */
    public String shuangpin(String text) {
        return join(text, false, false);
    }

    /**
     * Shortest 双拼 + 形码 per character, using the first reading.
     */
    public String shortest(String text) {
        return join(text, true, false);
    }

    /**
     * Longest 双拼 + 形码 per character, using the first reading.
     */
    public String longest(String text) {
        return join(text, true, true);
    }

    private String join(String text, boolean withShape, boolean longest) {
        StringBuilder sb = new StringBuilder();
        for (Unit unit : resolve(text)) {
            if (unit.isLiteral()) {
                sb.append(unit.text());
                continue;
            }
            List<ShapeMatcher.Reading> readings = unit.readings();
            if (readings.isEmpty()) {
                sb.append('?');
                continue;
            }
            ShapeMatcher.Reading reading = readings.get(0);
            sb.append(reading.shuangpin());
            List<String> shapes = reading.shapes();
            if (withShape && !shapes.isEmpty()) {
                sb.append(longest ? shapes.get(shapes.size() - 1) : shapes.get(0));
            }
        }
        return sb.toString();
    }

    private static void flushLiteral(List<Unit> units, StringBuilder literal) {
        if (literal.length() > 0) {
            units.add(Unit.literal(literal.toString()));
            literal.setLength(0);
        }
    }

    private static boolean isHan(int codePoint) {
        return Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN;
    }

    public static final class Unit {

        private final String text;
        private final List<ShapeMatcher.Reading> readings;
        private final boolean literal;

        private Unit(String text, List<ShapeMatcher.Reading> readings, boolean literal) {
            this.text = text;
            this.readings = readings;
            this.literal = literal;
        }

        public static Unit ofChar(String text, List<ShapeMatcher.Reading> readings) {
            return new Unit(text, readings, false);
        }

        public static Unit literal(String text) {
            return new Unit(text, Collections.emptyList(), true);
        }

        public String text() {
            return text;
        }

        public List<ShapeMatcher.Reading> readings() {
            return readings;
        }

        public boolean isLiteral() {
            return literal;
        }
    }
}

package com.asdflj.nech.core;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import me.towdium.pinin.Keyboard;

/**
 * Immutable configuration for {@link CoreMatchEngine}.
 */
public final class SearchOptions {

    public final Keyboard keyboard;
    public final Set<FuzzyFlag> fuzzyFlags;
    public final boolean shapeMarker;

    public SearchOptions(Keyboard keyboard, Set<FuzzyFlag> fuzzyFlags, boolean shapeMarker) {
        this.keyboard = keyboard;
        EnumSet<FuzzyFlag> flags = EnumSet.noneOf(FuzzyFlag.class);
        if (fuzzyFlags != null) {
            flags.addAll(fuzzyFlags);
        }
        this.fuzzyFlags = Collections.unmodifiableSet(flags);
        this.shapeMarker = shapeMarker;
    }

    public boolean fuzzy(FuzzyFlag flag) {
        return fuzzyFlags.contains(flag);
    }
}

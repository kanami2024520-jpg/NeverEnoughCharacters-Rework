package com.asdflj.nech.core;

import java.io.InputStream;

import me.towdium.pinin.PinIn;

/**
 * Platform-independent normal pinyin/shuangpin + shape matching engine.
 *
 * <p>
 * This class owns PinIn, the keyboard/fuzzy configuration and the shape
 * matcher. Platform adapters are responsible for text middleware, query
 * preprocessing and result highlighting.
 * </p>
 */
public final class CoreMatchEngine implements SearchEngine {

    private final PinIn pinIn;
    private final ShapeMatcher shapeMatcher;
    private final CodeLookup codeLookup;
    private volatile SearchOptions options;

    public CoreMatchEngine(InputStream shapeData) {
        this.pinIn = (new PinIn(new PinInLoader())).config()
            .accelerate(true)
            .commit();
        this.shapeMatcher = new ShapeMatcher(shapeData);
        this.codeLookup = new CodeLookup(this.shapeMatcher);
    }

    public void configure(SearchOptions options) {
        this.options = options;
        pinIn.config()
            .fZh2Z(options.fuzzy(FuzzyFlag.ZH2Z))
            .fSh2S(options.fuzzy(FuzzyFlag.SH2S))
            .fCh2C(options.fuzzy(FuzzyFlag.CH2C))
            .fAng2An(options.fuzzy(FuzzyFlag.ANG2AN))
            .fIng2In(options.fuzzy(FuzzyFlag.ING2IN))
            .fEng2En(options.fuzzy(FuzzyFlag.ENG2EN))
            .fU2V(options.fuzzy(FuzzyFlag.U2V))
            .keyboard(options.keyboard)
            .commit();
        shapeMatcher.refresh();
    }

    public boolean normalContains(String text, String query) {
        return pinIn.contains(text, query);
    }

    /**
     * Shape fallback. The platform adapter should call this after
     * {@link #normalContains} returns false.
     */
    public Boolean shapeMatch(String text, String query) {
        SearchOptions current = options;
        if (current == null || !current.shapeMarker || query == null || query.length() < 3) {
            return Boolean.FALSE;
        }
        return shapeMatcher.match(text, query);
    }

    @Override
    public boolean matches(String text, String query) {
        if (normalContains(text, query)) {
            return true;
        }
        return Boolean.TRUE.equals(shapeMatch(text, query));
    }

    public PinIn pinIn() {
        return pinIn;
    }

    public ShapeMatcher shapeMatcher() {
        return shapeMatcher;
    }

    public CodeLookup codeLookup() {
        return codeLookup;
    }

    public void refresh() {
        shapeMatcher.refresh();
    }
}

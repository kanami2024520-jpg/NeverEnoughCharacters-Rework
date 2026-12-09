package com.asdflj.nech.core;

import java.util.function.BiConsumer;

import me.towdium.pinin.DictLoader;

/**
 * PinIn dictionary loader with the extra characters used by GTNH item names.
 */
public final class PinInLoader extends DictLoader.Default {

    @Override
    public void load(BiConsumer<Character, String[]> feed) {
        super.load(feed);
        feed.accept('鿏', new String[] { "mai4" });
        feed.accept('鿔', new String[] { "ge1" });
        feed.accept('鿭', new String[] { "ni3" });
        feed.accept('鿬', new String[] { "tian2" });
        feed.accept('鿫', new String[] { "ao4" });
        feed.accept('\ue900', new String[] { "lu2" });
        feed.accept('\ue901', new String[] { "du4" });
        feed.accept('\ue902', new String[] { "xi3" });
        feed.accept('\ue903', new String[] { "bo1" });
        feed.accept('\ue904', new String[] { "hei1" });
        feed.accept('\ue906', new String[] { "da2" });
        feed.accept('\ue907', new String[] { "lun2" });
        feed.accept('\ue910', new String[] { "fu1" });
        feed.accept('\ue912', new String[] { "li4" });
    }
}

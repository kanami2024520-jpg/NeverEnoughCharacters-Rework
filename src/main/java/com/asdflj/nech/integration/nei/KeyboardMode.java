package com.asdflj.nech.integration.nei;

import com.asdflj.nech.NechConfig;
import com.asdflj.nech.utils.Match;

import codechicken.nei.NEIClientConfig;

/**
 * NEI-selectable keyboard mode.
 *
 * <p>
 * The first entry is 全拼, then 小鹤 + 形码辅助, then the other PinIn shuangpin
 * schemes. The selected value is stored in the NEI config so it survives a
 * restart.
 * </p>
 */
public final class KeyboardMode {

    public static final int DEFAULT_INDEX = 1;

    public enum Mode {

        QUANPIN(NechConfig.Spell.QUANPIN, false),
        XIAOHE_SHAPE(NechConfig.Spell.XIAOHE, true),
        XIAOHE(NechConfig.Spell.XIAOHE, false),
        ZIRANMA(NechConfig.Spell.ZIRANMA, false),
        DAQIAN(NechConfig.Spell.DAQIAN, false),
        SOUGOU(NechConfig.Spell.SOUGOU, false),
        GUOBIAO(NechConfig.Spell.GUOBIAO, false),
        MICROSOFT(NechConfig.Spell.MICROSOFT, false),
        PINYINPP(NechConfig.Spell.PINYINPP, false),
        ZIGUANG(NechConfig.Spell.ZIGUANG, false);

        public final NechConfig.Spell spell;
        public final boolean shapeMarker;

        Mode(NechConfig.Spell spell, boolean shapeMarker) {
            this.spell = spell;
            this.shapeMarker = shapeMarker;
        }
    }

    private static final Mode[] MODES = Mode.values();

    private KeyboardMode() {}

    public static int count() {
        return MODES.length;
    }

    public static int selectedIndex() {
        try {
            return NEIClientConfig.global.config.getTag(ButtonConstants.KEYBOARD_MODE)
                .getIntValue(DEFAULT_INDEX);
        } catch (Throwable ignored) {
            return DEFAULT_INDEX;
        }
    }

    public static boolean isShapeMarkerEnabled() {
        int index = selectedIndex();
        if (index < 0 || index >= MODES.length) {
            index = DEFAULT_INDEX;
        }
        return MODES[index].shapeMarker;
    }

    public static void apply(int index) {
        if (index < 0 || index >= MODES.length) {
            index = DEFAULT_INDEX;
        }
        NechConfig.KeyboardType = MODES[index].spell;
        Match.onConfigChange();
    }

    public static void applySelected() {
        apply(selectedIndex());
    }
}

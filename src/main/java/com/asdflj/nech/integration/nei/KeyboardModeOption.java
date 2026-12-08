package com.asdflj.nech.integration.nei;

import codechicken.nei.config.OptionCycled;

/**
 * NEI option that cycles through 全拼, 小鹤 + 形码辅助, and the other PinIn
 * shuangpin schemes.
 */
public class KeyboardModeOption extends OptionCycled {

    public KeyboardModeOption() {
        super(ButtonConstants.KEYBOARD_MODE, KeyboardMode.count(), true);
    }

    @Override
    public int value() {
        int value = getTag().getIntValue(KeyboardMode.DEFAULT_INDEX);
        if (value < 0 || value >= KeyboardMode.count()) {
            return KeyboardMode.DEFAULT_INDEX;
        }
        return value;
    }

    @Override
    public boolean onClick(int button) {
        boolean changed = cycle();
        if (changed) {
            KeyboardMode.apply(value());
        }
        return changed;
    }
}

package com.asdflj.nech.integration.nei;

import com.asdflj.nech.NeverEnoughCharacters;
import com.asdflj.nech.Tags;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;

public class NEIConfig implements IConfigureNEI {

    public NEIConfig() {}

    public void loadConfig() {
        API.addSearchProvider(new NechSearchParserProvider());
        API.addSearchProvider(new NechTooltipSearchParserProvider());
    }

    public String getName() {
        return NeverEnoughCharacters.MOD_NAME;
    }

    public String getVersion() {
        return Tags.VERSION;
    }
}

package com.asdflj.nech.utils;

import static com.asdflj.nech.utils.Match.inputMiddleware;
import static com.asdflj.nech.utils.Match.textMiddleware;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

import com.asdflj.nech.NechConfig;

public class PinInPlugin implements Runnable {

    @Override
    public void run() {
        textMiddleware.clear();
        inputMiddleware.clear();
        LuaPlugin.list.clear();
        if (!NechConfig.EnableLuaRules) {
            return;
        }

        LuaPlugin.loadLuaScript();

        textMiddleware.add(new ITextFunction<>() {

            @Override
            public String apply(String s) {
                for (LuaPlugin.LuaObject o : LuaPlugin.list) {
                    s = o.textHandler(s);
                }
                return s;
            }

            @Override
            public int index() {
                return 90;
            }
        });

        inputMiddleware.add(new IInputFunction<>() {

            @Override
            public Set<String> apply(String s) {
                Set<String> set = new HashSet<>();
                for (LuaPlugin.LuaObject o : LuaPlugin.list) {
                    Set<String> r = o.inputHandler(s);
                    if (r != null) {
                        set.addAll(r);
                    }
                }
                return set;
            }

            @Override
            public int index() {
                return 90;
            }
        });

        textMiddleware.sort(Comparator.comparing(IIndexFunction::index));
        inputMiddleware.sort(Comparator.comparing(IIndexFunction::index));
    }

    public static void reload() {
        new PinInPlugin().run();
    }
}

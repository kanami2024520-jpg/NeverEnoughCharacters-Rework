package com.asdflj.nech.utils;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaNil;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.jse.JsePlatform;

import com.asdflj.nech.proxy.ClientProxy;

import cpw.mods.fml.relauncher.FMLInjectionData;

public class LuaPlugin {

    static Globals globals = JsePlatform.standardGlobals();
    public static List<LuaObject> list = new ArrayList<>();

    private static final String[] BUNDLED_SCRIPTS = { "common.lua", "gtnh.lua" };

    public static List<LuaObject> readLuaFiles(String directoryPath) {
        List<LuaObject> result = new ArrayList<>();
        File directory = new File(directoryPath);
        if (!directory.exists() || !directory.isDirectory()) {
            directory.mkdirs();
        }

        File[] luaFiles = directory.listFiles((dir, name) -> name.endsWith(".lua"));
        if (luaFiles == null) {
            return result;
        }

        for (File luaFile : luaFiles) {
            ClientProxy.LOGGER.info("读取文件: {}", luaFile.getName());
            Path path = Paths.get(luaFile.getAbsolutePath());
            try {
                result.add(new LuaObject(path));
            } catch (Exception ignored) {
                ClientProxy.LOGGER.info("无效文件: {}", luaFile.getName());
                ClientProxy.sendToPlayer("nech.message.lua_script.invalid_file", luaFile.getName());
            }
        }
        return result;
    }

    public static void loadLuaScript() {
        list.clear();
        File directory = new File((File) FMLInjectionData.data()[6], "pinin");
        if (!directory.exists() && !directory.mkdirs()) {
            ClientProxy.LOGGER.warn("无法创建 pinin 目录");
            return;
        }
        for (String name : BUNDLED_SCRIPTS) {
            ensureBundledScript(directory, name);
        }
        list.addAll(readLuaFiles(directory.getPath()));
    }

    private static void ensureBundledScript(File directory, String name) {
        File target = new File(directory, name);
        if (target.exists()) {
            return;
        }
        try (InputStream in = LuaPlugin.class.getResourceAsStream("/assets/nech/lua/" + name)) {
            if (in != null) {
                Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            ClientProxy.LOGGER.warn("无法释放内置 Lua 脚本: " + name, e);
        }
    }

    public static void reloadLuaScript() {
        loadLuaScript();
        Match.refresh();
    }

    public static class LuaObject {

        private final LuaValue text_handler;
        private final LuaValue input_handler;
        private final LuaValue name;

        public LuaObject(Path path) {
            globals.loadfile(path.toString())
                .call();
            this.text_handler = globals.get("text_handler");
            this.input_handler = globals.get("input_handler");
            this.name = globals.get("name");
        }

        public String textHandler(String t) {
            if (this.text_handler instanceof LuaNil) {
                return t;
            }
            return this.text_handler.call(LuaValue.valueOf(t))
                .checkjstring();
        }

        public String getName() {
            if (this.name instanceof LuaNil) {
                return null;
            }
            return this.name.call()
                .checkjstring();
        }

        public Set<String> inputHandler(String s) {
            if (s.isEmpty() || this.input_handler instanceof LuaNil) return null;
            try {
                LuaTable table = this.input_handler.call(LuaValue.valueOf(s))
                    .checktable();
                Set<String> result = new HashSet<>();
                for (LuaValue key : table.keys()) {
                    LuaValue value = table.get(key);
                    if (!value.isnil()) {
                        result.add(value.checkjstring());
                    }
                }
                return result;
            } catch (Exception ignored) {
                return null;
            }
        }
    }
}

package com.asdflj.nech;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.util.List;

import net.minecraft.client.resources.I18n;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;

import com.asdflj.nech.proxy.ClientProxy;
import com.asdflj.nech.utils.Match;
import com.asdflj.nech.utils.PinInPlugin;
import com.asdflj.nech.utils.Profiler;
import com.google.gson.GsonBuilder;

public class NechCommand extends CommandBase {

    @Override
    public String getCommandName() {
        return "nech";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/nech <reload|mode|fuzzy|lua|verbose|profile> [value]";
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 1 && "reload".equalsIgnoreCase(args[0])) {
            ClientProxy.sendToPlayer("nech.message.reload");
            NechConfig.reload();
            PinInPlugin.reload();
            Match.onConfigChange();
            ClientProxy.sendToPlayer("nech.message.done");
            return;
        }

        if (args.length == 1 && "profile".equalsIgnoreCase(args[0])) {
            runProfile(sender);
            return;
        }

        if (args.length == 2) {
            String key = args[0].toLowerCase();
            String value = args[1].toLowerCase();
            switch (key) {
                case "mode":
                    setMode(sender, value);
                    return;
                case "fuzzy":
                    setFuzzy(sender, value);
                    return;
                case "lua":
                    setLua(sender, value);
                    return;
                case "verbose":
                    setVerbose(sender, value);
                    return;
                default:
                    break;
            }
        }

        message(sender, "nech.message.usage", getCommandUsage(sender));
    }

    private static void setMode(ICommandSender sender, String value) {
        try {
            NechConfig.setMode(value);
            Match.onConfigChange();
            message(sender, "nech.message.mode", value);
        } catch (IllegalArgumentException e) {
            message(sender, "nech.message.invalid", value);
        }
    }

    private static void setFuzzy(ICommandSender sender, String value) {
        Boolean bool = parseBoolean(value);
        if (bool == null) {
            message(sender, "nech.message.invalid", value);
            return;
        }
        NechConfig.setFuzzy(bool);
        Match.onConfigChange();
        message(sender, "nech.message.set", "fuzzy", bool);
    }

    private static void setLua(ICommandSender sender, String value) {
        Boolean bool = parseBoolean(value);
        if (bool == null) {
            message(sender, "nech.message.invalid", value);
            return;
        }
        NechConfig.setLuaRules(bool);
        PinInPlugin.reload();
        Match.onConfigChange();
        message(sender, "nech.message.set", "lua", bool);
    }

    private static void setVerbose(ICommandSender sender, String value) {
        Boolean bool = parseBoolean(value);
        if (bool == null) {
            message(sender, "nech.message.invalid", value);
            return;
        }
        NechConfig.enableVerbose = bool;
        message(sender, "nech.message.set", "verbose", bool);
    }

    private static Boolean parseBoolean(String value) {
        switch (value) {
            case "true":
            case "on":
            case "1":
            case "开":
                return Boolean.TRUE;
            case "false":
            case "off":
            case "0":
            case "关":
                return Boolean.FALSE;
            default:
                return null;
        }
    }

    private static void message(ICommandSender sender, String key, Object... args) {
        sender.addChatMessage(new ChatComponentTranslation(key, args));
    }

    private static void runProfile(ICommandSender sender) {
        Thread t = new Thread(() -> {
            sender.addChatMessage(new ChatComponentText(I18n.format("chat.start")));
            Profiler.Report r = Profiler.run();

            try {
                FileOutputStream fos = new FileOutputStream("logs/necharacters-profiler.txt");
                Throwable var3 = null;

                try {
                    OutputStreamWriter osw = new OutputStreamWriter(fos);
                    osw.write(
                        (new GsonBuilder()).setPrettyPrinting()
                            .create()
                            .toJson(r));
                    osw.flush();
                    sender.addChatMessage(new ChatComponentText(I18n.format("chat.saved")));
                } catch (Throwable var13) {
                    var3 = var13;
                    throw var13;
                } finally {
                    if (fos != null) {
                        if (var3 != null) {
                            try {
                                fos.close();
                            } catch (Throwable var12) {
                                var3.addSuppressed(var12);
                            }
                        } else {
                            fos.close();
                        }
                    }
                }
            } catch (IOException var15) {
                sender.addChatMessage(new ChatComponentText(I18n.format("chat.save_error", new Object[0])));
            }
        });
        t.setPriority(1);
        t.start();
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "reload", "mode", "fuzzy", "lua", "verbose", "profile");
        }
        if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "mode":
                    return getListOfStringsMatchingLastWord(args, "quanpin", "xiaohe", "xiaohe_shape");
                case "fuzzy":
                case "lua":
                case "verbose":
                    return getListOfStringsMatchingLastWord(args, "true", "false");
                default:
                    return null;
            }
        }
        return null;
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }
}

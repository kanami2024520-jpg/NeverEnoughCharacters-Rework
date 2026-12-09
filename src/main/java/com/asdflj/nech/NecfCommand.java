package com.asdflj.nech;

import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentTranslation;

import com.asdflj.nech.utils.Match;
import com.asdflj.nech.utils.PinInPlugin;

public class NecfCommand extends CommandBase {

    @Override
    public String getCommandName() {
        return "necf";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/necf <reload|mode|keyboard|shape|fuzzy|lua> [value]";
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 1 && "reload".equalsIgnoreCase(args[0])) {
            NechConfig.reload();
            PinInPlugin.reload();
            Match.onConfigChange();
            message(sender, "necf.message.reload");
            return;
        }

        if (args.length != 2) {
            message(sender, "necf.message.usage");
            return;
        }

        String key = args[0].toLowerCase();
        String value = args[1].toLowerCase();
        try {
            switch (key) {
                case "mode":
                    NechConfig.setMode(value);
                    Match.onConfigChange();
                    message(sender, "necf.message.mode", value);
                    break;
                case "keyboard":
                    NechConfig.setKeyboardMode(value);
                    Match.onConfigChange();
                    message(sender, "necf.message.set", key, value);
                    break;
                case "shape": {
                    Boolean bool = parseBoolean(value);
                    if (bool == null) {
                        message(sender, "necf.message.invalid", value);
                        return;
                    }
                    NechConfig.setShapeMarker(bool);
                    Match.onConfigChange();
                    message(sender, "necf.message.set", key, bool);
                    break;
                }
                case "fuzzy": {
                    Boolean bool = parseBoolean(value);
                    if (bool == null) {
                        message(sender, "necf.message.invalid", value);
                        return;
                    }
                    NechConfig.setFuzzy(bool);
                    Match.onConfigChange();
                    message(sender, "necf.message.set", key, bool);
                    break;
                }
                case "lua": {
                    Boolean bool = parseBoolean(value);
                    if (bool == null) {
                        message(sender, "necf.message.invalid", value);
                        return;
                    }
                    NechConfig.setLuaRules(bool);
                    PinInPlugin.reload();
                    Match.onConfigChange();
                    message(sender, "necf.message.set", key, bool);
                    break;
                }
                default:
                    message(sender, "necf.message.usage");
            }
        } catch (IllegalArgumentException e) {
            message(sender, "necf.message.invalid", value);
        }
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

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "reload", "mode", "keyboard", "shape", "fuzzy", "lua");
        }
        if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "mode":
                    return getListOfStringsMatchingLastWord(args, "quanpin", "xiaohe", "xiaohe_shape");
                case "keyboard":
                    return getListOfStringsMatchingLastWord(args, "quanpin", "xiaohe");
                case "shape":
                case "fuzzy":
                case "lua":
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

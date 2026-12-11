package com.asdflj.nech;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.resources.I18n;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;

import com.asdflj.nech.core.CodeLookup;
import com.asdflj.nech.core.ShapeMatcher;
import com.asdflj.nech.proxy.ClientProxy;
import com.asdflj.nech.utils.Match;
import com.asdflj.nech.utils.PinInPlugin;
import com.asdflj.nech.utils.Profiler;
import com.google.gson.GsonBuilder;

public class NechCommand extends CommandBase {

    private static final int MAX_CODE_WORDS = 8;
    private static final int MAX_CODE_CHARS = 24;

    @Override
    public String getCommandName() {
        return "nech";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/nech <reload|mode|fuzzy|lua|verbose|profile|code> [value]";
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length >= 1 && "code".equalsIgnoreCase(args[0])) {
            if (args.length == 1) {
                message(sender, "nech.message.code.empty");
                message(sender, "nech.message.usage", getCommandUsage(sender));
                return;
            }
            handleCode(sender, Arrays.copyOfRange(args, 1, args.length));
            return;
        }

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

    private static void handleCode(ICommandSender sender, String[] words) {
        int shown = 0;
        boolean truncated = false;
        for (String raw : words) {
            if (raw == null || raw.isEmpty()) {
                continue;
            }
            if (shown >= MAX_CODE_WORDS) {
                truncated = true;
                break;
            }
            if (shown > 0) {
                sender.addChatMessage(new ChatComponentText(EnumChatFormatting.DARK_GRAY + "────────────"));
            }
            printCodeBlock(sender, truncate(raw, MAX_CODE_CHARS));
            shown++;
        }
        if (truncated) {
            message(sender, "nech.message.code.too_many", MAX_CODE_WORDS);
        }
        if (!NechConfig.isShapeMarkerEnabled()) {
            String mode = NechConfig.KeyboardType.name()
                .toLowerCase(Locale.ROOT);
            message(sender, "nech.message.code.mode_hint", mode);
        }
    }

    private static void printCodeBlock(ICommandSender sender, String word) {
        CodeLookup lookup = Match.codeLookup();
        List<CodeLookup.Unit> units = lookup.resolve(word);
        int total = word.codePointCount(0, word.length());
        int chars = 0;
        boolean multiReading = false;
        for (CodeLookup.Unit unit : units) {
            if (unit.isLiteral()) {
                continue;
            }
            chars++;
            if (unit.readings()
                .size() > 1) {
                multiReading = true;
            }
        }

        String countKey = chars == total ? "nech.message.code.count_chars" : "nech.message.code.count_chars_all";
        sender.addChatMessage(
            new ChatComponentText(
                EnumChatFormatting.GOLD + "["
                    + word
                    + "]"
                    + EnumChatFormatting.RESET
                    + "  "
                    + EnumChatFormatting.GRAY
                    + I18n.format(countKey, total)));

        for (CodeLookup.Unit unit : units) {
            if (unit.isLiteral()) {
                sender.addChatMessage(unitLine(unit.text(), I18n.format("nech.message.code.literal")));
                continue;
            }
            List<ShapeMatcher.Reading> readings = unit.readings();
            if (readings.isEmpty()) {
                sender.addChatMessage(missingLine(unit.text()));
                continue;
            }
            for (ShapeMatcher.Reading reading : readings) {
                sender.addChatMessage(new ChatComponentText(formatCodeRow(unit.text(), reading)));
            }
        }

        String shuangpin = lookup.shuangpin(word);
        String shortest = lookup.shortest(word);
        String longest = lookup.longest(word);
        if (!shuangpin.equals(shortest)) {
            sender.addChatMessage(summaryLine("nech.message.code.shuangpin", shuangpin));
        }
        if (shortest.equals(longest)) {
            sender.addChatMessage(summaryLine("nech.message.code.result", shortest));
        } else {
            sender.addChatMessage(summaryLine("nech.message.code.shortest", shortest));
            sender.addChatMessage(summaryLine("nech.message.code.longest", longest));
        }
        if (multiReading) {
            sender.addChatMessage(
                new ChatComponentText(EnumChatFormatting.DARK_GRAY + I18n.format("nech.message.code.multi_reading")));
        }
    }

    private static ChatComponentText unitLine(String text, String value) {
        return new ChatComponentText("  " + EnumChatFormatting.WHITE + text + EnumChatFormatting.GRAY + ": " + value);
    }

    private static ChatComponentText missingLine(String text) {
        return new ChatComponentText(
            "  " + EnumChatFormatting.WHITE
                + text
                + EnumChatFormatting.GRAY
                + ": "
                + EnumChatFormatting.YELLOW
                + I18n.format("nech.message.code.missing"));
    }

    private static String formatCodeRow(String text, ShapeMatcher.Reading reading) {
        StringBuilder sb = new StringBuilder();
        sb.append("  ")
            .append(EnumChatFormatting.WHITE)
            .append(text)
            .append(EnumChatFormatting.GRAY)
            .append(": ")
            .append(EnumChatFormatting.AQUA)
            .append(reading.shuangpin());
        List<String> shapes = reading.shapes();
        if (shapes.isEmpty()) {
            return sb.toString();
        }
        sb.append(EnumChatFormatting.GRAY)
            .append(" + ")
            .append(EnumChatFormatting.YELLOW)
            .append(String.join("/", shapes))
            .append(EnumChatFormatting.GRAY)
            .append(" → ")
            .append(EnumChatFormatting.GREEN);
        for (int i = 0; i < shapes.size(); i++) {
            if (i > 0) {
                sb.append(" | ");
            }
            sb.append(reading.shuangpin())
                .append(shapes.get(i));
        }
        return sb.toString();
    }

    private static ChatComponentText summaryLine(String key, String value) {
        return new ChatComponentText(
            EnumChatFormatting.GRAY + I18n.format(key) + " " + EnumChatFormatting.GREEN + value);
    }

    private static String truncate(String text, int maxCodePoints) {
        int count = text.codePointCount(0, text.length());
        if (count <= maxCodePoints) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, maxCodePoints)) + "…";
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
            return getListOfStringsMatchingLastWord(
                args,
                "reload",
                "mode",
                "fuzzy",
                "lua",
                "verbose",
                "profile",
                "code");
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

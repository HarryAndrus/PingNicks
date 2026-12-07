package dev.teamnicks;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Map;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/**
 * Client-only command (never sent to the server):
 *   /nicks list
 *   /nicks pingtime [seconds]   how long Cosmic pings stay on screen (default 20)
 * Nicknames are built in and locked, so there are no commands to change them.
 * Named /nicks (not /nick) so it doesn't hide a server's own /nick command.
 */
final class NickCommands {
    private NickCommands() {}

    /** Typed as /pncolortest. Not registered, so it never shows in tab-complete or /help, and is never sent to the server. */
    private static final String HIDDEN_TEST = "pncolortest";

    static void register() {
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            if (!command.trim().equalsIgnoreCase(HIDDEN_TEST)) return true;
            showColorTest();
            return false; // swallow it: nothing reaches the server
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                literal("nicks")
                        .executes(NickCommands::list)
                        .then(literal("list").executes(NickCommands::list))
                        .then(literal("pingtime")
                                .executes(ctx -> {
                                    ctx.getSource().sendFeedback(prefix().append(raw(
                                            "Pings last " + NickConfig.pingSeconds() + " seconds. Change with /nicks pingtime <seconds>")));
                                    return NickConfig.pingSeconds();
                                })
                                .then(argument("seconds", IntegerArgumentType.integer(1, 3600))
                                        .executes(ctx -> {
                                            int seconds = IntegerArgumentType.getInteger(ctx, "seconds");
                                            NickConfig.setPingSeconds(seconds);
                                            ctx.getSource().sendFeedback(prefix().append(raw(
                                                    "Pings now last " + seconds + " seconds")));
                                            return seconds;
                                        })))
        ));
    }

    private static void showColorTest() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui == null) return;
        java.util.Set<String> unique = new java.util.LinkedHashSet<>(NickConfig.colors().keySet());
        unique.addAll(NickConfig.snapshot().keySet());
        java.util.List<String> names = new java.util.ArrayList<>(unique);
        mc.gui.getChat().addMessage(prefix().append(raw("Ping colour test:")));
        for (String name : names) {
            mc.gui.getChat().addMessage(raw("  " + name + " -> ").withStyle(ChatFormatting.DARK_GRAY)
                    .append(NickReplacer.preview(name))
                    .append(raw(" pinged").withStyle(ChatFormatting.WHITE)));
        }
        int spawned = CosmicPingsTest.spawn(names);
        mc.gui.getChat().addMessage(prefix().append(raw(spawned >= 0
                ? "Placed " + spawned + " test ping(s) in front of you (only you can see them)"
                : "Could not place test pings: CosmicPings 6.1 not found")));
    }

    private static int list(CommandContext<FabricClientCommandSource> ctx) {
        Map<String, String> all = NickConfig.snapshot();
        if (all.isEmpty()) {
            ctx.getSource().sendFeedback(prefix().append(raw("No nicknames set")));
            return 0;
        }
        ctx.getSource().sendFeedback(prefix().append(raw(all.size() + " nickname(s)"
                + (NickConfig.isEnabled() ? "" : " [OFF]") + ":")));
        all.forEach((name, nick) -> ctx.getSource().sendFeedback(raw("  " + name).withStyle(ChatFormatting.GRAY)
                .append(raw(" -> ").withStyle(ChatFormatting.DARK_GRAY))
                .append(raw(nick).withStyle(ChatFormatting.AQUA))));
        return all.size();
    }

    /** Text the replacer must leave alone, otherwise "alt1 -> girlscout" would print "girlscout -> girlscout". */
    private static MutableComponent raw(String s) {
        return Component.literal(s).setStyle(Style.EMPTY.withInsertion(NickReplacer.RAW_MARKER));
    }

    private static MutableComponent prefix() {
        return raw("[Nicks] ").withStyle(ChatFormatting.LIGHT_PURPLE);
    }
}

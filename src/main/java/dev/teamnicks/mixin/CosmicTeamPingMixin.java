package dev.teamnicks.mixin;

import dev.teamnicks.InstantPings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks the Cosmic Official Modpack's Team Pings (its jar is compiled against intermediary
 * names, so the targets below use those names and are not remapped).
 * Does nothing if that modpack is not installed, and never crashes if it changes.
 */
@Pseudo
@Mixin(targets = "com.example.mymod.modules.pings.TeamPingModule", remap = false)
public abstract class CosmicTeamPingMixin {

    @Shadow(remap = false)
    private void sendPing() {}

    /** Instead of "/chat a" + waiting for the server, send the ping right now when alliance chat is already on. */
    @Redirect(
            method = "beginPing(Lnet/minecraft/class_310;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/class_634;method_45730(Ljava/lang/String;)V"),
            remap = false, require = 0)
    private void teamnicknames$skipChannelSwitch(ClientPacketListener connection, String command) {
        if (InstantPings.canSkipChannelSwitch()) {
            sendPing();
        } else {
            connection.sendCommand(command);
        }
    }

    @Inject(method = "handleLine(Ljava/lang/String;)Z", at = @At("HEAD"), remap = false, require = 0)
    private void teamnicknames$watchChannel(String line, CallbackInfoReturnable<Boolean> cir) {
        InstantPings.onChatLine(line);
    }

    @Inject(method = "onClientTick(Lnet/minecraft/class_310;)V", at = @At("HEAD"), remap = false, require = 0)
    private void teamnicknames$tick(Minecraft client, CallbackInfo ci) {
        InstantPings.onTick(client.player, client.level);
    }
}

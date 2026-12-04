package dev.teamnicks.mixin;

import dev.teamnicks.NickConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;
import java.util.Objects;

/**
 * Cosmic Official Modpack's ping list:
 *  - pings last "pingSeconds" (default 20) instead of 2 minutes;
 *  - a new ping no longer deletes the same player's earlier ping, so spammed pings all show.
 *    Only an exact repeat (same player, world and block) is replaced, which stops your own
 *    ping showing twice when the server echoes it back.
 */
@Pseudo
@Mixin(targets = "com.example.mymod.modules.pings.PingStore", remap = false)
public abstract class CosmicPingStoreMixin {
    /** The modpack removes pings after 120000 ms (2 minutes). Use "pingSeconds" from teamnicknames.json instead (default 20). */
    @ModifyConstant(method = "lambda$tick$1", constant = @Constant(longValue = 120000L), remap = false, require = 0)
    private static long teamnicknames$pingLifetime(long modpackLifetimeMs) {
        NickConfig.pollForChanges();
        return NickConfig.pingSeconds() * 1000L;
    }

    /** Original rule: "remove the existing ping if it is from the same player". Narrow it to the same spot too. */
    @Inject(method = "lambda$add$0", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void teamnicknames$keepSpammedPings(@Coerce Object added, @Coerce Object existing,
                                                       CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        try {
            cir.setReturnValue(teamnicknames$same(added, existing, "world")
                    && teamnicknames$same(added, existing, "x")
                    && teamnicknames$same(added, existing, "y")
                    && teamnicknames$same(added, existing, "z"));
        } catch (ReflectiveOperationException | RuntimeException e) {
            // Ping changed shape in a modpack update: keep the modpack's own behaviour.
        }
    }

    @Unique
    private static boolean teamnicknames$same(Object a, Object b, String accessor) throws ReflectiveOperationException {
        Method m = a.getClass().getMethod(accessor);
        return Objects.equals(m.invoke(a), m.invoke(b));
    }
}

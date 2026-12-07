package dev.teamnicks.mixin;

import dev.teamnicks.PingBeamColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Iterator;

/**
 * CosmicPings 6.1 draws every beam in one colour (cp.n.b, via cp.k.a(pose, buffers, rgb, alpha)).
 * Each beam is a bare {x, y, z, alpha} array, so we remember which one is being drawn and give it
 * the colour of the player whose ping sits at that spot. Obfuscated names; does nothing if they change.
 */
@Pseudo
@Mixin(targets = "cp.n", remap = false)
public abstract class CosmicPingsBeamMixin {
    private static final String DRAW = "b(Lnet/fabricmc/fabric/api/client/rendering/v1/world/WorldRenderContext;)V";

    @Redirect(method = DRAW,
            at = @At(value = "INVOKE", target = "Ljava/util/Iterator;next()Ljava/lang/Object;", ordinal = 0),
            remap = false, require = 0)
    private static Object teamnicknames$rememberBeam(Iterator<?> it) {
        Object next = it.next();
        PingBeamColors.current(next);
        return next;
    }

    @ModifyArg(method = DRAW,
            at = @At(value = "INVOKE",
                    target = "Lcp/k;a(Lnet/minecraft/class_4587;Lnet/minecraft/class_4597$class_4598;IF)V"),
            index = 2, remap = false, require = 0)
    private static int teamnicknames$beamColor(int rgb) {
        return PingBeamColors.colorFor(rgb);
    }
}

package dev.teamnicks;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.UUID;

/**
 * Drops local-only fake pings into CosmicPings 6.x so name colours and nicknames can be checked
 * on real ping labels. Nothing is sent to the CosmicPings server or the game server.
 *
 * CosmicPings is obfuscated; this relies on its 6.1 layout:
 *   cp.r       ping list  (static a() -> instance, a(cp.q) adds a ping)
 *   cp.q       one ping   (UUID, player, BlockPos, hp, server, dimension, cp.q$a kind, location, colour)
 */
final class CosmicPingsTest {
    private CosmicPingsTest() {}

    /** @return how many pings were added, or -1 if CosmicPings is missing or its layout changed. */
    static int spawn(List<String> names) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || names.isEmpty()) return 0;
        try {
            Class<?> pingClass = Class.forName("cp.q");
            Class<?> kindClass = Class.forName("cp.q$a");
            Class<?> storeClass = Class.forName("cp.r");
            Constructor<?> ctor = pingClass.getConstructor(UUID.class, String.class, BlockPos.class, float.class,
                    String.class, String.class, kindClass, String.class, int.class);
            Object kind = kindClass.getEnumConstants()[0];
            Object store = storeClass.getMethod("a").invoke(null);
            var add = storeClass.getMethod("a", pingClass);

            String dimension = dimensionId(mc.level.dimension().toString());
            float hp = mc.player.getHealth();
            BlockPos base = mc.player.blockPosition();
            int count = 0;
            for (int i = 0; i < names.size(); i++) {
                // A row of pings 4 blocks apart, a few blocks from you.
                BlockPos pos = base.offset((i - names.size() / 2) * 4, 0, 4);
                Object ping = ctor.newInstance(UUID.randomUUID(), names.get(i), pos, hp,
                        "", dimension, kind, "", 0xAAAAAA);
                add.invoke(store, ping);
                count++;
            }
            return count;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            TeamNicknames.LOGGER.warn("[TeamNicknames] Could not create test pings (CosmicPings missing or changed)", e);
            return -1;
        }
    }

    /** "ResourceKey[minecraft:dimension / minecraft:overworld]" -> "minecraft:overworld" (same on every version). */
    private static String dimensionId(String key) {
        int slash = key.lastIndexOf(" / ");
        int end = key.lastIndexOf(']');
        if (slash >= 0 && end > slash) return key.substring(slash + 3, end).trim();
        return key;
    }
}

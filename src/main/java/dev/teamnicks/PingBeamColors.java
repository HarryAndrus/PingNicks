package dev.teamnicks;

import net.minecraft.core.BlockPos;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Picks a CosmicPings beam colour per player. A beam only knows its position, so we look up
 * which ping (cp.q: field b = player name, field c = BlockPos) sits there in the ping list (cp.r).
 */
public final class PingBeamColors {
    private static Object currentBeam;
    private static boolean broken;

    private static Method storeInstance;
    private static Method alivePings;
    private static Field pingName;
    private static Field pingPos;

    private PingBeamColors() {}

    public static void current(Object beam) {
        currentBeam = beam;
    }

    /** The player's colour if the beam being drawn belongs to a coloured player, else the mod's own colour. */
    public static int colorFor(int defaultRgb) {
        Object beam = currentBeam;
        currentBeam = null;
        if (broken || !(beam instanceof double[] b) || b.length < 3) return defaultRgb;
        Map<String, Integer> colors = NickConfig.colors();
        if (colors.isEmpty()) return defaultRgb;
        try {
            init();
            Object store = storeInstance.invoke(null);
            List<?> pings = (List<?>) alivePings.invoke(store);
            Integer best = null;
            double bestDist = 0.75; // beams sit at the block centre (x + 0.5, z + 0.5)
            for (Object ping : pings) {
                if (!(pingPos.get(ping) instanceof BlockPos pos)) continue;
                double dx = pos.getX() + 0.5 - b[0];
                double dz = pos.getZ() + 0.5 - b[2];
                double dist = Math.max(Math.abs(dx), Math.abs(dz));
                if (dist >= bestDist) continue;
                Object name = pingName.get(ping);
                Integer c = name == null ? null : lookup(colors, name.toString());
                if (c != null) {
                    best = c;
                    bestDist = dist;
                }
            }
            return best != null ? best & 0xFFFFFF : defaultRgb;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            TeamNicknames.LOGGER.warn("[TeamNicknames] Beam colours disabled: CosmicPings layout changed", e);
            return defaultRgb;
        }
    }

    private static Integer lookup(Map<String, Integer> colors, String name) {
        for (Map.Entry<String, Integer> e : colors.entrySet()) {
            if (e.getKey().toLowerCase(Locale.ROOT).equals(name.toLowerCase(Locale.ROOT))) return e.getValue();
        }
        return null;
    }

    private static void init() throws ReflectiveOperationException {
        if (storeInstance != null) return;
        Class<?> store = Class.forName("cp.r");
        Class<?> ping = Class.forName("cp.q");
        Method list = store.getMethod("b");
        Field name = ping.getField("b");
        Field pos = ping.getField("c");
        pingName = name;
        pingPos = pos;
        alivePings = list;
        storeInstance = store.getMethod("a");
    }
}

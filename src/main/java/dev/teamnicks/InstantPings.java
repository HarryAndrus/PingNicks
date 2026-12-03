package dev.teamnicks;

/**
 * Removes the round trip the Cosmic modpack's Team Pings make on every press.
 *
 * Normally each press sends "/chat a", waits for the server to answer
 * "New Active Chat Channel: Alliance", and only then sends the ping. Once that answer
 * has been seen, we know alliance chat is already active, so later presses send the ping
 * straight away. Any other "New Active Chat Channel" answer, a disconnect or a world change
 * makes the next press go the normal (safe) way again, so a ping never lands in public chat.
 */
public final class InstantPings {
    private static final String CHANNEL_PREFIX = "New Active Chat Channel:";
    private static final String ALLIANCE = "New Active Chat Channel: Alliance";

    private static boolean allianceActive = false;
    private static Object lastLevel = null;

    private InstantPings() {}

    /** True when the next ping can be sent without switching channel first. */
    public static boolean canSkipChannelSwitch() {
        return NickConfig.instantPings() && allianceActive;
    }

    /** Called with every chat line the ping module reads. */
    public static void onChatLine(String line) {
        if (line == null) return;
        if (line.contains(ALLIANCE)) {
            allianceActive = true;
        } else if (line.contains(CHANNEL_PREFIX)) {
            allianceActive = false;
        }
    }

    /** Called every client tick. Forget the channel when we leave or change world. */
    public static void onTick(Object player, Object level) {
        if (player == null || level == null || level != lastLevel) {
            allianceActive = false;
        }
        lastLevel = level;
    }
}

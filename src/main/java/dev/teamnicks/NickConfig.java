package dev.teamnicks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Stores nicknames in config/teamnicknames.json and reloads automatically when the file changes,
 * so a teammate can drop in a shared file without restarting the game.
 */
public final class NickConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("teamnicknames.json");
    private static final long CHECK_INTERVAL_MS = 1000;
    private static final List<String> DEFAULT_PING_MODS = List.of("cosmicpings", "cosmic", "minecoin");

    /** Built-in nicknames. They always apply and override the config file; nothing can change them in game. */
    private static final Map<String, String> LOCKED_NICKNAMES = lockedNicknames();

    /** Built-in name colours for pings (RGB). Locked like the nicknames. */
    private static final Map<String, Integer> LOCKED_COLORS = lockedColors();

    /** real name (as typed) -> nickname */
    private static final Map<String, String> nicknames = new LinkedHashMap<>(LOCKED_NICKNAMES);
    private static boolean enabled = true;
    /** How the replacement is shown. {nick} and {name} are substituted. */
    private static String format = "{nick}";
    /** true = only swap names in text drawn by the ping mod; false = swap everywhere. */
    private static boolean pingsOnly = true;
    /** Also swap names in chat (all chat, including ping messages). */
    private static boolean alsoInChat = false;
    /** Text matched against class names / jar file names to recognise the ping mod. */
    private static List<String> pingMods = new ArrayList<>(DEFAULT_PING_MODS);
    /** Logs which mods draw a nickname-matched name, to help set pingMods. */
    private static boolean debug = false;
    /** Skip the "/chat a" round trip on Cosmic pings once alliance chat is already active. */
    private static boolean instantPings = true;
    /** How long Cosmic pings stay on screen, in seconds (the modpack itself uses 120). */
    private static int pingSeconds = 20;

    private static long lastModified = -1;
    private static long lastCheck = 0;

    private NickConfig() {}

    private static Map<String, String> lockedNicknames() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("girlscoutalt12", "VoidMaster4051");
        m.put("IRageCheat4FunXd", "xPipy");
        m.put("girlscoutalt0", "DamageDoer");
        return java.util.Collections.unmodifiableMap(m);
    }

    private static Map<String, Integer> lockedColors() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("girlscoutalt4", 0x1E90FF); // bright blue: pure 0000FF is too dark to read
        m.put("girlscoutalt3", 0xFFFF00); // pure yellow
        return java.util.Collections.unmodifiableMap(m);
    }

    /** File nicknames plus the built-in ones. A built-in name replaces a file entry for the same player (any case). */
    private static void mergeNicknames(Map<String, String> fromFile) {
        nicknames.clear();
        nicknames.putAll(fromFile);
        for (String locked : LOCKED_NICKNAMES.keySet()) {
            String lower = locked.toLowerCase(Locale.ROOT);
            nicknames.keySet().removeIf(k -> k.toLowerCase(Locale.ROOT).equals(lower));
        }
        nicknames.putAll(LOCKED_NICKNAMES);
    }

    private static void resetNicknames() {
        nicknames.clear();
        nicknames.putAll(LOCKED_NICKNAMES);
    }

    public static synchronized void load() {
        try {
            if (!Files.exists(FILE)) {
                resetNicknames();
                save();
                return;
            }
            String raw = Files.readString(FILE, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
            enabled = !root.has("enabled") || root.get("enabled").getAsBoolean();
            format = root.has("format") ? root.get("format").getAsString() : "{nick}";
            pingsOnly = !root.has("pingsOnly") || root.get("pingsOnly").getAsBoolean();
            alsoInChat = root.has("alsoInChat") && root.get("alsoInChat").getAsBoolean();
            debug = root.has("debug") && root.get("debug").getAsBoolean();
            instantPings = !root.has("instantPings") || root.get("instantPings").getAsBoolean();
            pingSeconds = root.has("pingSeconds") ? Math.max(1, root.get("pingSeconds").getAsInt()) : 20;
            pingMods = new ArrayList<>();
            if (root.has("pingMods")) {
                for (com.google.gson.JsonElement el : root.getAsJsonArray("pingMods")) {
                    String v = el.getAsString().trim().toLowerCase(Locale.ROOT);
                    if (!v.isEmpty()) pingMods.add(v);
                }
            } else {
                pingMods.addAll(DEFAULT_PING_MODS);
            }
            // Nicknames from the file, then the built-in ones on top (built-in always wins).
            Map<String, String> fromFile = new LinkedHashMap<>();
            if (root.has("nicknames")) {
                for (Map.Entry<String, com.google.gson.JsonElement> e : root.getAsJsonObject("nicknames").entrySet()) {
                    String name = e.getKey().trim();
                    String nick = e.getValue().getAsString();
                    if (!name.isEmpty() && !nick.isEmpty()) fromFile.put(name, nick);
                }
            }
            mergeNicknames(fromFile);
            lastModified = Files.getLastModifiedTime(FILE).toMillis();
            TeamNicknames.LOGGER.info("[TeamNicknames] Loaded {} nickname(s)", nicknames.size());
        } catch (Exception e) {
            TeamNicknames.LOGGER.error("[TeamNicknames] Could not read {} - keeping previous nicknames", FILE, e);
            try { lastModified = Files.getLastModifiedTime(FILE).toMillis(); } catch (IOException ignored) {}
        }
        NickReplacer.rebuild();
    }

    public static synchronized void save() {
        JsonObject root = new JsonObject();
        root.addProperty("enabled", enabled);
        root.addProperty("format", format);
        root.addProperty("pingsOnly", pingsOnly);
        root.addProperty("alsoInChat", alsoInChat);
        com.google.gson.JsonArray mods = new com.google.gson.JsonArray();
        pingMods.forEach(mods::add);
        root.add("pingMods", mods);
        root.addProperty("debug", debug);
        root.addProperty("instantPings", instantPings);
        root.addProperty("pingSeconds", pingSeconds);
        JsonObject map = new JsonObject();
        nicknames.forEach(map::addProperty);
        root.add("nicknames", map);
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8);
            lastModified = Files.getLastModifiedTime(FILE).toMillis();
        } catch (IOException e) {
            TeamNicknames.LOGGER.error("[TeamNicknames] Could not save {}", FILE, e);
        }
        NickReplacer.rebuild();
    }

    /** Cheap; called from the render path. Re-reads the file at most once a second if it changed. */
    public static void pollForChanges() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < CHECK_INTERVAL_MS) return;
        lastCheck = now;
        try {
            if (Files.exists(FILE) && Files.getLastModifiedTime(FILE).toMillis() != lastModified) load();
        } catch (IOException ignored) {}
    }

    public static synchronized Map<String, String> snapshot() { return new LinkedHashMap<>(nicknames); }
    /** real name -> RGB colour for that player's name in pings. */
    public static Map<String, Integer> colors() { return LOCKED_COLORS; }
    public static boolean isEnabled() { return enabled; }
    public static String format() { return format; }
    public static boolean pingsOnly() { return pingsOnly; }
    public static boolean alsoInChat() { return alsoInChat; }
    public static List<String> pingMods() { return pingMods; }
    public static boolean debug() { return debug; }
    public static boolean instantPings() { return instantPings; }
    public static int pingSeconds() { return pingSeconds; }
    public static synchronized void setPingSeconds(int seconds) { pingSeconds = Math.max(1, seconds); save(); }
    public static Path file() { return FILE; }
}

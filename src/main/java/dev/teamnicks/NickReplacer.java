package dev.teamnicks;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.net.URL;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Does the actual name -> nickname swap on text that is about to be drawn. */
public final class NickReplacer {
    /** Text styled with this insertion is never rewritten (used for the /nicks command's own output). */
    public static final String RAW_MARKER = "teamnicknames:raw";

    private static final int CACHE_LIMIT = 4096;
    private static final Map<String, String> cache = new ConcurrentHashMap<>();
    private static volatile Pattern pattern = null;
    private static volatile Map<String, String> lookup = Map.of();
    /** lower-case real name -> RGB colour for players whose ping name is recoloured */
    private static volatile Map<String, Integer> colorLookup = Map.of();

    /** Per-class answer to "does this class belong to the ping mod?" */
    private static final Map<Class<?>, Boolean> pingClassCache = new ConcurrentHashMap<>();
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static long lastDebugLog = 0;

    private static final Object STOP = new Object();

    private NickReplacer() {}

    static void rebuild() {
        Map<String, String> snapshot = NickConfig.snapshot();
        Map<String, Integer> colors = NickConfig.colors();
        cache.clear();
        pingClassCache.clear();
        Set<String> names = new LinkedHashSet<>(snapshot.keySet());
        names.addAll(colors.keySet());
        if (names.isEmpty()) {
            pattern = null;
            lookup = Map.of();
            colorLookup = Map.of();
            return;
        }
        Map<String, String> newLookup = new HashMap<>();
        Map<String, Integer> newColors = new HashMap<>();
        List<String> sorted = new ArrayList<>(names);
        // Longest first so "alt10" wins over "alt1".
        sorted.sort(Comparator.comparingInt(String::length).reversed());
        StringBuilder alternation = new StringBuilder();
        String fmt = NickConfig.format();
        for (String name : sorted) {
            if (alternation.length() > 0) alternation.append('|');
            alternation.append(Pattern.quote(name));
            String nick = snapshot.get(name);
            String shown = nick == null ? name : fmt.replace("{nick}", nick).replace("{name}", name);
            String key = name.toLowerCase(Locale.ROOT);
            newLookup.put(key, shown);
            Integer color = colors.get(name);
            if (color != null) newColors.put(key, color);
        }
        lookup = newLookup;
        colorLookup = newColors;
        // Whole-name matches only: "alt1" must not hit "dr4nkalt1" or "alt12".
        pattern = Pattern.compile("(?<![A-Za-z0-9_])(?:" + alternation + ")(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
    }

    private static boolean active() {
        NickConfig.pollForChanges();
        return NickConfig.isEnabled() && pattern != null;
    }

    public static String replace(String s) {
        Pattern p = pattern;
        if (p == null || s == null || s.isEmpty()) return s;
        String cached = cache.get(s);
        if (cached != null) return cached;

        Matcher m = p.matcher(s);
        String result;
        if (!m.find()) {
            result = s;
        } else {
            StringBuilder sb = new StringBuilder(s.length() + 16);
            Map<String, String> lk = lookup;
            do {
                String nick = lk.getOrDefault(m.group().toLowerCase(Locale.ROOT), m.group());
                m.appendReplacement(sb, Matcher.quoteReplacement(nick));
            } while (m.find());
            m.appendTail(sb);
            result = sb.toString();
        }
        if (cache.size() > CACHE_LIMIT) cache.clear();
        cache.put(s, result);
        return result;
    }

    // ------------------------------------------------------------------ who is drawing?

    /**
     * Only true when the text is being drawn by the ping mod (or chat, if enabled).
     * Nametags, scoreboard and tab list are drawn by Minecraft itself, so they keep real names.
     * Only runs once we already know the text contains a nicknamed player, so it is cheap.
     */
    private static boolean allowedHere() {
        if (!NickConfig.pingsOnly()) return true;
        boolean chat = NickConfig.alsoInChat();
        boolean allowed = WALKER.walk(frames -> frames.anyMatch(f -> {
            Class<?> c = f.getDeclaringClass();
            if (chat && c == ChatComponent.class) return true;
            return pingClassCache.computeIfAbsent(c, NickReplacer::isPingModClass);
        }));
        if (NickConfig.debug()) debugLog(allowed);
        return allowed;
    }

    private static boolean isPingModClass(Class<?> c) {
        List<String> needles = NickConfig.pingMods();
        if (needles.isEmpty()) return false;
        String className = c.getName().toLowerCase(Locale.ROOT);
        if (className.startsWith("dev.teamnicks.")) return false;
        // CosmicPings 6.x is obfuscated: its drawing code lives in the bare "cp" package.
        if (className.startsWith("cp.")) return true;
        for (String n : needles) if (className.contains(n)) return true;
        String jar = jarName(c);
        if (jar != null) for (String n : needles) if (jar.contains(n)) return true;
        return false;
    }

    /** File name (not full path) of the jar a class came from, lower-case; null if unknown. */
    private static String jarName(Class<?> c) {
        try {
            CodeSource cs = c.getProtectionDomain().getCodeSource();
            if (cs == null) return null;
            URL url = cs.getLocation();
            if (url == null) return null;
            String path = url.getPath();
            int bang = path.indexOf("!/");
            if (bang >= 0) path = path.substring(0, bang);
            while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
            return path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void debugLog(boolean allowed) {
        long now = System.currentTimeMillis();
        if (now - lastDebugLog < 3000) return;
        lastDebugLog = now;
        Set<String> callers = WALKER.walk(frames -> {
            Set<String> out = new LinkedHashSet<>();
            frames.map(f -> f.getDeclaringClass())
                    .filter(c -> !c.getName().startsWith("java.") && !c.getName().startsWith("dev.teamnicks."))
                    .limit(12)
                    .forEach(c -> out.add(c.getName() + " [" + jarName(c) + "]"));
            return out;
        });
        TeamNicknames.LOGGER.info("[TeamNicknames debug] swap={} drawn by: {}", allowed, callers);
    }

    // ------------------------------------------------------------------ text rewriting

    private static boolean isRaw(Style style) {
        return RAW_MARKER.equals(style.getInsertion());
    }

    /** Returns the same object when nothing needs changing, so untouched text costs almost nothing. */
    public static FormattedText apply(FormattedText text) {
        if (text == null || !active()) return text;
        Pattern p = pattern;

        Optional<Object> hit = text.visit((style, part) -> {
            if (!isRaw(style) && p.matcher(part).find()) return Optional.of(STOP);
            return Optional.empty();
        }, Style.EMPTY);
        if (hit.isEmpty() || !allowedHere()) return text;

        MutableComponent out = Component.empty();
        text.visit((style, part) -> {
            if (isRaw(style)) out.append(Component.literal(part).setStyle(style));
            else appendSwapped(out, part, style, p);
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    /** Appends {@code part} with every matched name swapped for its nickname and, if set, its colour. */
    private static void appendSwapped(MutableComponent out, String part, Style style, Pattern p) {
        Map<String, String> lk = lookup;
        Map<String, Integer> colors = colorLookup;
        Matcher m = p.matcher(part);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) out.append(Component.literal(part.substring(last, m.start())).setStyle(style));
            String key = m.group().toLowerCase(Locale.ROOT);
            Integer color = colors.get(key);
            out.append(Component.literal(lk.getOrDefault(key, m.group()))
                    .setStyle(color == null ? style : style.withColor(color)));
            last = m.end();
        }
        if (last < part.length()) out.append(Component.literal(part.substring(last)).setStyle(style));
    }

    /** How a player's name looks in a ping: nickname and colour applied. Used by the test command. */
    public static MutableComponent preview(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        String shown = lookup.getOrDefault(key, name);
        Integer color = colorLookup.get(key);
        Style style = Style.EMPTY.withInsertion(RAW_MARKER);
        return Component.literal(shown).setStyle(color == null ? style : style.withColor(color));
    }

    /** Plain-string version, used for width measuring of text the ping mod draws. */
    public static String applyPlain(String s) {
        if (s == null || !active()) return s;
        String r = replace(s);
        if (r.equals(s) || !allowedHere()) return s;
        return r;
    }
}

package de.fake.client;

import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class Fakes {
    private static List<ItemStack> library;

    static void reset() {
        library = null;
    }

    /** 0 = HugoSMP, 1 = DonutSMP, -1 = aus. Ohne Server (zum Testen) gilt der gewaehlte Tab. */
    public static int profile() {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.data.enabled || mc.player == null) return -1;
        var server = mc.getCurrentServer();
        if (server == null) return Config.data.server;
        String ip = server.ip.toLowerCase();
        if (ip.contains("donutsmp")) return 1;
        if (ip.contains("hugosmp")) return 0;
        return Config.data.server;   // andere Adresse (z. B. Proxy): der gewaehlte Server-Tab gilt
    }

    public static boolean active() {
        return profile() >= 0;
    }

    // ---------- Scoreboard-Zeilen (HugoSMP mit Beschriftung, DonutSMP nur Symbol + Zahl) ----------

    /** Zuletzt gesehene Scoreboard-Zeilen (Symbol -> Zeile), damit du sie im Menue zuordnen kannst. */
    public static final java.util.LinkedHashMap<String, Component> seenLines = new java.util.LinkedHashMap<>();

    /** Waehrend true bleiben Zeilen unveraendert (fuer das Speichern des echten Scoreboards). */
    static boolean bypass;

    /** Ersetzt den Wert ab Position at bis zum Ende des Werts (Symbole der Server-Schrift bleiben stehen). */
    private static MutableComponent swap(Component line, int at, String value, boolean keepTail) {
        String s = plain(line);
        int end = at;
        while (end < s.length() && Character.getType(s.charAt(end)) != Character.PRIVATE_USE
                && !Character.isISOControl(s.charAt(end))) end++;
        var sib = cut(line, at, at + 1).getSiblings();
        Style style = sib.isEmpty() ? Style.EMPTY : sib.get(0).getStyle();
        MutableComponent out = cut(line, 0, at).append(Component.literal(value).withStyle(x -> style));
        return keepTail ? out.append(cut(line, end, Integer.MAX_VALUE)) : out;
    }

    /** Die zuletzt gesehenen Zeilen, wie sie intern aussehen (Hilfe zur Fehlersuche im Menue). */
    public static final java.util.ArrayDeque<String> debugLines = new java.util.ArrayDeque<>();

    private static void debug(String s, Component line) {
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) sb.append(ch < 128 ? String.valueOf(ch) : String.format("\\u%04X", (int) ch));
        StringBuilder sig = new StringBuilder();
        signature(line, sig);
        String text = sb + (sig.length() > 0 ? " +Objekt" : "");
        if (!debugLines.contains(text)) {
            debugLines.addLast(text);
            if (debugLines.size() > 6) debugLines.removeFirst();
        }
    }

    private static MutableComponent donut(MutableComponent line, boolean record) {
        String s = plain(line);
        if (record && s.length() < 80) debug(s, line);
        int d = 0;
        while (d < s.length() && !Character.isDigit(s.charAt(d))) d++;
        if (d >= s.length() || s.length() > 120) return line;
        StringBuilder sig = new StringBuilder();
        signature(line, sig);
        String prefix = s.substring(0, d);
        if (sig.length() == 0) {
            if (prefix.strip().isEmpty()) return line;
            for (char ch : prefix.toCharArray()) {
                if (Character.isLetterOrDigit(ch)) return line;   // Spielernamen & Co. ignorieren
            }
        }
        String key = sig.length() == 0 ? prefix : prefix + "#" + sig;
        if (record) {
            seenLines.put(key, line.copy());
            if (seenLines.size() > 10) seenLines.remove(seenLines.keySet().iterator().next());
        }
        Integer role = Config.data.donutRoles.get(key);
        String v = role == null ? "" : switch (role) {
            case 1 -> Config.data.donutMoney;
            case 2 -> Config.data.donutShards;
            case 3 -> Config.data.donutPlaytime;
            case 4 -> Config.data.donutKills;
            case 5 -> Config.data.donutDeaths;
            default -> "";
        };
        return v.isEmpty() ? line : swap(line, d, v, false);   // Donut: nichts hinter dem Wert (sonst "PAD")
    }

    /** Text genau so, wie cut() ihn indiziert (Sprites/Objekte zaehlen nicht mit). */
    static String plain(Component c) {
        StringBuilder sb = new StringBuilder();
        c.<Object>visit((style, part) -> {
            sb.append(part);
            return Optional.empty();
        }, Style.EMPTY);
        return sb.toString();
    }

    /** Kennung der Nicht-Text-Teile (z. B. Sprite-Symbole), damit Zeilen auch ohne Text unterscheidbar sind. */
    private static void signature(Component c, StringBuilder sb) {
        var contents = c.getContents();
        String n = contents.getClass().getSimpleName();
        if (!n.contains("PlainText") && !n.contains("Literal") && !n.contains("Empty")) sb.append(contents);
        for (Component sib : c.getSiblings()) signature(sib, sb);
    }

    /** Ausschnitt eines Textes, Farben und Schriftarten bleiben erhalten. */
    static MutableComponent cut(Component text, int from, int to) {
        MutableComponent out = Component.empty();
        int[] pos = {0};
        text.<Object>visit((style, part) -> {
            int start = Math.max(0, from - pos[0]);
            int end = Math.min(part.length(), to - pos[0]);
            if (start < end) out.append(Component.literal(part.substring(start, end)).withStyle(s -> style));
            pos[0] += part.length();
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    public static MutableComponent sidebar(MutableComponent line) {
        int p = profile();
        if (p < 0 || bypass) return line;
        return editLine(line, p, true);
    }

    /** Eine Zeile mit den Fake-Werten des Servers p (0 = Hugo, 1 = Donut). */
    static MutableComponent editLine(MutableComponent line, int p, boolean record) {
        if (p == 1) return donut(line, record);
        String s = plain(line);
        String[][] values = {{"Geld ", Config.data.money}, {"Gems ", Config.data.gems}, {"Stars ", Config.data.stars},
                {"Kills ", Config.data.kills}, {"Tode ", Config.data.deaths}, {"Clan ", Config.data.clan},
                {"Ping ", Config.data.ping}, {"Keyall ", Config.data.keyall}, {"Spielzeit ", Config.data.playtime}};
        for (String[] v : values) {
            int i = s.indexOf(v[0]);
            if (i < 0 || v[1].isEmpty()) continue;
            int at = i + v[0].length();
            while (at + 1 < s.length() && s.charAt(at) == '\u00a7') at += 2;
            return swap(line, at, v[1], true);
        }
        return line;
    }

    // ---------- Eigenes Leaderboard: gespeichertes Scoreboard, ueberall anzeigbar ----------

    private static boolean lbDirty;

    private static List<com.google.gson.JsonElement> lbLines(int p) {
        return p == 1 ? Config.data.lbLines1 : Config.data.lbLines0;
    }

    public static int lbCount(int p) {
        return lbLines(p).size();
    }

    public static void lbClear(int p) {
        lbLines(p).clear();
        if (p == 1) Config.data.lbTitle1 = null;
        else Config.data.lbTitle0 = null;
        Config.save();
    }

    private static net.minecraft.world.scores.Objective sidebarObjective() {
        var level = Minecraft.getInstance().level;
        return level == null ? null : level.getScoreboard().getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
    }

    /** Speichert das echte Scoreboard des Servers (Titel + Zeilen samt Server-Schrift). */
    static void snapshot() {
        var mc = Minecraft.getInstance();
        int p = profile();
        if (p < 0 || mc.getCurrentServer() == null || mc.level == null) return;
        var sb = mc.level.getScoreboard();
        var obj = sidebarObjective();
        if (obj == null) return;
        List<net.minecraft.world.scores.PlayerScoreEntry> entries = new ArrayList<>(sb.listPlayerScores(obj));
        entries.removeIf(net.minecraft.world.scores.PlayerScoreEntry::isHidden);
        entries.sort(java.util.Comparator.<net.minecraft.world.scores.PlayerScoreEntry>comparingInt(
                net.minecraft.world.scores.PlayerScoreEntry::value).reversed()
                .thenComparing(net.minecraft.world.scores.PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER));
        List<com.google.gson.JsonElement> lines = new ArrayList<>();
        bypass = true;
        try {
            for (var e : entries.subList(0, Math.min(15, entries.size()))) {
                Component line = net.minecraft.world.scores.PlayerTeam.formatNameForTeam(sb.getPlayersTeam(e.owner()), e.ownerName());
                ComponentSerialization.CODEC.encodeStart(ops(), line).result().ifPresent(lines::add);
            }
        } finally {
            bypass = false;
        }
        var title = ComponentSerialization.CODEC.encodeStart(ops(), obj.getDisplayName()).result().orElse(null);
        if (lines.isEmpty() || title == null) return;
        if (!lines.equals(lbLines(p)) || !title.equals(p == 1 ? Config.data.lbTitle1 : Config.data.lbTitle0)) {
            lbLines(p).clear();
            lbLines(p).addAll(lines);
            if (p == 1) Config.data.lbTitle1 = title;
            else Config.data.lbTitle0 = title;
            lbDirty = true;
        }
    }

    static void saveIfDirty() {
        if (lbDirty) {
            lbDirty = false;
            Config.save();
        }
    }

    /** Zeichnet das gespeicherte Scoreboard rechts am Bildschirmrand wie das normale Server-Scoreboard. */
    public static void drawLeaderboard(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        var mc = Minecraft.getInstance();
        int p = Config.data.lbShow - 1;
        if (p < 0 || !Config.data.enabled || mc.player == null || mc.level == null) return;
        // Auf dem passenden Server zeigt das echte Scoreboard schon deine Fake-Werte
        if (mc.getCurrentServer() != null && profile() == p && sidebarObjective() != null) return;
        var titleJson = p == 1 ? Config.data.lbTitle1 : Config.data.lbTitle0;
        if (titleJson == null || lbLines(p).isEmpty()) return;
        Component title = ComponentSerialization.CODEC.parse(ops(), titleJson).result().orElse(null);
        if (title == null) return;
        List<Component> lines = new ArrayList<>();
        for (var json : lbLines(p)) {
            ComponentSerialization.CODEC.parse(ops(), json).result()
                    .ifPresent(c -> lines.add(editLine(c.copy(), p, false)));
        }
        var font = mc.font;
        int maxWidth = font.width(title);
        for (Component l : lines) maxWidth = Math.max(maxWidth, font.width(l));
        int n = lines.size();
        int bottom = g.guiHeight() / 2 + n * 9 / 3;
        int top = bottom - n * 9;
        int right = g.guiWidth() - 1;
        int left = right - maxWidth;
        g.fill(left - 2, top - 10, right, top - 1, 0x66000000);
        g.fill(left - 2, top - 1, right, bottom, 0x4C000000);
        g.text(font, title, right - maxWidth / 2 - font.width(title) / 2, top - 9, 0xFFFFFFFF, false);
        for (int i = 0; i < n; i++) {
            g.text(font, lines.get(i), left, top + i * 9, 0xFFFFFFFF, false);
        }
    }

    // ---------- Raenge (pro Server) ----------

    public static Component displayName(PlayerInfo info) {
        Component shown = info.getTabListDisplayName();
        if (shown != null) return shown;
        return net.minecraft.world.scores.PlayerTeam.formatNameForTeam(info.getTeam(),
                Component.literal(info.getProfile().name()));
    }

    private static List<com.google.gson.JsonElement> seenList(int p) {
        return p == 1 ? Config.data.seenRanksDonut : Config.data.seenRanks;
    }

    public static Component rank() {
        return rank(profile());
    }

    public static Component rank(int p) {
        var json = p == 1 ? Config.data.rankDonut : Config.data.rank;
        if (json == null) return null;
        return ComponentSerialization.CODEC.parse(ops(), json).result().orElse(null);
    }

    public static void setRank(int p, Component prefix) {
        var json = prefix == null ? null
                : ComponentSerialization.CODEC.encodeStart(ops(), prefix).result().orElse(null);
        if (p == 1) Config.data.rankDonut = json;
        else Config.data.rank = json;
        Config.save();
    }

    /** HugoSMP: alles vor dem Namen. DonutSMP: nur der Teil nach dem letzten |. */
    private static Component rankPart(Component full, int nameAt, int p) {
        String s = plain(full);
        int bar = p == 1 ? s.lastIndexOf('|', nameAt) : -1;
        return cut(full, bar + 1, nameAt);
    }

    /** Alle Raenge, die gerade in der Tab-Liste vorkommen. */
    public static List<Component> ranksOnline(int p) {
        List<Component> out = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        var player = Minecraft.getInstance().player;
        for (PlayerInfo info : player.connection.getOnlinePlayers()) {
            if (info.getProfile().id().equals(player.getUUID())) continue;
            Component full = displayName(info);
            int i = plain(full).indexOf(info.getProfile().name());
            if (i <= 0) continue;
            Component part = rankPart(full, i, p);
            if (part == null || part.getString().isBlank()) continue;
            if (!seen.contains(part.getString())) {
                seen.add(part.getString());
                out.add(part);
            }
        }
        return out;
    }

    /** Merkt sich jeden Rang, der in der Tab-Liste auftaucht. */
    static void collect() {
        int p = profile();
        if (p < 0) return;
        List<String> known = new ArrayList<>();
        for (Component c : savedRanks(p)) known.add(c.getString());
        boolean changed = false;
        for (Component c : ranksOnline(p)) {
            if (known.contains(c.getString()) || seenList(p).size() >= 60) continue;
            var json = ComponentSerialization.CODEC.encodeStart(ops(), c).result().orElse(null);
            if (json == null) continue;
            seenList(p).add(json);
            known.add(c.getString());
            changed = true;
        }
        if (changed) Config.save();
    }

    private static List<Component> savedRanks(int p) {
        List<Component> out = new ArrayList<>();
        for (var json : seenList(p)) {
            ComponentSerialization.CODEC.parse(ops(), json).result().ifPresent(out::add);
        }
        return out;
    }

    /** Gemerkte Raenge plus Vorlagen fuer alle, die noch fehlen. */
    public static List<Component> allRanks(int p) {
        List<Component> out = savedRanks(p);
        if (p == 1) {
            // DonutSMP zeigt Symbole statt Woerter: lila Stern, gruener Stern, pinkes Symbol (nur aehnlich)
            String[] marks = {"\u2605 ", "\u2605  ", "\u2665 "};
            int[] cols = {0xB050FF, 0x55FF55, 0xFF55C8};
            for (int i = 0; i < marks.length; i++) {
                String mark = marks[i];
                if (out.stream().anyMatch(c -> c.getString().equals(mark))) continue;
                int color = cols[i];
                out.add(Component.literal(mark).withStyle(s -> s.withColor(color)));
            }
            return out;
        }
        String[] names = {"MOD", "FAMOUS", "TESTER", "MEDIA", "PREMIUM"};
        int[] colors = {0xFFA51F, 0xFFD700, 0x55FF55, 0xFF55FF, 0xB57EDC};
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            if (out.stream().anyMatch(c -> c.getString().contains(name))) continue;
            int color = colors[i];
            out.add(Component.literal((p == 1 ? " +" : "") + name + " ").withStyle(s -> s.withColor(color).withBold(true)));
        }
        return out;
    }

    /** Setzt den Fake-Rang ein. keepPrefix: bei HugoSMP im Namensschild die Flamme behalten. */
    private static Component compose(Component original, String name, Component rank, boolean keepPrefix, int p) {
        String s = plain(original);
        int i = s.indexOf(name);
        if (i < 0 || rank == null) return original;
        int keep;
        if (p == 1) {
            int bar = s.lastIndexOf('|', i);
            keep = bar >= 0 ? bar + 1 : i;   // ohne "|": alles vor dem Namen bleibt (z. B. Flamme), Rang kommt dazu
        } else {
            keep = keepPrefix ? i : 0;
        }
        return Component.empty().append(cut(original, 0, keep)).append(rank).append(cut(original, i, Integer.MAX_VALUE));
    }

    public static Component tabName(PlayerInfo info, Component original) {
        int p = profile();
        if (p < 0 || !info.getProfile().id().equals(Minecraft.getInstance().player.getUUID())) return original;
        return compose(original, info.getProfile().name(), rank(p), false, p);
    }

    /** Ersetzt deinen echten Rang direkt vor deinem Namen im Chat. */
    public static Component chat(Component message) {
        int p = profile();
        if (p < 0) return message;
        var player = Minecraft.getInstance().player;
        PlayerInfo me = player.connection.getPlayerInfo(player.getUUID());
        Component rank = rank(p);
        if (me == null || rank == null) return message;
        String name = me.getProfile().name();
        String mine = plain(displayName(me));
        int n = mine.indexOf(name);
        if (n <= 0) return message;
        int bar = p == 1 ? mine.lastIndexOf('|', n) : -1;
        String real = mine.substring(bar + 1, n).strip();
        String text = plain(message);
        int at = text.indexOf(name);
        if (at < 0 || real.isEmpty()) return message;
        int start = text.lastIndexOf(real, at);
        if (start < 0 || !text.substring(start + real.length(), at).isBlank()) return message;
        return cut(message, 0, start).append(rank).append(cut(message, at, Integer.MAX_VALUE));
    }

    /** Tab-Liste: dich selbst an den Anfang deiner Rang-Gruppe schieben (nur bei dir). */
    public static List<PlayerInfo> reorder(List<PlayerInfo> list) {
        int p = profile();
        if (p < 0) return list;
        Component rank = rank(p);
        var player = Minecraft.getInstance().player;
        if (rank == null) return list;
        String want = rank.getString().strip();
        if (want.isEmpty()) return list;
        List<PlayerInfo> out = new ArrayList<>(list);
        int mine = -1;
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).getProfile().id().equals(player.getUUID())) mine = i;
        }
        if (mine < 0) return list;
        PlayerInfo me = out.remove(mine);
        int target = -1;
        for (int i = 0; i < out.size() && target < 0; i++) {
            Component full = displayName(out.get(i));
            int at = plain(full).indexOf(out.get(i).getProfile().name());
            Component part = at <= 0 ? null : rankPart(full, at, p);
            if (part == null) continue;
            String other = part.getString().strip();
            if (other.equalsIgnoreCase(want) || (other.length() >= 3 && want.toLowerCase().contains(other.toLowerCase()))
                    || (want.length() >= 3 && other.toLowerCase().contains(want.toLowerCase()))) {
                target = i;
            }
        }
        out.add(target >= 0 ? target : mine, me);
        return out;
    }

    // ---------- Chat-Ping ----------

    /** Ton, wenn dein Name im Text einer Chatnachricht steht (nicht beim Absender). */
    public static void mention(Component message) {
        if (!Config.data.mentionPing) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PlayerInfo me = mc.player.connection.getPlayerInfo(mc.player.getUUID());
        if (me == null) return;
        String name = me.getProfile().name().toLowerCase();
        String text = plain(message).toLowerCase();
        int colon = text.indexOf(':');
        String body = colon >= 0 ? text.substring(colon + 1) : text;
        if (body.contains(name)) Sfx.ping();
    }

    // ---------- Worth (wie auf DonutSMP: "~$ 75" im Tooltip) ----------

    public static boolean isFake(ItemStack stack) {
        for (ItemStack a : applied) {
            if (a != null && a == stack) return true;
        }
        if (library != null) {
            for (ItemStack l : library) {
                if (l == stack) return true;
            }
        }
        return false;
    }

    public static Component worthOf(ItemStack stack) {
        if (Config.data.worth.isEmpty() || !Config.data.enabled) return null;
        String v = Config.data.worth.get(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if (v == null || v.isBlank()) return null;
        return Component.literal("~").withStyle(s -> s.withColor(0xAAAAAA))
                .append(Component.literal("$ ").withStyle(s -> s.withColor(0x55FF55)))
                .append(Component.literal(v).withStyle(s -> s.withColor(0xFFFFFF)));
    }

    /** Tooltip-Zeile: bei Fake-Items immer, bei echten Items nur in Einzelspielerwelten. */
    public static Component worthTooltip(ItemStack stack) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        if (!isFake(stack) && mc.getCurrentServer() != null) return null;
        return worthOf(stack);
    }

    // ---------- Items ----------

    private static com.mojang.serialization.DynamicOps<com.google.gson.JsonElement> ops() {
        return Minecraft.getInstance().level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
    }

    private static ItemStack named(ItemStack stack, String name) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    /** Nummer 1..n: erst die Vorlagen, dann deine eingefangenen Items. */
    public static List<ItemStack> library() {
        if (library != null) return library;
        library = new ArrayList<>();
        library.add(named(new ItemStack(Items.NETHERITE_AXE), "Star Sell-Axt"));
        library.add(named(new ItemStack(Items.DIAMOND_AXE), "Star Axt"));
        library.add(named(new ItemStack(Items.BUCKET), "Star Eimer"));
        library.add(named(new ItemStack(Items.NETHERITE_PICKAXE), "Star Spitzhacke"));
        library.add(named(new ItemStack(Items.NETHERITE_SHOVEL), "Star Schaufel"));
        for (String mob : new String[]{"Kuh", "Golem", "Spinne", "Piglin", "Skelett", "Creeper", "Lohe"}) {
            library.add(named(new ItemStack(Items.SPAWNER), mob + "-Spawner"));
        }
        for (var json : Config.data.captured) {
            library.add(ItemStack.CODEC.parse(ops(), json).result().orElse(ItemStack.EMPTY));
        }
        return library;
    }

    /** Legt ein Item in die Liste (oder findet es wieder) und gibt seine Nummer zurueck. */
    public static int addStack(ItemStack stack) {
        library();
        var json = ItemStack.CODEC.encodeStart(ops(), stack).result().orElse(null);
        if (json == null) return 0;
        int at = Config.data.captured.indexOf(json);
        if (at >= 0) return library.size() - Config.data.captured.size() + at + 1;
        Config.data.captured.add(json);
        library.add(stack.copy());
        Config.save();
        return library.size();
    }

    /** Kopiert Aussehen, Textur, Name und Lore eines echten Items. */
    public static void capture(ItemStack stack) {
        if (stack.isEmpty()) return;
        var json = ItemStack.CODEC.encodeStart(ops(), stack).result().orElse(null);
        if (json == null) return;
        library();
        Config.data.captured.add(json);
        library.add(stack.copy());
        Config.save();
        Minecraft.getInstance().player.sendOverlayMessage(
                Component.literal("Gespeichert: ").append(stack.getHoverName()));
    }

    // ---------- Namensschild, Geld unter dem Namen, Item in der Hand ----------

    /** HugoSMP: Flamme, Rang, Name. DonutSMP: dein Rang ersetzt den Rang-Teil. */
    public static Component nameTag(Entity entity, Component original) {
        var mc = Minecraft.getInstance();
        int p = profile();
        if (p < 0 || entity != mc.player) return original;
        PlayerInfo me = mc.player.connection.getPlayerInfo(mc.player.getUUID());
        if (me == null) return original;
        return compose(original, me.getProfile().name(), rank(p), true, p);
    }

    private static java.lang.reflect.Field field(Class<?> type, java.util.function.Predicate<java.lang.reflect.Field> ok) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (var f : c.getDeclaredFields()) {
                if (ok.test(f)) {
                    f.setAccessible(true);
                    return f;
                }
            }
        }
        return null;
    }

    // ---------- Fake-Items wirklich in der Hand ----------

    private static final ItemStack[] applied = new ItemStack[9];

    /**
     * Legt deine Fake-Items in leere Hotbar-Plaetze (nur bei dir im Client, der Server weiss nichts davon).
     * So siehst du sie in der Hand, in der Ich-Ansicht und in F5 wie echte Items.
     */
    static void tickHeld() {
        var mc = Minecraft.getInstance();
        if (mc.player == null) {
            java.util.Arrays.fill(applied, null);
            return;
        }
        var inv = mc.player.getInventory();
        boolean allow = active();
        var items = allow ? library() : null;
        for (int i = 0; i < 9; i++) {
            ItemStack cur = inv.getItem(i);
            int n = Config.data.hotbar[i];
            ItemStack want = allow && n > 0 && n <= items.size() ? items.get(n - 1) : ItemStack.EMPTY;
            if (applied[i] != null) {
                if (cur != applied[i]) {
                    applied[i] = null;                                   // vom Server oder von dir ersetzt
                } else if (want.isEmpty() || !ItemStack.matches(want, cur)) {
                    inv.setItem(i, ItemStack.EMPTY);
                    applied[i] = null;
                    cur = ItemStack.EMPTY;
                } else {
                    continue;
                }
            }
            if (cur.isEmpty() && !want.isEmpty()) {
                ItemStack copy = want.copy();
                inv.setItem(i, copy);
                applied[i] = copy;
            }
        }
    }

    /** True, wenn du gerade ein Fake-Item in der Haupthand haeltst (dann werden Klicks blockiert). */
    public static boolean holdingFake(net.minecraft.world.entity.player.Player player) {
        ItemStack main = player.getMainHandItem();
        for (ItemStack a : applied) {
            if (a != null && a == main) return true;
        }
        return false;
    }

    public static void runCommand(String text) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || text == null) return;
        String cmd = text.strip();
        while (cmd.startsWith("/")) cmd = cmd.substring(1);
        if (!cmd.isEmpty()) mc.player.connection.sendCommand(cmd);
    }

    public static ItemStack fakeMainHand() {
        var mc = Minecraft.getInstance();
        if (!active() || !mc.player.getMainHandItem().isEmpty()) return ItemStack.EMPTY;
        int n = Config.data.hotbar[mc.player.getInventory().getSelectedSlot()];
        var items = library();
        return n > 0 && n <= items.size() ? items.get(n - 1) : ItemStack.EMPTY;
    }

    /** Wird fuer deine eigene Figur aufgerufen (F5): Geld unter dem Namen und Item in der Hand. */
    public static void applyToRenderState(Avatar avatar, Object state) {
        var mc = Minecraft.getInstance();
        if (avatar != mc.player || !active()) return;
        try {
            if (profile() == 0 && !Config.data.money.isEmpty()) {
                var f = field(state.getClass(), x -> x.getName().equals("scoreText") && Component.class.isAssignableFrom(x.getType()));
                if (f != null && f.get(state) instanceof Component old) {
                    String s = plain(old);
                    int d = 0;
                    while (d < s.length() && !Character.isDigit(s.charAt(d))) d++;
                    final int at = d;
                    var sib = cut(old, at, at + 1).getSiblings();
                    Style style = sib.isEmpty() ? Style.EMPTY : sib.get(0).getStyle();
                    f.set(state, cut(old, 0, at).append(Component.literal(Config.data.money).withStyle(x -> style)));
                }
            }
            ItemStack fake = fakeMainHand();
            if (!fake.isEmpty()) {
                boolean right = avatar.getMainArm() == HumanoidArm.RIGHT;
                var f = field(state.getClass(), x -> x.getType() == ItemStackRenderState.class
                        && x.getName().toLowerCase().contains(right ? "right" : "left"));
                if (f != null) {
                    mc.getItemModelResolver().updateForTopItem((ItemStackRenderState) f.get(state), fake,
                            right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                            mc.level, avatar, 0);
                }
            }
        } catch (Exception ignored) {
        }
    }
}

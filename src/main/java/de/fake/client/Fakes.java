package de.fake.client;

import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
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

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.data.enabled || mc.player == null) return false;
        var server = mc.getCurrentServer();
        // Nur auf HugoSMP (und in Einzelspielerwelten zum Testen)
        return server == null || server.ip.toLowerCase().contains("hugosmp");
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
        if (!active()) return line;
        String s = line.getString();
        String[][] values = {{"Geld ", Config.data.money}, {"Gems ", Config.data.gems}, {"Stars ", Config.data.stars}};
        for (String[] v : values) {
            int i = s.indexOf(v[0]);
            if (i < 0 || v[1].isEmpty()) continue;
            int at = i + v[0].length();
            while (at + 1 < s.length() && s.charAt(at) == '\u00a7') at += 2;
            MutableComponent old = cut(line, at, at + 1);
            Style style = old.getSiblings().isEmpty() ? Style.EMPTY : old.getSiblings().get(0).getStyle();
            return cut(line, 0, at).append(Component.literal(v[1]).withStyle(x -> style));
        }
        return line;
    }

    // ---------- Raenge ----------

    public static Component displayName(PlayerInfo info) {
        Component shown = info.getTabListDisplayName();
        if (shown != null) return shown;
        return net.minecraft.world.scores.PlayerTeam.formatNameForTeam(info.getTeam(),
                Component.literal(info.getProfile().name()));
    }

    public static Component rank() {
        if (Config.data.rank == null) return null;
        return ComponentSerialization.CODEC.parse(ops(), Config.data.rank).result().orElse(null);
    }

    public static void setRank(Component prefix) {
        Config.data.rank = prefix == null ? null
                : ComponentSerialization.CODEC.encodeStart(ops(), prefix).result().orElse(null);
        Config.save();
    }

    /** Alle Praefixe, die gerade in der Tab-Liste vorkommen. */
    public static List<Component> ranksOnline() {
        List<Component> out = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        var player = Minecraft.getInstance().player;
        for (PlayerInfo info : player.connection.getOnlinePlayers()) {
            if (info.getProfile().id().equals(player.getUUID())) continue;
            Component full = displayName(info);
            int i = full.getString().indexOf(info.getProfile().name());
            if (i <= 0) continue;
            Component prefix = cut(full, 0, i);
            if (!seen.contains(prefix.getString())) {
                seen.add(prefix.getString());
                out.add(prefix);
            }
        }
        return out;
    }

    /** Merkt sich jeden Rang, der in der Tab-Liste auftaucht. */
    static void collect() {
        if (!active()) return;
        List<String> known = new ArrayList<>();
        for (Component c : savedRanks()) known.add(c.getString());
        boolean changed = false;
        for (Component c : ranksOnline()) {
            if (known.contains(c.getString()) || Config.data.seenRanks.size() >= 60) continue;
            var json = ComponentSerialization.CODEC.encodeStart(ops(), c).result().orElse(null);
            if (json == null) continue;
            Config.data.seenRanks.add(json);
            known.add(c.getString());
            changed = true;
        }
        if (changed) Config.save();
    }

    private static List<Component> savedRanks() {
        List<Component> out = new ArrayList<>();
        for (var json : Config.data.seenRanks) {
            ComponentSerialization.CODEC.parse(ops(), json).result().ifPresent(out::add);
        }
        return out;
    }

    /** Gemerkte Raenge plus Vorlagen fuer alle, die noch fehlen. */
    public static List<Component> allRanks() {
        List<Component> out = savedRanks();
        String[] names = {"MOD", "FAMOUS", "TESTER", "MEDIA", "PREMIUM"};
        int[] colors = {0xFFA51F, 0xFFD700, 0x55FF55, 0xA335EE, 0xB57EDC};
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            if (out.stream().anyMatch(c -> c.getString().contains(name))) continue;
            int color = colors[i];
            out.add(Component.literal(name + " ").withStyle(s -> s.withColor(color).withBold(true)));
        }
        return out;
    }

    public static Component tabName(PlayerInfo info, Component original) {
        if (!active() || !info.getProfile().id().equals(Minecraft.getInstance().player.getUUID())) return original;
        Component rank = rank();
        int i = original.getString().indexOf(info.getProfile().name());
        if (rank == null || i < 0) return original;
        return Component.empty().append(rank).append(cut(original, i, Integer.MAX_VALUE));
    }

    /** Ersetzt deinen echten Rang direkt vor deinem Namen im Chat. */
    public static Component chat(Component message) {
        if (!active()) return message;
        var player = Minecraft.getInstance().player;
        PlayerInfo me = player.connection.getPlayerInfo(player.getUUID());
        Component rank = rank();
        if (me == null || rank == null) return message;
        String name = me.getProfile().name();
        String mine = displayName(me).getString();
        int n = mine.indexOf(name);
        if (n <= 0) return message;
        String real = mine.substring(0, n).strip();
        String text = message.getString();
        int at = text.indexOf(name);
        if (at < 0 || real.isEmpty()) return message;
        int start = text.lastIndexOf(real, at);
        if (start < 0 || !text.substring(start + real.length(), at).isBlank()) return message;
        return cut(message, 0, start).append(rank).append(cut(message, at, Integer.MAX_VALUE));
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
}

package de.fake.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Ein Menue fuer alles: HugoSMP, DonutSMP und Fake Items. */
public class MenuScreen extends Screen {
    private record Btn(String id, int x, int y, int w, int h, Supplier<Component> label, Runnable action) {
        boolean hit(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath("fakeclient", "textures/gui/" + name + ".png");
    }

    private static void logo(GuiGraphicsExtractor g, String name, int x, int y, int size, int texSize) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex(name), x, y, 0f, 0f, size, size, texSize, texSize, texSize, texSize);
    }

    private static List<ItemStack> stacks;
    private static List<String> keys;

    private final List<Btn> buttons = new ArrayList<>();
    private final Map<String, Float> hover = new HashMap<>();
    private final List<Integer> shown = new ArrayList<>();
    private final long opened = System.nanoTime();
    private long last = opened, tabStart = opened, toastAt;
    private String toast = "", query = "";
    private int px, py, W, H;
    private boolean dropOpen;
    private float dropT;
    private int slot = 0, amount = 1;
    private String worthInput = "";
    private float scroll, scrollTarget;
    private int gridX, gridY, gridW, gridH, cols;

    public MenuScreen() {
        super(Component.literal("Fake Client"));
        Sfx.open();
    }

    // ---------- Aufbau ----------

    @Override
    protected void init() {
        W = Math.min(440, width - 16);
        H = Math.min(380, height - 16);
        px = width / 2 - W / 2;
        py = height / 2 - H / 2;
        buttons.clear();
        int tab = Config.data.tab;
        int tw = (W - 32 - 24) / 5;

        add("tab0", 16, 38, tw, 20, () -> Component.literal("HugoSMP"), () -> switchTab(0));
        add("tab1", 16 + tw + 6, 38, tw, 20, () -> Component.literal("DonutSMP"), () -> switchTab(1));
        add("tab2", 16 + 2 * (tw + 6), 38, tw, 20, () -> Component.literal("Fake Items"), () -> switchTab(2));
        add("tab3", 16 + 3 * (tw + 6), 38, tw, 20, () -> Component.literal("Leaderboard"), () -> switchTab(3));
        add("tab4", 16 + 4 * (tw + 6), 38, tw, 20, () -> Component.literal("Extras"), () -> switchTab(4));

        if (tab == 0) {
            field(16, 70, 120, "Geld", Config.data.money, v -> Config.data.money = v);
            field(146, 70, 120, "Gems", Config.data.gems, v -> Config.data.gems = v);
            field(276, 70, 120, "Stars", Config.data.stars, v -> Config.data.stars = v);
            field(276, 98, 120, "Spielzeit", Config.data.playtime, v -> Config.data.playtime = v);
            add("rank", 16, 98, 250, 20, () -> rankLabel(0), () -> nextRank(0));
        } else if (tab == 1) {
            field(16, 70, 120, "Geld", Config.data.donutMoney, v -> Config.data.donutMoney = v);
            field(146, 70, 120, "Shards", Config.data.donutShards, v -> Config.data.donutShards = v);
            field(276, 70, 120, "Spielzeit", Config.data.donutPlaytime, v -> Config.data.donutPlaytime = v);
            add("rank", 16, 98, W - 32, 20, () -> rankLabel(1), () -> nextRank(1));
            List<String> lines = new ArrayList<>(Fakes.seenLines.keySet());
            for (int i = 0; i < Math.min(5, lines.size()); i++) {
                String key = lines.get(i);
                add("line" + i, 16 + i * 70, 128, 66, 20, () -> {
                    Integer role = Config.data.donutRoles.get(key);
                    return Fakes.seenLines.get(key).copy()
                            .append(Component.literal(role == null ? "" : " " + "?GSZKT".charAt(role)));
                }, () -> {
                    Integer r = Config.data.donutRoles.get(key);
                    int next = r == null ? 1 : (r + 1) % 6;
                    if (next == 0) Config.data.donutRoles.remove(key);
                    else Config.data.donutRoles.put(key, next);
                });
            }
        } else if (tab == 2) {
            buildItems();
        } else if (tab == 3) {
            buildLeaderboard();
        } else {
            buildExtras();
        }

        int half = (W - 32 - 6) / 2;
        add("key", 16, H - 54, half, 20, () -> Component.literal("Menü-Taste: " + (Config.data.keyEnabled ? "AN" : "AUS")),
                () -> Config.data.keyEnabled = !Config.data.keyEnabled);
        add("snd", 16 + half + 6, H - 54, half, 20, () -> Component.literal("Klick-Sound: " + (Config.data.sound ? "AN" : "AUS")),
                () -> Config.data.sound = !Config.data.sound);

        int fw = (W - 32 - 18) / 4;
        int fy = H - 28;
        add("on", 16, fy, fw, 20, () -> Component.literal(Config.data.enabled ? "Fakes: AN" : "Fakes: AUS"),
                () -> Config.data.enabled = !Config.data.enabled);
        add("mark", 16 + (fw + 6), fy, fw, 20, () -> Component.literal(Config.data.watermark ? "Logo: AN" : "Logo: AUS"),
                () -> Config.data.watermark = !Config.data.watermark);
        add("theme", 16 + 2 * (fw + 6), fy, fw, 20, () -> Component.literal("Design: " + Theme.name()),
                () -> dropOpen = !dropOpen);
        add("done", 16 + 3 * (fw + 6), fy, fw, 20, () -> Component.literal("Fertig"), this::onClose);
    }

    private void buildExtras() {
        int half = (W - 32 - 6) / 2;
        add("ping", 16, 70, half, 20, () -> Component.literal("Chat-Ping: " + (Config.data.mentionPing ? "AN" : "AUS")),
                () -> Config.data.mentionPing = !Config.data.mentionPing);
        add("clock", 16 + half + 6, 70, half, 20, () -> Component.literal("Uhr-Anzeige: " + (Config.data.clock ? "AN" : "AUS")),
                () -> Config.data.clock = !Config.data.clock);
        field(16, 140, half, "Befehl 1 (ohne /)", Config.data.cmd1, v -> Config.data.cmd1 = v);
        field(16 + half + 6, 140, half, "Befehl 2 (ohne /)", Config.data.cmd2, v -> Config.data.cmd2 = v);
    }

    private void buildLeaderboard() {
        int show = Config.data.lbShow;
        add("lbshow", 16, 70, 200, 20, () -> Component.literal("Anzeige: " + (show == 0 ? "Aus" : show == 1 ? "HugoSMP" : "DonutSMP")),
                () -> {
                    Config.data.lbShow = (Config.data.lbShow + 1) % 3;
                    rebuildWidgets();
                });
        add("lbclear", 224, 70, W - 32 - 208, 20, () -> Component.literal("Gespeichertes löschen"), () -> {
            Fakes.lbClear(Config.data.lbShow == 2 ? 1 : 0);
            toast("Gelöscht");
        });
        if (show == 2) {
            field(16, 130, 120, "Kills", Config.data.donutKills, v -> Config.data.donutKills = v);
            field(146, 130, 120, "Tode", Config.data.donutDeaths, v -> Config.data.donutDeaths = v);
        } else {
            field(16, 130, 120, "Kills", Config.data.kills, v -> Config.data.kills = v);
            field(146, 130, 120, "Tode", Config.data.deaths, v -> Config.data.deaths = v);
            field(276, 130, 120, "Clan", Config.data.clan, v -> Config.data.clan = v);
            field(16, 158, 120, "Ping", Config.data.ping, v -> Config.data.ping = v);
            field(146, 158, 120, "Keyall", Config.data.keyall, v -> Config.data.keyall = v);
        }
    }

    private void buildItems() {
        if (stacks == null) {
            stacks = new ArrayList<>();
            keys = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (item == Items.AIR) continue;
                ItemStack s = new ItemStack(item);
                stacks.add(s);
                keys.add((s.getHoverName().getString() + " " + BuiltInRegistries.ITEM.getKey(item).getPath()).toLowerCase(Locale.ROOT));
            }
        }
        EditBox search = new EditBox(font, px + 16, py + 66, 140, 20, Component.literal("Suche"));
        search.setHint(Component.literal("Item suchen ..."));
        search.setValue(query);
        search.setResponder(s -> {
            query = s;
            filter();
        });
        addRenderableWidget(search);

        for (int i = 0; i < 9; i++) {
            int n = i;
            add("slot" + i, 166 + i * 26, 64, 24, 24, () -> Component.empty(), () -> slot = n);
        }
        int y = 94;
        add("minus", 16, y, 20, 20, () -> Component.literal("-"), () -> amount = Math.max(1, amount - 1));
        add("plus", 86, y, 20, 20, () -> Component.literal("+"), () -> amount = Math.min(99, amount + 1));
        int[] chips = {1, 16, 32, 64};
        for (int i = 0; i < chips.length; i++) {
            int v = chips[i];
            add("chip" + v, 116 + i * 34, y, 30, 20, () -> Component.literal(String.valueOf(v)), () -> amount = v);
        }
        EditBox worth = new EditBox(font, px + 256, py + y, 68, 20, Component.literal("Worth"));
        worth.setMaxLength(16);
        worth.setHint(Component.literal("Worth"));
        worth.setValue(worthInput);
        worth.setResponder(v -> worthInput = v);
        addRenderableWidget(worth);
        add("clear", 330, y, W - 16 - 330, 20, () -> Component.literal("Slot " + (slot + 1) + " leeren"), () -> {
            Config.data.hotbar[slot] = 0;
            toast("Slot " + (slot + 1) + " geleert");
        });

        gridX = px + 16;
        gridY = py + 134;
        gridW = W - 32;
        gridH = H - 134 - 62;
        cols = Math.max(1, gridW / 30);
        filter();
    }

    private void filter() {
        shown.clear();
        String[] q = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        for (int i = 0; i < stacks.size(); i++) {
            boolean ok = true;
            for (String t : q) {
                if (!t.isEmpty() && !keys.get(i).contains(t)) ok = false;
            }
            if (ok) shown.add(i);
        }
        scroll = scrollTarget = 0;
    }

    private void toast(String text) {
        toast = text;
        toastAt = System.nanoTime();
    }

    private void add(String id, int x, int y, int w, int h, Supplier<Component> label, Runnable action) {
        buttons.add(new Btn(id, px + x, py + y, w, h, label, () -> {
            action.run();
            Config.save();
        }));
    }

    private void switchTab(int tab) {
        Config.data.tab = tab;
        if (tab <= 1) Config.data.server = tab;
        tabStart = System.nanoTime();
        rebuildWidgets();
    }

    private void field(int x, int y, int w, String hint, String value, Consumer<String> save) {
        EditBox box = new EditBox(font, px + x, py + y, w, 20, Component.literal(hint));
        box.setMaxLength(32);
        box.setHint(Component.literal(hint));
        box.setValue(value);
        box.setResponder(save);
        addRenderableWidget(box);
    }

    private Component rankLabel(int p) {
        Component r = Fakes.rank(p);
        return Component.literal("Rang: ").append(r == null ? Component.literal("echt") : r);
    }

    private void nextRank(int p) {
        List<Component> ranks = Fakes.allRanks(p);
        Component current = Fakes.rank(p);
        int i = -1;
        for (int k = 0; k < ranks.size(); k++) {
            if (current != null && ranks.get(k).getString().equals(current.getString())) i = k;
        }
        Fakes.setRank(p, i + 1 < ranks.size() ? ranks.get(i + 1) : null);
    }

    // ---------- Zeichnen ----------

    private static int c(float a, int rgb) {
        return (Math.max(0, Math.min(255, (int) a)) << 24) | (rgb & 0xFFFFFF);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private float approach(float cur, float target, float dt, float speed) {
        return cur + (target - cur) * (1f - (float) Math.exp(-dt * speed));
    }

    private float anim(String id, boolean on, float dt) {
        float v = approach(hover.getOrDefault(id, 0f), on ? 1f : 0f, dt, 18f);
        hover.put(id, v);
        return v;
    }

    private static float ease(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return 1f - (float) Math.pow(1f - t, 3);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        // kein Vanilla-Blur
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        float p = ease((now - opened) / 3.0e8f);            // Menue blendet ein
        float q = p * (0.35f + 0.65f * ease((now - tabStart) / 2.2e8f));   // Inhalt blendet beim Tabwechsel ein
        int bg = Theme.bg(), panel = Theme.panel(), accent = Theme.accent();

        g.fill(0, 0, width, height, c(165 * p, bg));
        Theme.paint(g, px, py, W, H, p, (now / 1_000_000L % 1_000_000L) / 1000f);
        g.fill(px, py, px + W, py + 3, c(255 * p, accent));
        g.outline(px, py, W, H, c(120 * p, accent));

        g.text(font, Component.literal("FAKE CLIENT").withStyle(s -> s.withBold(true)), px + 16, py + 12, c(255 * p, accent), true);
        g.text(font, "nur für dich sichtbar", px + 16, py + 24, c(130 * p, 0xFFFFFF), false);
        g.text(font, "v1.0", px + W - 16 - font.width("v1.0"), py + 12, c(130 * p, 0xFFFFFF), false);

        scroll = approach(scroll, scrollTarget, dt, 14f);
        int tab = Config.data.tab;
        for (Btn b : buttons) {
            boolean isTab = b.id.startsWith("tab");
            boolean selected = isTab && b.id.equals("tab" + tab)
                    || (b.id.startsWith("slot") && Integer.parseInt(b.id.substring(4)) == slot);
            boolean slotBtn = b.id.startsWith("slot");
            boolean logoTab = b.id.equals("tab0") || b.id.equals("tab1");
            float a = anim(b.id, b.hit(mx, my), dt);
            float fade = isTab || b.id.equals("on") || b.id.equals("mark") || b.id.equals("theme") || b.id.equals("done") ? p : q;
            int fill = mix(panel, accent, 0.10f + 0.40f * a + (selected ? 0.35f : 0f));
            g.fill(b.x, b.y, b.x + b.w, b.y + b.h, c(240 * fade, fill));
            if (selected) g.outline(b.x, b.y, b.w, b.h, c(255 * fade, accent));
            if (slotBtn) {
                int n = Config.data.hotbar[Integer.parseInt(b.id.substring(4))];
                var lib = Fakes.library();
                if (n > 0 && n <= lib.size()) {
                    g.item(lib.get(n - 1), b.x + 4, b.y + 4);
                } else {
                    g.text(font, String.valueOf(Integer.parseInt(b.id.substring(4)) + 1), b.x + 9, b.y + 8, c(110 * fade, 0xFFFFFF), false);
                }
            } else {
                Component label = b.label.get();
                int shift = logoTab ? 9 : 0;
                g.text(font, label, b.x + (b.w - font.width(label)) / 2 + shift, b.y + (b.h - 8) / 2, c(255 * fade, 0xFFFFFF), false);
                if (logoTab) logo(g, b.id.equals("tab0") ? "hugo_small" : "donut_small", b.x + 6, b.y + 2, 16, 32);
            }
        }

        ItemStack hovered = null;
        if (tab == 0 || tab == 1) {
            // grosses Server-Logo, gestochen scharf (Textur ist 2x so gross wie die Zeichnung)
            logo(g, tab == 0 ? "hugo_big" : "donut_big", px + W / 2 - 48, py + H - 28 - 12 - 96, 96, 192);
        }
        if (tab == 4) {
            g.text(font, "Schnellbefehle: Diese Taste legst du in Minecraft unter Steuerung fest.", px + 16, py + 106, c(190 * q, 0xFFFFFF), true);
            g.text(font, "Der Befehl wird beim Tastendruck abgeschickt, z. B. spawn oder rtp.", px + 16, py + 118, c(130 * q, 0xFFFFFF), true);
            String k1 = FakeClient.cmd1 == null ? "?" : FakeClient.cmd1.getTranslatedKeyMessage().getString();
            String k2 = FakeClient.cmd2 == null ? "?" : FakeClient.cmd2.getTranslatedKeyMessage().getString();
            g.text(font, "Taste 1: " + k1 + "     Taste 2: " + k2, px + 16, py + 166, c(190 * q, 0xFFFFFF), true);
            g.text(font, "Chat-Ping: Ton, wenn dein Name im Chat steht.", px + 16, py + 196, c(130 * q, 0xFFFFFF), true);
            g.text(font, "Uhr: Uhrzeit und Sitzungszeit unter dem Logo oben rechts.", px + 16, py + 208, c(130 * q, 0xFFFFFF), true);
        }
        if (tab == 3) {
            int sel = Config.data.lbShow == 2 ? 1 : 0;
            String name = sel == 1 ? "DonutSMP" : "HugoSMP";
            int n = Fakes.lbCount(sel);
            g.text(font, n == 0 ? name + ": noch nichts gespeichert, spiel einmal auf dem Server"
                    : name + ": " + n + " Zeilen gespeichert", px + 16, py + 98, c(190 * q, 0xFFFFFF), false);
            g.text(font, "Geld, Gems, Stars, Spielzeit stellst du im Server-Tab ein.", px + 16, py + 112, c(130 * q, 0xFFFFFF), false);
            g.text(font, "Das Scoreboard wird automatisch vom Server übernommen,", px + 16, py + 190, c(130 * q, 0xFFFFFF), false);
            g.text(font, "samt Schrift. Auf anderen Servern und in Einzelspielerwelten zeigt die Mod es rechts an.", px + 16, py + 202, c(130 * q, 0xFFFFFF), false);
            g.text(font, "Einzelspieler: /spawn und /rtp (brauchen Cheats).", px + 16, py + 220, c(130 * q, 0xFFFFFF), false);
        }
        if (tab == 1) {
            String hint = Fakes.seenLines.isEmpty()
                    ? "Keine Zeilen erkannt: auf DonutSMP das Menü neu öffnen"
                    : "Zeile anklicken: G Geld, S Shards, Z Zeit, K Kills, T Tode";
            g.text(font, hint, px + 16, py + 154, c(140 * q, 0xFFFFFF), true);
            if (Fakes.seenLines.isEmpty()) {
                int yy = py + 170;
                g.text(font, "Intern gesehen (für den Entwickler):", px + 16, yy, c(120 * q, 0xFFFFFF), true);
                for (String d : Fakes.debugLines) {
                    yy += 11;
                    g.text(font, d, px + 16, yy, c(120 * q, 0xFFFFFF), true);
                }
            }
        } else if (tab == 2) {
            g.text(font, String.valueOf(amount), px + 36 + (50 - font.width(String.valueOf(amount))) / 2, py + 100, c(255 * q, 0xFFFFFF), false);
            g.text(font, "Worth: Wert eintippen, dann Item anklicken (- löscht). Zeigt sich als ~$ im Tooltip.", px + 16, py + 119, c(150 * q, 0xFFFFFF), true);
            hovered = drawGrid(g, mx, my, dt, q, panel, accent);
        }

        float age = (now - toastAt) / 1e9f;
        if (!toast.isEmpty() && age < 2.2f) {
            float a = age < 1.6f ? 1f : (2.2f - age) / 0.6f;
            int tw = font.width(toast) + 20;
            g.fill(width / 2 - tw / 2, py + H - 84, width / 2 + tw / 2, py + H - 64, c(240 * a, mix(panel, accent, 0.45f)));
            g.text(font, toast, width / 2 - font.width(toast) / 2, py + H - 78, c(255 * a, 0xFFFFFF), false);
        }

        super.extractRenderState(g, mx, my, delta);   // Eingabefelder

        drawDrop(g, mx, my, dt, panel, accent);

        if (hovered != null) {
            Component name = hovered.getHoverName();
            Component worth = Fakes.worthOf(hovered);
            g.setTooltipForNextFrame(font, worth == null ? name : name.copy().append(Component.literal("   ")).append(worth), mx, my);
        }
        for (Btn b : buttons) {
            if (b.id.startsWith("slot") && b.hit(mx, my)) {
                int n = Config.data.hotbar[Integer.parseInt(b.id.substring(4))];
                var lib = Fakes.library();
                if (n > 0 && n <= lib.size()) g.setTooltipForNextFrame(font, lib.get(n - 1).getHoverName(), mx, my);
            }
        }
    }

    // ---------- Design-Rolle (klappt auf wie eine Schriftrolle) ----------

    private int[] dropRect() {
        Btn theme = null;
        for (Btn b : buttons) if (b.id.equals("theme")) theme = b;
        int n = Theme.ALL.length;
        int avail = theme.y - py - 8;
        int rowH = Math.max(12, Math.min(18, (avail - 14) / n));
        int full = n * rowH + 14;
        int w = 176;
        int x = Math.min(theme.x, px + W - 16 - w);
        int bottom = theme.y - 4;
        int h = (int) (full * dropT);
        return new int[]{x, bottom - h, w, h, rowH, full};
    }

    private void drawDrop(GuiGraphicsExtractor g, int mx, int my, float dt, int panel, int accent) {
        dropT = approach(dropT, dropOpen ? 1f : 0f, dt, 11f);
        if (dropT < 0.01f) return;
        int[] r = dropRect();
        int x = r[0], y = r[1], w = r[2], h = r[3], rowH = r[4], full = r[5];
        float a = Math.min(1f, dropT * 1.6f);
        g.fill(x, y, x + w, y + h, c(250 * a, mix(panel, 0x000000, 0.35f)));
        g.outline(x, y, w, h, c(200 * a, accent));
        g.enableScissor(x, y, x + w, y + h);
        int bottom = y + h;
        for (int i = 0; i < Theme.ALL.length; i++) {
            Theme.T t = Theme.ALL[i];
            int ry = bottom - full + 8 + i * rowH;   // Eintraege rollen von unten nach oben auf
            boolean over = mx >= x && mx < x + w && my >= ry && my < ry + rowH && my >= y && my < bottom;
            float ha = anim("d" + i, over, dt);
            if (i == Config.data.theme) g.fill(x + 3, ry, x + w - 3, ry + rowH, c(90 * a, accent));
            else if (ha > 0.02f) g.fill(x + 3, ry, x + w - 3, ry + rowH, c(70 * ha * a, accent));
            int sw = Math.max(8, rowH - 4);
            g.fill(x + 8, ry + 2, x + 8 + sw + 6, ry + 2 + sw, c(255 * a, t.panel()));
            g.fill(x + 8 + sw / 2 + 3, ry + 2, x + 8 + sw + 6, ry + 2 + sw, c(255 * a, t.accent()));
            g.text(font, t.name(), x + 22 + sw, ry + (rowH - 8) / 2, c(255 * a, 0xFFFFFF), false);
        }
        g.disableScissor();
        // Rollen-Kante oben: wandert beim Aufklappen mit
        g.fillGradient(x - 2, y - 3, x + w + 2, y + 1, c(255 * a, 0xFFFFFF), c(255 * a, mix(accent, 0x000000, 0.5f)));
        g.fillGradient(x - 2, bottom - 1, x + w + 2, bottom + 3, c(255 * a, mix(accent, 0x000000, 0.5f)), c(255 * a, 0xFFFFFF));
    }

    private ItemStack drawGrid(GuiGraphicsExtractor g, int mx, int my, float dt, float q, int panel, int accent) {
        g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
        int rows = (shown.size() + cols - 1) / cols;
        float maxScroll = Math.max(0, rows * 30 - gridH);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        ItemStack hovered = null;
        int firstRow = Math.max(0, (int) (scroll / 30) - 1);
        int lastRow = Math.min(rows, (int) ((scroll + gridH) / 30) + 2);
        for (int row = firstRow; row < lastRow; row++) {
            for (int col = 0; col < cols; col++) {
                int idx = row * cols + col;
                if (idx >= shown.size()) break;
                int x = gridX + col * 30;
                int y = gridY + row * 30 - (int) scroll;
                boolean over = mx >= x && mx < x + 26 && my >= y && my < y + 26 && my >= gridY && my < gridY + gridH;
                float a = anim("g" + idx, over, dt);
                g.fill(x, y, x + 26, y + 26, c(225 * q, mix(panel, accent, 0.06f + 0.45f * a)));
                if (over) {
                    hovered = stacks.get(shown.get(idx));
                    g.outline(x, y, 26, 26, c(255, accent));
                }
                g.pose().pushMatrix();
                g.pose().translate(x + 13f, y + 13f);
                float s = 1f + 0.35f * a;
                g.pose().scale(s, s);
                g.pose().translate(-8f, -8f);
                g.item(stacks.get(shown.get(idx)), 0, 0);
                g.pose().popMatrix();
            }
        }
        g.disableScissor();
        if (maxScroll > 0) {
            float h = Math.max(24, gridH * (gridH / (rows * 30f)));
            float y = gridY + (gridH - h) * (scroll / maxScroll);
            g.fill(gridX + gridW + 3, (int) y, gridX + gridW + 6, (int) (y + h), c(200 * q, accent));
        }
        return hovered;
    }

    // ---------- Eingabe ----------

    private void playFor(String id) {
        switch (id) {
            case "tab0", "tab1", "tab2", "tab3", "tab4" -> Sfx.tab();
            case "ping" -> { if (Config.data.mentionPing) Sfx.switchOn(); else Sfx.switchOff(); }
            case "clock" -> { if (Config.data.clock) Sfx.switchOn(); else Sfx.switchOff(); }
            case "on" -> { if (Config.data.enabled) Sfx.switchOn(); else Sfx.switchOff(); }
            case "mark" -> { if (Config.data.watermark) Sfx.switchOn(); else Sfx.switchOff(); }
            case "key" -> { if (Config.data.keyEnabled) Sfx.switchOn(); else Sfx.switchOff(); }
            case "snd" -> { if (Config.data.sound) Sfx.switchOn(); }
            case "theme" -> Sfx.open();
            default -> Sfx.click();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (dropOpen) {
            int[] r = dropRect();
            double mx = event.x(), my = event.y();
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                int i = (int) ((my - (r[1] + r[3] - r[5] + 8)) / r[4]);
                if (i >= 0 && i < Theme.ALL.length) {
                    Sfx.select();
                    Config.data.theme = i;
                    Config.save();
                    dropOpen = false;
                    rebuildWidgets();
                }
                return true;
            }
            for (Btn b : buttons) {
                if (b.id.equals("theme") && b.hit(mx, my)) {
                    dropOpen = false;
                    return true;
                }
            }
            dropOpen = false;
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        // Die Maustasten-Nummer wird bewusst nicht geprueft: sie ist je nach Version anders.
        double mx = event.x(), my = event.y();
        for (Btn b : buttons) {
            if (b.hit(mx, my)) {
                b.action.run();
                playFor(b.id);
                return true;
            }
        }
        if (Config.data.tab == 2 && mx >= gridX && mx < gridX + gridW && my >= gridY && my < gridY + gridH) {
            int col = (int) ((mx - gridX) / 30);
            int row = (int) ((my - gridY + scroll) / 30);
            int idx = row * cols + col;
            if (col < cols && idx >= 0 && idx < shown.size() && (mx - gridX) % 30 < 26 && (my - gridY + scroll) % 30 < 26) {
                ItemStack chosen = new ItemStack(stacks.get(shown.get(idx)).getItem(), amount);
                Sfx.select();
                Config.data.hotbar[slot] = Fakes.addStack(chosen);
                String wv = worthInput.strip();
                String wkey = BuiltInRegistries.ITEM.getKey(chosen.getItem()).toString();
                if (wv.equals("-")) Config.data.worth.remove(wkey);
                else if (!wv.isEmpty()) Config.data.worth.put(wkey, wv);
                Config.save();
                toast("Slot " + (slot + 1) + ": " + amount + "x " + chosen.getHoverName().getString());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        if (Config.data.tab != 2) return false;
        scrollTarget -= (float) sy * 60f;
        return true;
    }

    @Override
    public void onClose() {
        Config.save();
        super.onClose();
    }
}

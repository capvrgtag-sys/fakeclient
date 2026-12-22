package de.fake.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/** Grosses Vollbild-Menue: jedes Item waehlen, Menge einstellen, auf einen Hotbar-Platz legen. */
public class ItemPickerScreen extends Screen {
    // Name, Hintergrund, Flaeche, Akzent
    private static final Object[][] THEMES = {
            {"Violett", 0x0B0714, 0x1A1230, 0xA855F7},
            {"Ozean", 0x050E18, 0x0F1E30, 0x38BDF8},
            {"Wald", 0x06110A, 0x10211A, 0x4ADE80},
            {"Blut", 0x150608, 0x261014, 0xF43F5E},
            {"Gold", 0x130F08, 0x241C10, 0xFBBF24},
            {"Dunkel", 0x000000, 0x161616, 0xE5E5E5}};
    private static final int[] OPACITY = {235, 190, 140};

    private static List<ItemStack> stacks;
    private static List<String> keys;

    private record Btn(String id, int x, int y, int w, int h, Supplier<String> label, Runnable action) {
        boolean hit(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Btn> buttons = new ArrayList<>();
    private final Map<String, Float> hover = new HashMap<>();
    private final List<Integer> shown = new ArrayList<>();
    private EditBox search;
    private int slot = 0;
    private int amount = 1;
    private float scroll, scrollTarget;
    private int gridX, gridY, gridW, gridH, cols;
    private long opened, last;
    private String toast = "";
    private long toastAt;

    public ItemPickerScreen() {
        super(Component.literal("Item-Menü"));
    }

    // ---------- Aufbau ----------

    @Override
    protected void init() {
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
        opened = last = System.nanoTime();
        int m = 18;
        buttons.clear();

        buttons.add(new Btn("done", width - m - 70, m, 70, 20, () -> "Fertig", this::onClose));
        buttons.add(new Btn("theme", width - m - 70 - 6 - 110, m, 110, 20,
                () -> "Design: " + THEMES[Config.data.theme][0], () -> {
            Config.data.theme = (Config.data.theme + 1) % THEMES.length;
            Config.save();
        }));
        buttons.add(new Btn("opac", width - m - 70 - 6 - 110 - 6 - 100, m, 100, 20,
                () -> "Deckkraft " + (100 - Config.data.opacity * 20) + "%", () -> {
            Config.data.opacity = (Config.data.opacity + 1) % OPACITY.length;
            Config.save();
        }));

        search = new EditBox(font, m, 46, 220, 20, Component.literal("Suche"));
        search.setHint(Component.literal("Item suchen ..."));
        search.setResponder(s -> filter());
        addRenderableWidget(search);

        for (int i = 0; i < 9; i++) {
            int n = i;
            buttons.add(new Btn("slot" + i, m + 244 + i * 26, 44, 24, 24, () -> "", () -> slot = n));
        }

        int y = 78;
        buttons.add(new Btn("minus", m, y, 20, 20, () -> "-", () -> amount = Math.max(1, amount - 1)));
        buttons.add(new Btn("plus", m + 70, y, 20, 20, () -> "+", () -> amount = Math.min(99, amount + 1)));
        int[] chips = {1, 16, 32, 64};
        for (int i = 0; i < chips.length; i++) {
            int v = chips[i];
            buttons.add(new Btn("chip" + v, m + 100 + i * 36, y, 32, 20, () -> String.valueOf(v), () -> amount = v));
        }
        buttons.add(new Btn("clear", m + 100 + 4 * 36 + 8, y, 130, 20,
                () -> "Slot " + (slot + 1) + " leeren", () -> {
            Config.data.hotbar[slot] = 0;
            Config.save();
            toast("Slot " + (slot + 1) + " geleert");
        }));

        gridX = m;
        gridY = 108;
        gridW = width - 2 * m;
        gridH = height - gridY - m;
        cols = Math.max(1, gridW / 30);
        filter();
    }

    private void filter() {
        shown.clear();
        String[] q = search == null ? new String[0] : search.getValue().toLowerCase(Locale.ROOT).trim().split("\\s+");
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

    /** Bildrate-unabhaengiges, weiches Annaehern. */
    private float approach(float cur, float target, float dt, float speed) {
        return cur + (target - cur) * (1f - (float) Math.exp(-dt * speed));
    }

    private float anim(String id, boolean on, float dt) {
        float v = approach(hover.getOrDefault(id, 0f), on ? 1f : 0f, dt, 18f);
        hover.put(id, v);
        return v;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        // bewusst leer: kein Vanilla-Blur, das Menue zeichnet seinen Hintergrund selbst
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        float t = Math.min(1f, (now - opened) / 3.2e8f);
        float p = 1f - (float) Math.pow(1f - t, 3);          // easeOutCubic
        float off = (1f - p) * 16f;

        Object[] th = THEMES[Config.data.theme];
        int bg = (int) th[1], panel = (int) th[2], accent = (int) th[3];
        g.fill(0, 0, width, height, c(OPACITY[Config.data.opacity] * p, bg));

        scroll = approach(scroll, scrollTarget, dt, 14f);
        float vy = my - off;

        g.pose().pushMatrix();
        g.pose().translate(0f, off);

        g.text(font, title, 18, 24, c(255 * p, accent), true);
        g.text(font, Component.literal(shown.size() + " Items"), 18, 34 + 0, c(150 * p, 0xFFFFFF), false);

        for (Btn b : buttons) {
            boolean over = b.hit(mx, vy);
            boolean selected = b.id.startsWith("slot") && Integer.parseInt(b.id.substring(4)) == slot;
            float a = anim(b.id, over, dt);
            int fill = mix(panel, accent, 0.12f + 0.38f * a + (selected ? 0.25f : 0f));
            g.fill(b.x, b.y, b.x + b.w, b.y + b.h, c(235 * p, fill));
            if (selected) g.outline(b.x, b.y, b.w, b.h, c(255 * p, accent));
            String label = b.label.get();
            if (!label.isEmpty()) {
                g.text(font, label, b.x + (b.w - font.width(label)) / 2, b.y + (b.h - 8) / 2, c(255 * p, 0xFFFFFF), false);
            }
            if (b.id.startsWith("slot")) {
                int n = Config.data.hotbar[Integer.parseInt(b.id.substring(4))];
                var lib = Fakes.library();
                if (n > 0 && n <= lib.size()) g.item(lib.get(n - 1), b.x + 4, b.y + 4);
            }
        }
        g.text(font, Component.literal("Slot"), 18 + 244, 34, c(150 * p, 0xFFFFFF), false);
        g.text(font, Component.literal(String.valueOf(amount)), 18 + 20 + (50 - font.width(String.valueOf(amount))) / 2,
                84, c(255 * p, 0xFFFFFF), false);

        // Raster
        g.enableScissor(gridX, gridY + (int) off, gridX + gridW, gridY + gridH + (int) off);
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
                boolean over = mx >= x && mx < x + 26 && vy >= y && vy < y + 26
                        && vy >= gridY && vy < gridY + gridH;
                float a = anim("g" + idx, over, dt);
                g.fill(x, y, x + 26, y + 26, c(220 * p, mix(panel, accent, 0.05f + 0.45f * a)));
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

        // Scroll-Leiste
        if (maxScroll > 0) {
            float h = Math.max(24, gridH * (gridH / (rows * 30f)));
            float y = gridY + (gridH - h) * (scroll / maxScroll);
            g.fill(gridX + gridW + 4, (int) y, gridX + gridW + 7, (int) (y + h), c(200 * p, accent));
        }

        // kurze Meldung unten, blendet weich aus
        float age = (now - toastAt) / 1e9f;
        if (!toast.isEmpty() && age < 2.2f) {
            float a = age < 1.6f ? 1f : (2.2f - age) / 0.6f;
            int tw = font.width(toast) + 20;
            g.fill(width / 2 - tw / 2, height - 40, width / 2 + tw / 2, height - 20, c(235 * a, mix(panel, accent, 0.4f)));
            g.text(font, toast, width / 2 - font.width(toast) / 2, height - 34, c(255 * a, 0xFFFFFF), false);
        }
        g.pose().popMatrix();

        super.extractRenderState(g, mx, my, delta);   // Suchfeld
        if (hovered != null) g.setTooltipForNextFrame(font, hovered.getHoverName(), mx, my);
    }

    // ---------- Eingabe ----------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != 0) return false;
        float off = (1f - Math.min(1f, (System.nanoTime() - opened) / 3.2e8f)) * 16f;
        double mx = event.x(), my = event.y() - off;
        for (Btn b : buttons) {
            if (b.hit(mx, my)) {
                b.action.run();
                return true;
            }
        }
        if (mx >= gridX && mx < gridX + gridW && my >= gridY && my < gridY + gridH) {
            int col = (int) ((mx - gridX) / 30);
            int row = (int) ((my - gridY + scroll) / 30);
            int idx = row * cols + col;
            if (col < cols && idx >= 0 && idx < shown.size() && (mx - gridX) % 30 < 26 && (my - gridY + scroll) % 30 < 26) {
                ItemStack chosen = new ItemStack(stacks.get(shown.get(idx)).getItem(), amount);
                Config.data.hotbar[slot] = Fakes.addStack(chosen);
                Config.save();
                toast("Slot " + (slot + 1) + ": " + amount + "x " + chosen.getHoverName().getString());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        scrollTarget -= (float) sy * 60f;
        return true;
    }

    @Override
    public void onClose() {
        Config.save();
        super.onClose();
    }
}

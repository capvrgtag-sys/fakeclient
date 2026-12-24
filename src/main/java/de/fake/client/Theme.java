package de.fake.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Alle Designs fuer das Menue. Erste sechs bleiben wie bisher, damit gespeicherte Auswahl passt. */
public class Theme {
    public static final int PLAIN = 0, GRADIENT = 1, WOOD = 2, WINTER = 3, SUMMER = 4, WATER = 5,
            NEON = 6, PETALS = 7, EMBERS = 8, STARS = 9, IMAGE = 10;

    public record T(String name, int bg, int panel, int accent, int style, int c1, int c2) {}

    public static final T[] ALL = {
            new T("Violett", 0x0B0714, 0x1A1230, 0xA855F7, PLAIN, 0, 0),
            new T("Ozean", 0x050E18, 0x0F1E30, 0x38BDF8, PLAIN, 0, 0),
            new T("Wald", 0x06110A, 0x10211A, 0x4ADE80, PLAIN, 0, 0),
            new T("Blut", 0x150608, 0x261014, 0xF43F5E, PLAIN, 0, 0),
            new T("Gold", 0x130F08, 0x241C10, 0xFBBF24, PLAIN, 0, 0),
            new T("Dunkel", 0x000000, 0x161616, 0xE5E5E5, PLAIN, 0, 0),
            new T("Holz", 0x170D06, 0x4A2E17, 0xE0A458, WOOD, 0, 0),
            new T("Winter", 0x08121F, 0x16293F, 0xBFE6FF, WINTER, 0x0D1E36, 0x24476E),
            new T("Sommer", 0x2A1805, 0x5A3A0C, 0xFFD34D, SUMMER, 0xE8832A, 0xFFD36B),
            new T("Wasser", 0x03121C, 0x0B3A55, 0x4FD1FF, WATER, 0x0B4A6B, 0x041A2A),
            new T("Sonnenuntergang", 0x120820, 0x3A1A4A, 0xFF8A4C, GRADIENT, 0x2B1055, 0xE2603A),
            new T("Wüste", 0x20150A, 0x5A4220, 0xFFE0A0, GRADIENT, 0xE0B25A, 0x8A5A22),
            new T("Neon", 0x05000F, 0x14002C, 0x00FFC8, NEON, 0, 0),
            new T("Kirschblüte", 0x1E0A18, 0x5A2548, 0xFFB7D5, PETALS, 0x3A1230, 0x7A305F),
            new T("Lava", 0x120404, 0x3A0F0A, 0xFF7A1A, EMBERS, 0x1A0505, 0x5A140A),
            new T("Weltall", 0x01020A, 0x0B1030, 0x9AA8FF, STARS, 0x02030A, 0x0E1538),
            new T("Eigenes Bild", 0x000000, 0x161616, 0xFFFFFF, IMAGE, 0, 0)};

    public static T cur() {
        return ALL[Math.max(0, Math.min(ALL.length - 1, Config.data.theme))];
    }

    public static int bg() { return cur().bg; }
    public static int panel() { return cur().panel; }
    public static int accent() { return cur().accent; }
    public static String name() { return cur().name; }
    public static boolean isImage() { return cur().style == IMAGE; }

    // ---------- Zeichnen ----------

    private static int col(int rgb, float a) {
        return (Math.max(0, Math.min(255, (int) a)) << 24) | (rgb & 0xFFFFFF);
    }

    private static float rnd(int i) {
        int x = i * 0x9E3779B1;
        x ^= x >>> 15;
        x *= 0x85EBCA6B;
        x ^= x >>> 13;
        return (x & 0xFFFF) / 65535f;
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static void drift(GuiGraphicsExtractor g, int x, int y, int w, int h, int n, int rgb, float alpha,
                              float speed, float sway, float t, boolean up, int size, float f) {
        for (int i = 0; i < n; i++) {
            float rx = rnd(i * 3 + 1), ry = rnd(i * 3 + 2), rs = 0.5f + rnd(i * 3 + 3);
            float dy = (up ? -1 : 1) * t * speed * rs * 4f;
            float py = (((ry * h + dy) % h) + h) % h;
            float px = (((rx * w + (float) Math.sin(t * rs + i) * sway) % w) + w) % w;
            g.fill(x + (int) px, y + (int) py, x + (int) px + size, y + (int) py + size, col(rgb, alpha * f));
        }
    }

    /** Zeichnet den Hintergrund der Menue-Flaeche. f = Einblend-Faktor 0..1, t = Zeit in Sekunden. */
    public static void paint(GuiGraphicsExtractor g, int x, int y, int w, int h, float f, float t) {
        T th = cur();
        switch (th.style) {
            case GRADIENT -> g.fillGradient(x, y, x + w, y + h, col(th.c1, 250 * f), col(th.c2, 250 * f));
            case WOOD -> {
                g.fill(x, y, x + w, y + h, col(th.panel, 255 * f));
                int rowH = 18;
                for (int r = 0; r * rowH < h; r++) {
                    int ry = y + r * rowH;
                    int tone = mix(th.panel, rnd(r * 7) > 0.5f ? 0xFFFFFF : 0x000000, 0.04f + 0.10f * rnd(r * 13));
                    g.fill(x, ry, x + w, Math.min(y + h, ry + rowH - 1), col(tone, 255 * f));
                    g.fill(x, Math.min(y + h - 1, ry + rowH - 1), x + w, Math.min(y + h, ry + rowH), col(0x000000, 110 * f));
                    int off = (int) (rnd(r * 5) * 140);
                    for (int jx = x + off - 140; jx < x + w; jx += 140) {
                        if (jx >= x) g.fill(jx, ry, jx + 2, Math.min(y + h, ry + rowH), col(0x000000, 90 * f));
                    }
                    for (int k = 0; k < 2; k++) {
                        int gx = x + (int) (rnd(r * 11 + k) * w), gy = ry + 3 + (int) (rnd(r * 17 + k) * 11);
                        int len = 40 + (int) (rnd(r * 19 + k) * 60);
                        g.fill(gx, gy, Math.min(x + w, gx + len), gy + 1, col(0x000000, 40 * f));
                    }
                }
            }
            case WINTER -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                drift(g, x, y, w, h, 60, 0xFFFFFF, 220, 9f, 9f, t, false, 2, f);
                drift(g, x, y, w, h, 40, 0xDDEEFF, 140, 5f, 5f, t, false, 1, f);
                g.fillGradient(x, y + h - 26, x + w, y + h, col(0xFFFFFF, 0), col(0xFFFFFF, 70 * f));
            }
            case SUMMER -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                int cx = x + w - 64, cy = y + 56;
                for (int ring = 3; ring >= 0; ring--) {
                    int r = 24 + ring * 10;
                    float a = ring == 0 ? 255 : 26 + (3 - ring) * 8;
                    for (int dy = -r; dy <= r; dy++) {
                        int half = (int) Math.sqrt(r * r - dy * dy);
                        g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, col(ring == 0 ? 0xFFF3B0 : 0xFFF3B0, a * f));
                    }
                }
            }
            case WATER -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                for (int row = 0; row * 16 < h; row++) {
                    int by = y + row * 16;
                    for (int cx = 0; cx < w; cx += 8) {
                        int off = (int) Math.round(Math.sin(t * 1.4 + cx * 0.05 + row * 0.9) * 3);
                        int yy = by + 8 + off;
                        if (yy >= y && yy + 2 <= y + h) g.fill(x + cx, yy, x + Math.min(w, cx + 8), yy + 2, col(0xBFEFFF, (22 + row % 3 * 6) * f));
                    }
                }
                drift(g, x, y, w, h, 25, 0xBFEFFF, 100, 6f, 6f, t, true, 2, f);
            }
            case NEON -> {
                g.fill(x, y, x + w, y + h, col(th.panel, 255 * f));
                for (int gx = 0; gx < w; gx += 24) g.fill(x + gx, y, x + gx + 1, y + h, col(th.accent, 24 * f));
                for (int gy = 0; gy < h; gy += 24) g.fill(x, y + gy, x + w, y + gy + 1, col(th.accent, 24 * f));
                int band = (int) ((t * 50) % h);
                g.fillGradient(x, y + band, x + w, y + Math.min(h, band + 18), col(th.accent, 0), col(th.accent, 46 * f));
            }
            case PETALS -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                drift(g, x, y, w, h, 45, 0xFFB7D5, 230, 8f, 14f, t, false, 2, f);
                drift(g, x, y, w, h, 25, 0xFFFFFF, 150, 5f, 10f, t, false, 1, f);
            }
            case EMBERS -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                drift(g, x, y, w, h, 50, 0xFF7A1A, 230, 10f, 6f, t, true, 2, f);
                drift(g, x, y, w, h, 30, 0xFFD27A, 200, 6f, 4f, t, true, 1, f);
            }
            case STARS -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                for (int i = 0; i < 80; i++) {
                    float tw = 0.5f + 0.5f * (float) Math.sin(t * (0.8f + rnd(i * 3)) * 2f + i);
                    int sx = x + (int) (rnd(i * 5 + 1) * w), sy = y + (int) (rnd(i * 5 + 2) * h);
                    int size = rnd(i * 5 + 3) > 0.9f ? 2 : 1;
                    g.fill(sx, sy, sx + size, sy + size, col(0xFFFFFF, (70 + 185 * tw) * f));
                }
            }
            case IMAGE -> {
                g.fill(x, y, x + w, y + h, col(th.panel, 255 * f));
                BgImage.draw(g, x, y, w, h);
            }
            default -> g.fill(x, y, x + w, y + h, col(th.panel, 247 * f));
        }
        if (th.style != PLAIN) g.fill(x, y, x + w, y + h, col(0x000000, (th.style == IMAGE ? 110 : 60) * f));
    }
}

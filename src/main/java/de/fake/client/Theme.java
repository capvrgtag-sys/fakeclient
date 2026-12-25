package de.fake.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Alle Designs fuer das Menue. Jedes hat einen eigenen, animierten Hintergrund. */
public class Theme {
    public static final int PLAIN = 0, WOOD = 2, WINTER = 3, SUMMER = 4, WATER = 5, NEON = 6, PETALS = 7,
            EMBERS = 8, STARS = 9, SUNSET = 10, DESERT = 11;

    public record T(String name, int bg, int panel, int accent, int style, int c1, int c2) {}

    public static final T[] ALL = {
            new T("Violett", 0x0B0714, 0x1E1338, 0xA855F7, PLAIN, 0, 0),
            new T("Ozean", 0x050E18, 0x102440, 0x38BDF8, PLAIN, 0, 0),
            new T("Wald", 0x06110A, 0x12281C, 0x4ADE80, PLAIN, 0, 0),
            new T("Blut", 0x150608, 0x2E1018, 0xF43F5E, PLAIN, 0, 0),
            new T("Gold", 0x130F08, 0x2C2112, 0xFBBF24, PLAIN, 0, 0),
            new T("Dunkel", 0x000000, 0x1A1A1A, 0xE5E5E5, PLAIN, 0, 0),
            new T("Holz", 0x170D06, 0x4A2E17, 0xE0A458, WOOD, 0, 0),
            new T("Winter", 0x08121F, 0x16304D, 0xBFE6FF, WINTER, 0x07111F, 0x2A5683),
            new T("Sommer", 0x0B2A44, 0x14527A, 0xFFD34D, SUMMER, 0x3FA9E6, 0xFFD9A0),
            new T("Wasser", 0x03121C, 0x0B3A55, 0x4FD1FF, WATER, 0x0E5A80, 0x041C2C),
            new T("Sonnenuntergang", 0x120820, 0x3A1A4A, 0xFF8A4C, SUNSET, 0x1B0F3B, 0x8A2F6A),
            new T("Wüste", 0x20150A, 0x5A4220, 0xFFE0A0, DESERT, 0xF6D58A, 0xFFEFC8),
            new T("Neon", 0x05000F, 0x1A0038, 0x00FFC8, NEON, 0x0A0020, 0x2E0058),
            new T("Kirschblüte", 0x1E0A18, 0x5A2548, 0xFFB7D5, PETALS, 0x3A1230, 0x8A3A6C),
            new T("Lava", 0x120404, 0x3A0F0A, 0xFF7A1A, EMBERS, 0x180404, 0x5E140A),
            new T("Weltall", 0x01020A, 0x0E1438, 0x9AA8FF, STARS, 0x02030A, 0x101846)};

    public static T cur() {
        return ALL[Math.max(0, Math.min(ALL.length - 1, Config.data.theme))];
    }

    public static int bg() { return cur().bg; }
    public static int panel() { return cur().panel; }
    public static int accent() { return cur().accent; }
    public static String name() { return cur().name; }

    // ---------- Hilfen ----------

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

    /** Teilchen, die langsam fallen oder steigen. */
    private static void drift(GuiGraphicsExtractor g, int x, int y, int w, int h, int n, int seed, int rgb, float alpha,
                              float speed, float sway, float t, boolean up, int size, float f) {
        for (int i = 0; i < n; i++) {
            float rx = rnd(seed + i * 3 + 1), ry = rnd(seed + i * 3 + 2), rs = 0.5f + rnd(seed + i * 3 + 3);
            float dy = (up ? -1 : 1) * t * speed * rs * 4f;
            float py = (((ry * h + dy) % h) + h) % h;
            float px = (((rx * w + (float) Math.sin(t * rs + i) * sway) % w) + w) % w;
            g.fill(x + (int) px, y + (int) py, x + (int) px + size, y + (int) py + size, col(rgb, alpha * f));
        }
    }

    /** Weiches Lichtband: faedet nach oben und unten aus. */
    private static void band(GuiGraphicsExtractor g, int x, int w, int cy, int hh, int rgb, float a) {
        g.fillGradient(x, cy - hh, x + w, cy, col(rgb, 0), col(rgb, a));
        g.fillGradient(x, cy, x + w, cy + hh, col(rgb, a), col(rgb, 0));
    }

    private static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int rgb, float a) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, col(rgb, a));
        }
    }

    /** Hintergrund-Silhouette (Huegel, Duenen oder Berge), von baseY nach unten gefuellt. */
    private static void silhouette(GuiGraphicsExtractor g, int x, int y, int w, int h, int baseY, int amp, double freq,
                                   double phase, int rgb, float a, boolean peaks, boolean snow) {
        for (int cx = 0; cx < w; cx += 2) {
            double v = peaks ? 1 - Math.abs((((cx * freq + phase) % 2) + 2) % 2 - 1)
                    : 0.5 + 0.5 * Math.sin(cx * freq + phase);
            int top = baseY - (int) (amp * v);
            g.fill(x + cx, y + top, x + cx + 2, y + h, col(rgb, a));
            if (snow && v > 0.72) g.fill(x + cx, y + top, x + cx + 2, y + top + 3, col(0xFFFFFF, a * 0.7f));
        }
    }

    private static void cloud(GuiGraphicsExtractor g, int cx, int cy, int s, float a) {
        g.fill(cx - s, cy, cx + s, cy + s / 3, col(0xFFFFFF, a));
        g.fill(cx - s / 2, cy - s / 4, cx + s / 3, cy, col(0xFFFFFF, a));
        g.fill(cx - s / 6, cy - s / 3, cx + s / 2, cy - s / 8, col(0xFFFFFF, a));
    }

    // ---------- Zeichnen ----------

    /** Zeichnet den Hintergrund der Menue-Flaeche. f = Einblend-Faktor 0..1, t = Zeit in Sekunden. */
    public static void paint(GuiGraphicsExtractor g, int x, int y, int w, int h, float f, float t) {
        T th = cur();
        g.enableScissor(x, y, x + w, y + h);
        float shade = 0;
        switch (th.style) {
            case WOOD -> {
                g.fill(x, y, x + w, y + h, col(th.panel, 255 * f));
                int rowH = 18;
                for (int r = 0; r * rowH < h; r++) {
                    int ry = y + r * rowH;
                    int tone = mix(th.panel, rnd(r * 7) > 0.5f ? 0xFFD9A0 : 0x000000, 0.05f + 0.10f * rnd(r * 13));
                    g.fill(x, ry, x + w, Math.min(y + h, ry + rowH - 1), col(tone, 255 * f));
                    g.fill(x, ry, x + w, ry + 1, col(0xFFFFFF, 26 * f));                          // helle Oberkante
                    g.fill(x, ry + rowH - 1, x + w, ry + rowH, col(0x000000, 130 * f));           // dunkle Fuge
                    int off = (int) (rnd(r * 5) * 150);
                    for (int jx = x + off - 150; jx < x + w; jx += 150) {
                        if (jx < x) continue;
                        g.fill(jx, ry, jx + 2, ry + rowH, col(0x000000, 110 * f));
                        g.fill(jx + 4, ry + 4, jx + 6, ry + 6, col(0x2A1808, 200 * f));            // Naegel
                        g.fill(jx + 4, ry + rowH - 7, jx + 6, ry + rowH - 5, col(0x2A1808, 200 * f));
                    }
                    for (int k = 0; k < 3; k++) {                                                  // Maserung
                        int gx = x + (int) (rnd(r * 11 + k) * w), gy = ry + 3 + (int) (rnd(r * 17 + k) * 11);
                        g.fill(gx, gy, Math.min(x + w, gx + 30 + (int) (rnd(r * 19 + k) * 70)), gy + 1, col(0x000000, 38 * f));
                    }
                    if (rnd(r * 29) > 0.72f) {                                                     // Astloch
                        int kx = x + 20 + (int) (rnd(r * 31) * (w - 40)), ky = ry + rowH / 2;
                        g.fill(kx - 5, ky - 3, kx + 5, ky + 3, col(0x000000, 40 * f));
                        g.fill(kx - 3, ky - 2, kx + 3, ky + 2, col(0x000000, 55 * f));
                        g.fill(kx - 1, ky - 1, kx + 1, ky + 1, col(0x000000, 80 * f));
                    }
                }
                g.fillGradient(x, y, x + w, y + 22, col(0x000000, 90 * f), col(0x000000, 0));
                g.fillGradient(x, y + h - 22, x + w, y + h, col(0x000000, 0), col(0x000000, 90 * f));
                shade = 30;
            }
            case WINTER -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                band(g, x, w, y + 40 + (int) (Math.sin(t * 0.5) * 14), 34, 0x5CFFC8, 46 * f);      // Polarlicht
                band(g, x, w, y + 62 + (int) (Math.sin(t * 0.4 + 2) * 12), 26, 0x7AA8FF, 38 * f);
                drift(g, x, y, w, h / 2, 40, 900, 0xFFFFFF, 160, 0f, 0f, t, false, 1, f);            // Sterne
                silhouette(g, x, y, w, h, (int) (h * 0.70), 70, 0.011, 1.0, 0x0F2238, 255 * f, true, true);
                silhouette(g, x, y, w, h, (int) (h * 0.80), 56, 0.017, 0.2, 0x1B3A5C, 255 * f, true, true);
                g.fillGradient(x, y + (int) (h * 0.9), x + w, y + h, col(0xDDF0FF, 0), col(0xDDF0FF, 130 * f));
                drift(g, x, y, w, h, 70, 10, 0xFFFFFF, 230, 9f, 9f, t, false, 2, f);
                drift(g, x, y, w, h, 45, 400, 0xDDEEFF, 150, 5f, 5f, t, false, 1, f);
                shade = 28;
            }
            case SUMMER -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                int sx = x + w - 70, sy = y + 66;
                for (int i = 4; i >= 1; i--) disc(g, sx, sy, 24 + i * 12, 0xFFF3B0, (10 + (4 - i) * 6) * f);
                disc(g, sx, sy, 24, 0xFFF6C8, 255 * f);
                for (int i = 0; i < 3; i++) {
                    float cx = ((t * (5 + i * 3) + i * 170) % (w + 160)) - 80;
                    cloud(g, x + (int) cx, y + 38 + i * 46, 36 - i * 6, 200 * f);
                }
                int sea = y + (int) (h * 0.76);
                g.fillGradient(x, sea, x + w, y + h, col(0x2AA3D8, 255 * f), col(0x0B4F82, 255 * f));
                for (int row = 0; row < 7; row++) {
                    for (int cx = 0; cx < w; cx += 8) {
                        int yy = sea + 8 + row * 9 + (int) Math.round(Math.sin(t * 1.5 + cx * 0.06 + row) * 2);
                        if (yy + 2 < y + h) g.fill(x + cx, yy, x + cx + 6, yy + 2, col(0xFFFFFF, (50 - row * 5) * f));
                    }
                }
                shade = 22;
            }
            case WATER -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                for (int k = 0; k < 6; k++) {                                                       // Lichtstrahlen
                    int x0 = x + (int) (k * w / 5.0 + Math.sin(t * 0.25 + k) * 24);
                    for (int yy = 0; yy < h; yy += 6) {
                        int sh = (int) (yy * 0.35);
                        g.fill(x0 + sh, y + yy, x0 + sh + 16, y + yy + 6, col(0xBFEFFF, 11 * f * (1 - yy / (float) h)));
                    }
                }
                for (int row = 0; row * 18 < h; row++) {
                    for (int cx = 0; cx < w; cx += 8) {
                        int off = (int) Math.round(Math.sin(t * 1.3 + cx * 0.05 + row * 0.9) * 3);
                        int yy = y + row * 18 + 9 + off;
                        if (yy + 2 <= y + h) g.fill(x + cx, yy, x + cx + 8, yy + 2, col(0xBFEFFF, (16 + row % 3 * 5) * f));
                    }
                }
                for (int i = 0; i < 4; i++) {                                                       // Fische
                    float dir = i % 2 == 0 ? 1 : -1;
                    float fx = ((t * (14 + i * 6) * dir + i * 130) % (w + 80) + w + 80) % (w + 80) - 40;
                    int fy = y + 60 + i * 70 + (int) (Math.sin(t + i) * 6);
                    int fxi = x + (int) fx;
                    int body = i % 2 == 0 ? 0xFFB347 : 0x7FDBFF;
                    g.fill(fxi, fy, fxi + 12, fy + 5, col(body, 210 * f));
                    g.fill(fxi + (dir > 0 ? -4 : 12), fy - 1, fxi + (dir > 0 ? 0 : 16), fy + 6, col(body, 170 * f));
                    g.fill(fxi + (dir > 0 ? 9 : 2), fy + 1, fxi + (dir > 0 ? 11 : 4), fy + 2, col(0x000000, 220 * f));
                }
                drift(g, x, y, w, h, 30, 70, 0xD8F6FF, 120, 6f, 6f, t, true, 2, f);
                shade = 30;
            }
            case SUNSET -> {
                int hor = y + (int) (h * 0.66);
                g.fillGradient(x, y, x + w, hor, col(th.c1, 255 * f), col(th.c2, 255 * f));
                g.fillGradient(x, hor - 70, x + w, y + h, col(0xFF6A3C, 0), col(0xFFB347, 255 * f));
                drift(g, x, y, w, (hor - y) / 2, 40, 300, 0xFFFFFF, 120, 0f, 0f, t, false, 1, f);
                for (int i = 4; i >= 1; i--) disc(g, x + w / 2, hor, 28 + i * 14, 0xFFD27A, (8 + (4 - i) * 6) * f);
                disc(g, x + w / 2, hor, 34, 0xFFE9A8, 255 * f);
                silhouette(g, x, y, w, h, hor + 18, 34, 0.012, 0.5, 0x2A0F30, 255 * f, false, false);
                silhouette(g, x, y, w, h, hor + 46, 40, 0.017, 2.0, 0x160820, 255 * f, false, false);
                shade = 25;
            }
            case DESERT -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                disc(g, x + w - 80, y + 70, 30, 0xFFFFFF, 220 * f);
                for (int i = 3; i >= 1; i--) disc(g, x + w - 80, y + 70, 30 + i * 10, 0xFFFFFF, 14 * f);
                silhouette(g, x, y, w, h, (int) (h * 0.62), 40, 0.012, 0.0 + t * 0.02, 0xE3B25A, 255 * f, false, false);
                silhouette(g, x, y, w, h, (int) (h * 0.74), 46, 0.016, 2.0, 0xC48A33, 255 * f, false, false);
                silhouette(g, x, y, w, h, (int) (h * 0.88), 36, 0.021, 4.0, 0x9C6422, 255 * f, false, false);
                drift(g, x, y, w, h, 18, 500, 0xFFF2CF, 110, 0f, 40f, t, false, 1, f);
                shade = 38;
            }
            case NEON -> {
                int hor = y + (int) (h * 0.58);
                g.fillGradient(x, y, x + w, hor, col(th.c1, 255 * f), col(th.c2, 255 * f));
                int cx = x + w / 2;
                for (int dy = -44; dy <= 0; dy++) {                                                 // Synthwave-Sonne
                    int half = (int) Math.sqrt(44 * 44 - dy * dy);
                    float k = (dy + 44) / 44f;
                    boolean cut = dy > -26 && ((dy + 60) % 9) < 3 + (dy + 26) / 6;
                    if (!cut) g.fill(cx - half, hor + dy, cx + half, hor + dy + 1, col(mix(0xFFE45E, 0xFF2E93, k), 255 * f));
                }
                g.fill(x, hor, x + w, y + h, col(0x12002A, 255 * f));
                float flow = (t * 0.5f) % 1f;
                for (int k = 0; k < 12; k++) {                                                      // Boden-Raster
                    float d = (k + flow) / 12f;
                    int yy = hor + (int) (d * d * (y + h - hor));
                    g.fill(x, yy, x + w, yy + 1, col(th.accent, (30 + 120 * d) * f));
                }
                for (int i = -9; i <= 9; i++) {
                    for (int yy = hor; yy < y + h; yy += 3) {
                        int xx = cx + (int) (i * (yy - hor) * 0.55f);
                        if (xx >= x && xx < x + w) g.fill(xx, yy, xx + 1, yy + 3, col(th.accent, 50 * f));
                    }
                }
                g.fillGradient(x, hor - 16, x + w, hor + 2, col(0xFF2E93, 0), col(0xFF2E93, 70 * f));
                shade = 12;
            }
            case PETALS -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                band(g, x, w, y + 90 + (int) (Math.sin(t * 0.3) * 18), 60, 0xFFB7D5, 30 * f);
                band(g, x, w, y + 240 + (int) (Math.sin(t * 0.35 + 1) * 18), 70, 0xFF8FC0, 26 * f);
                for (int i = 0; i < 6; i++) {                                                       // Bokeh
                    int bx = x + (int) (rnd(i * 7) * w), by = y + (int) (rnd(i * 9) * h);
                    disc(g, bx, by, 10 + (int) (rnd(i * 11) * 12), 0xFFD6E8, (10 + 8 * (float) Math.sin(t * 0.6 + i)) * f);
                }
                drift(g, x, y, w, h, 40, 20, 0xFFB7D5, 235, 8f, 16f, t, false, 3, f);
                drift(g, x, y, w, h, 45, 220, 0xFFD6E8, 220, 6f, 12f, t, false, 2, f);
                drift(g, x, y, w, h, 25, 620, 0xFFFFFF, 150, 4f, 8f, t, false, 1, f);
                g.fillGradient(x, y + h - 30, x + w, y + h, col(0xFFD6E8, 0), col(0xFFD6E8, 60 * f));
                shade = 20;
            }
            case EMBERS -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                int top = y + (int) (h * 0.84);
                g.fillGradient(x, top - 60, x + w, top, col(0xFF5A1A, 0), col(0xFF5A1A, 90 * f));
                for (int cx = 0; cx < w; cx += 3) {                                                 // Lava-Fluss
                    int surf = top + (int) (Math.sin(cx * 0.07 + t * 1.2) * 3 + Math.sin(cx * 0.13 - t * 0.8) * 2);
                    g.fill(x + cx, surf, x + cx + 3, surf + 5, col(0xFFC24A, 255 * f));
                    g.fill(x + cx, surf + 5, x + cx + 3, y + h, col(0xD9400E, 255 * f));
                    if (rnd(cx + (int) (t * 0.7)) > 0.8f) g.fill(x + cx, surf + 8, x + cx + 6, surf + 12, col(0x4A0F05, 200 * f));
                }
                drift(g, x, y, w, (int) (h * 0.84), 55, 40, 0xFF7A1A, 240, 10f, 8f, t, true, 2, f);
                drift(g, x, y, w, (int) (h * 0.84), 35, 240, 0xFFD27A, 220, 6f, 5f, t, true, 1, f);
                shade = 18;
            }
            case STARS -> {
                g.fillGradient(x, y, x + w, y + h, col(th.c1, 255 * f), col(th.c2, 255 * f));
                band(g, x, w, y + 110 + (int) (Math.sin(t * 0.2) * 20), 80, 0x7A3CFF, 34 * f);       // Nebel
                band(g, x, w, y + 260 + (int) (Math.sin(t * 0.25 + 2) * 20), 70, 0x2E7BFF, 30 * f);
                for (int i = 0; i < 90; i++) {
                    float tw = 0.5f + 0.5f * (float) Math.sin(t * (0.8f + rnd(i * 3)) * 2f + i);
                    int sx = x + (int) (rnd(i * 5 + 1) * w), sy = y + (int) (rnd(i * 5 + 2) * h);
                    int size = rnd(i * 5 + 3) > 0.92f ? 2 : 1;
                    g.fill(sx, sy, sx + size, sy + size, col(0xFFFFFF, (60 + 195 * tw) * f));
                }
                int px = x + w - 70, py = y + h - 80;                                               // Planet mit Ring
                disc(g, px, py, 28, 0x3A57C8, 255 * f);
                disc(g, px + 7, py - 6, 20, 0x5C7BE8, 200 * f);
                g.fill(px - 44, py - 1, px + 44, py + 2, col(0xC8D0FF, 150 * f));
                disc(g, px - 6, py + 8, 8, 0x2B3F94, 110 * f);
                float sp = (t % 7f) / 1.3f;                                                         // Sternschnuppe
                if (sp < 1f) {
                    for (int s = 0; s < 14; s++) {
                        float q = Math.max(0, sp - s * 0.012f);
                        g.fill(x + (int) (w * 0.15 + q * w * 0.6), y + (int) (30 + q * h * 0.4), x + (int) (w * 0.15 + q * w * 0.6) + 2,
                                y + (int) (30 + q * h * 0.4) + 2, col(0xFFFFFF, (230 - s * 16) * f));
                    }
                }
                shade = 8;
            }
            default -> {                                                                             // PLAIN: Verlauf, Lichtschleier, Punktraster
                g.fillGradient(x, y, x + w, y + h, col(mix(th.panel, 0x000000, 0.35f), 255 * f), col(mix(th.panel, th.accent, 0.12f), 255 * f));
                band(g, x, w, y + (int) (h * 0.25) + (int) (Math.sin(t * 0.35) * 24), 70, th.accent, 30 * f);
                band(g, x, w, y + (int) (h * 0.62) + (int) (Math.sin(t * 0.28 + 2) * 24), 80, th.accent, 22 * f);
                for (int gx = 10; gx < w; gx += 20) {
                    for (int gy = 10; gy < h; gy += 20) g.fill(x + gx, y + gy, x + gx + 1, y + gy + 1, col(th.accent, 22 * f));
                }
            }
        }
        if (shade > 0) g.fill(x, y, x + w, y + h, col(0x000000, shade * f));
        g.disableScissor();
    }
}

package de.fake.client;

/** Farben fuer alle Menues: Name, Hintergrund, Flaeche, Akzent. */
public class Theme {
    public static final Object[][] THEMES = {
            {"Violett", 0x0B0714, 0x1A1230, 0xA855F7},
            {"Ozean", 0x050E18, 0x0F1E30, 0x38BDF8},
            {"Wald", 0x06110A, 0x10211A, 0x4ADE80},
            {"Blut", 0x150608, 0x261014, 0xF43F5E},
            {"Gold", 0x130F08, 0x241C10, 0xFBBF24},
            {"Dunkel", 0x000000, 0x161616, 0xE5E5E5}};

    public static int bg() { return (int) THEMES[Config.data.theme][1]; }
    public static int panel() { return (int) THEMES[Config.data.theme][2]; }
    public static int accent() { return (int) THEMES[Config.data.theme][3]; }
    public static String name() { return (String) THEMES[Config.data.theme][0]; }
}

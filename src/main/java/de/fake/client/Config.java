package de.fake.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Liegt nur lokal in config/fakeclient.json. */
public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fakeclient.json");
    public static Config data = load();

    public boolean enabled = true;
    public String money = "";
    public String gems = "";
    public String stars = "";
    public JsonElement rank;                          // Rang-Praefix inkl. Schriftart
    public List<JsonElement> seenRanks = new ArrayList<>(); // gemerkte Raenge
    public List<JsonElement> captured = new ArrayList<>();
    public JsonElement rankDonut;                     // Donut-Rang (Teil nach dem |)
    public List<JsonElement> seenRanksDonut = new ArrayList<>();
    public String playtime = "";                      // HugoSMP Spielzeit
    public String donutPlaytime = "";
    public String kills = "", deaths = "", clan = "", ping = "", keyall = "";   // HugoSMP-Zeilen
    public String donutKills = "", donutDeaths = "";
    public int lbShow = 0;                            // eigenes Leaderboard: 0 aus, 1 Hugo, 2 Donut
    public JsonElement lbTitle0, lbTitle1;
    public List<JsonElement> lbLines0 = new ArrayList<>(), lbLines1 = new ArrayList<>();
    public int server = 0;                            // zuletzt gewaehlter Server-Tab (0 Hugo, 1 Donut)
    public boolean keyEnabled = false;                // Menue-Taste (J) ist normalerweise aus
    public boolean sound = true;
    public String cmd1 = "spawn", cmd2 = "rtp";       // Schnellbefehle
    public boolean mentionPing = true;
    public boolean clock = true;
    public java.util.Map<String, String> worth = new java.util.HashMap<>();   // Item-Id -> Worth-Text
    public int tab = 0;                               // 0 = HugoSMP, 1 = DonutSMP
    public String donutMoney = "";
    public String donutShards = "";
    public java.util.Map<String, Integer> donutRoles = new java.util.HashMap<>(); // Zeilen-Symbol -> 1 Geld, 2 Shards
    public boolean watermark = true;
    public int theme = 0;
    public int opacity = 0;
    public int[] hotbar = new int[9];                 // 0 = leer, sonst Item-Nummer

    private static Config load() {
        try {
            Config c = GSON.fromJson(Files.readString(FILE), Config.class);
            if (c != null) return c;
        } catch (Exception ignored) {
        }
        return new Config();
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(data));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

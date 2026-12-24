package de.fake.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Dein eigenes Hintergrundbild fuers Menue. Eine Kopie liegt in config/fakeclient_bg.png. */
public class BgImage {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("fakeclient", "background");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fakeclient_bg.png");
    private static boolean loaded, tried;
    private static int w, h;

    public static boolean ensure() {
        if (loaded) return true;
        if (tried || !Files.exists(FILE)) return false;
        tried = true;
        try {
            upload(Files.readAllBytes(FILE));
        } catch (Exception ignored) {
        }
        return loaded;
    }

    /** Liest ein Bild (PNG, JPG, ...) ein und merkt es sich. */
    public static boolean importFile(Path path) {
        try {
            byte[] bytes = Files.readAllBytes(path);
            try {
                upload(bytes);                       // PNG geht direkt
            } catch (Exception notPng) {
                BufferedImage src = javax.imageio.ImageIO.read(path.toFile());
                if (src == null) return false;
                double scale = Math.min(1.0, 1920.0 / Math.max(src.getWidth(), src.getHeight()));
                int nw = Math.max(1, (int) (src.getWidth() * scale)), nh = Math.max(1, (int) (src.getHeight() * scale));
                BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
                var gr = out.createGraphics();
                gr.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                gr.drawImage(src, 0, 0, nw, nh, null);
                gr.dispose();
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                javax.imageio.ImageIO.write(out, "png", png);
                bytes = png.toByteArray();
                upload(bytes);
            }
            Files.write(FILE, bytes);
            tried = true;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void upload(byte[] png) throws Exception {
        NativeImage image = NativeImage.read(png);
        var tm = Minecraft.getInstance().getTextureManager();
        if (loaded) tm.release(ID);
        w = image.getWidth();
        h = image.getHeight();
        tm.register(ID, new DynamicTexture(() -> "fakeclient_background", image));
        loaded = true;
    }

    /** Fuellt die Flaeche aus, Bild wird mittig zugeschnitten (wie "cover"). */
    public static boolean draw(GuiGraphicsExtractor g, int x, int y, int rw, int rh) {
        if (!ensure()) return false;
        double scale = Math.max(rw / (double) w, rh / (double) h);
        int sw = Math.max(1, (int) (rw / scale)), sh = Math.max(1, (int) (rh / scale));
        float u = (w - sw) / 2f, v = (h - sh) / 2f;
        g.blit(RenderPipelines.GUI_TEXTURED, ID, x, y, u, v, rw, rh, sw, sh, w, h);
        return true;
    }
}

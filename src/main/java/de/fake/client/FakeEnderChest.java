package de.fake.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Einzelspieler mit gewaehltem DonutSMP-Tab: Die Endertruhe hat 54 Plaetze wie eine grosse Kiste.
 * Sie ist von der normalen Endertruhe getrennt und liegt in der Weltdatei (fakeclient_enderchest.json).
 */
public class FakeEnderChest {
    private static final int SIZE = 54;
    private static final Map<UUID, SimpleContainer> chests = new HashMap<>();
    private static String lastWritten = "";
    private static int ticks;

    private static boolean enabled(Player player) {
        return player instanceof ServerPlayer && Config.data.enabled && Config.data.server == 1
                && Minecraft.getInstance().getCurrentServer() == null;
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !enabled(player) || player.isSecondaryUseActive()) return InteractionResult.PASS;
            if (!world.getBlockState(hit.getBlockPos()).is(Blocks.ENDER_CHEST)) return InteractionResult.PASS;
            ServerPlayer sp = (ServerPlayer) player;
            SimpleContainer chest = container(sp);
            sp.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.sixRows(id, inv, chest),
                    Component.translatable("container.enderchest")));
            return InteractionResult.SUCCESS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++ticks % 200 == 0) saveAll(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(FakeEnderChest::saveAll);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            chests.clear();
            lastWritten = "";
        });
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("fakeclient_enderchest.json");
    }

    private static SimpleContainer container(ServerPlayer sp) {
        SimpleContainer existing = chests.get(sp.getUUID());
        if (existing != null) return existing;
        SimpleContainer chest = new SimpleContainer(SIZE);
        MinecraftServer server = ((ServerLevel) sp.level()).getServer();
        try {
            Path path = file(server);
            if (Files.exists(path)) {
                JsonObject root = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
                var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
                if (root.has(sp.getUUID().toString())) {
                    for (var el : root.getAsJsonArray(sp.getUUID().toString())) {
                        JsonObject o = el.getAsJsonObject();
                        int slot = o.get("slot").getAsInt();
                        ItemStack stack = ItemStack.CODEC.parse(ops, o.get("item")).result().orElse(ItemStack.EMPTY);
                        if (slot >= 0 && slot < SIZE) chest.setItem(slot, stack);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        chests.put(sp.getUUID(), chest);
        return chest;
    }

    private static void saveAll(MinecraftServer server) {
        if (chests.isEmpty()) return;
        try {
            Path path = file(server);
            JsonObject root = Files.exists(path) ? JsonParser.parseString(Files.readString(path)).getAsJsonObject() : new JsonObject();
            var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            for (var entry : chests.entrySet()) {
                JsonArray arr = new JsonArray();
                for (int i = 0; i < SIZE; i++) {
                    ItemStack stack = entry.getValue().getItem(i);
                    if (stack.isEmpty()) continue;
                    JsonObject o = new JsonObject();
                    o.addProperty("slot", i);
                    var item = ItemStack.CODEC.encodeStart(ops, stack).result();
                    if (item.isEmpty()) continue;
                    o.add("item", item.get());
                    arr.add(o);
                }
                root.add(entry.getKey().toString(), arr);
            }
            String text = new Gson().toJson(root);
            if (!text.equals(lastWritten)) {
                Files.writeString(path, text);
                lastWritten = text;
            }
        } catch (Exception ignored) {
        }
    }
}

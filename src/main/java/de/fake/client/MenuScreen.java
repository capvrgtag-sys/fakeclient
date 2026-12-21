package de.fake.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Consumer;

public class MenuScreen extends Screen {
    public MenuScreen() {
        super(Component.literal("Fake Client"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 155;
        field(x, 40, "Geld", Config.data.money, v -> Config.data.money = v);
        field(x + 105, 40, "Gems", Config.data.gems, v -> Config.data.gems = v);
        field(x + 210, 40, "Stars", Config.data.stars, v -> Config.data.stars = v);

        Component rank = Fakes.rank();
        Component label = Component.literal("Rang: ").append(rank == null ? Component.literal("echt") : rank);
        addRenderableWidget(Button.builder(label, b -> nextRank()).bounds(x, 70, 310, 20).build());

        List<ItemStack> items = Fakes.library();
        for (int i = 0; i < 9; i++) {
            int slot = i;
            int n = Config.data.hotbar[i];
            Component name = n > 0 && n <= items.size() ? items.get(n - 1).getHoverName() : Component.literal("leer");
            addRenderableWidget(Button.builder(Component.literal((i + 1) + ": ").append(name), b -> {
                Config.data.hotbar[slot] = (Config.data.hotbar[slot] + 1) % (items.size() + 1);
                rebuildWidgets();
            }).bounds(x + (i % 3) * 105, 100 + (i / 3) * 24, 100, 20).build());
        }

        addRenderableWidget(Button.builder(Component.literal(Config.data.enabled ? "Fakes: AN" : "Fakes: AUS"), b -> {
            Config.data.enabled = !Config.data.enabled;
            rebuildWidgets();
        }).bounds(x, 180, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> onClose()).bounds(x + 160, 180, 150, 20).build());
    }

    private void field(int x, int y, String hint, String value, Consumer<String> save) {
        EditBox box = new EditBox(font, x, y, 100, 20, Component.literal(hint));
        box.setMaxLength(16);
        box.setHint(Component.literal(hint));
        box.setValue(value);
        box.setResponder(save);
        addRenderableWidget(box);
    }

    private void nextRank() {
        List<Component> ranks = Fakes.allRanks();
        Component current = Fakes.rank();
        int i = -1;
        for (int k = 0; k < ranks.size(); k++) {
            if (current != null && ranks.get(k).getString().equals(current.getString())) i = k;
        }
        Fakes.setRank(i + 1 < ranks.size() ? ranks.get(i + 1) : null);
        rebuildWidgets();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.centeredText(font, title, width / 2, 20, 0xFFFF55FF);
    }

    @Override
    public void onClose() {
        Config.save();
        super.onClose();
    }
}

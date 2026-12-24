package de.fake.client.mixin;

import de.fake.client.Fakes;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Erste-Person-Ansicht: nur das Zeichnen kennt das Fake-Item, das Spiel selbst nicht. */
@Mixin(ItemInHandRenderer.class)
public class HandMixin {
    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack fake$mainHand(LocalPlayer player) {
        ItemStack fake = Fakes.fakeMainHand();
        return fake.isEmpty() ? player.getMainHandItem() : fake;
    }
}

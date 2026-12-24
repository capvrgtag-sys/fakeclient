package de.fake.client.mixin;

import de.fake.client.Fakes;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Erste-Person-Ansicht. Die Klasse hat in 26.3 einen anderen Ort, deshalb mehrere Ziele
 * als Text. Was es nicht gibt, wird ohne Fehler uebersprungen (@Pseudo).
 */
@Pseudo
@Mixin(targets = {
        "net.minecraft.client.renderer.ItemInHandRenderer",
        "net.minecraft.client.renderer.entity.ItemInHandRenderer",
        "net.minecraft.client.renderer.item.ItemInHandRenderer",
        "net.minecraft.client.renderer.state.ItemInHandRenderer"})
public class HandMixin {
    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack fake$mainHand(LocalPlayer player) {
        ItemStack fake = Fakes.fakeMainHand();
        return fake.isEmpty() ? player.getMainHandItem() : fake;
    }
}

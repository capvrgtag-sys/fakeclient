package de.fake.client.mixin;

import de.fake.client.Fakes;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class NameTagMixin {
    @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
    private void fake$nameTag(Entity entity, CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(Fakes.nameTag(entity, cir.getReturnValue()));
    }
}

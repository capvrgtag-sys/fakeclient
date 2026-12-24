package de.fake.client.mixin;

import de.fake.client.Fakes;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(PlayerTabOverlay.class)
public class TabListMixin {
    @Inject(method = "getPlayerInfos", at = @At("RETURN"), cancellable = true)
    private void fake$order(CallbackInfoReturnable<List<PlayerInfo>> cir) {
        cir.setReturnValue(Fakes.reorder(cir.getReturnValue()));
    }
}

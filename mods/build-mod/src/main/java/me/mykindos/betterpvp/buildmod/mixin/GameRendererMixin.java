package me.mykindos.betterpvp.buildmod.mixin;

import me.mykindos.betterpvp.buildmod.ModelScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the player's hand from standing in front of the model that they look at. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void hideHand(CallbackInfo info) {
        if (Minecraft.getInstance().gui.screen() instanceof ModelScreen) {
            info.cancel();
        }
    }
}

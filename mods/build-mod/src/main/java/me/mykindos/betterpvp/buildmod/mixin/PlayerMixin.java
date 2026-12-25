package me.mykindos.betterpvp.buildmod.mixin;

import me.mykindos.betterpvp.buildmod.NoclipMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the player the game's own way of moving through blocks, which it otherwise only gives to spectators. */
@Mixin(Player.class)
abstract class PlayerMixin {

    @Inject(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Player;noPhysics:Z", opcode = Opcodes.PUTFIELD,
            shift = At.Shift.AFTER))
    private void passThroughBlocks(CallbackInfo info) {
        if (NoclipMode.isOn() && (Object) this instanceof LocalPlayer player) {
            player.noPhysics = true;
            // Nothing else changes this without collisions, and nobody flies on the ground
            player.setOnGround(false);
        }
    }

    /** Inside a block there is no room to stand, so the game would make them crawl. */
    @Inject(method = "canPlayerFitWithinBlocksAndEntitiesWhen", at = @At("HEAD"), cancellable = true)
    private void stand(Pose pose, CallbackInfoReturnable<Boolean> info) {
        if (NoclipMode.isOn() && (Object) this instanceof LocalPlayer) {
            info.setReturnValue(true);
        }
    }
}

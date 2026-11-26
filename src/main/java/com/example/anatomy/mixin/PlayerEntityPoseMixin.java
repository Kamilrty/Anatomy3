package com.example.anatomy.mixin;

import com.example.anatomy.AnatomyHooks;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Без обеих ног игрок ползает. */
@Mixin(PlayerEntity.class)
public abstract class PlayerEntityPoseMixin {
    @Inject(method = "updatePose", at = @At("HEAD"), cancellable = true)
    private void anatomy$crawl(CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (!self.isSpectator() && !self.hasVehicle() && AnatomyHooks.isLegless(self)) {
            self.setPose(EntityPose.SWIMMING);
            ci.cancel();
        }
    }
}

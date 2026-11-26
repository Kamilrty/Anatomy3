package com.example.anatomy.mixin;

import com.example.anatomy.client.ClientAnimations;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * После ванильной анимации докручиваем руки/ноги.
 * Работает для игроков, зомби, скелетов и других "двуногих" моделей.
 */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void anatomy$animate(LivingEntity entity, float limbAngle, float limbDistance, float progress,
                                 float headYaw, float headPitch, CallbackInfo ci) {
        ClientAnimations.apply((BipedEntityModel<?>) (Object) this, entity, progress);
    }
}

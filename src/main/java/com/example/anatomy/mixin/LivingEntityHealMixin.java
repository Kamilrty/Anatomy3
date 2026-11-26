package com.example.anatomy.mixin;

import com.example.anatomy.AnatomyMod;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Любое "ванильное" лечение игрока (зелье исцеления и т.п.) идёт в тело:
 * лечит части тела и органы. Естественная регенерация сюда не попадает —
 * ванильное здоровье всегда полное, её считает BodyTicker.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHealMixin {
    @Inject(method = "heal", at = @At("HEAD"))
    private void anatomy$healBody(float amount, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayerEntity player && amount > 0) {
            AnatomyMod.body(player).medicalHeal(amount);
        }
    }
}

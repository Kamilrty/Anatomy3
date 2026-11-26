package com.example.anatomy.mixin;

import com.example.anatomy.client.ClientBody;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Прячет ванильные сердечки (только если сервер прислал данные о теле). */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderHealthBar", at = @At("HEAD"), cancellable = true)
    private void anatomy$hideHearts(CallbackInfo ci) {
        if (ClientBody.received) ci.cancel();
    }
}

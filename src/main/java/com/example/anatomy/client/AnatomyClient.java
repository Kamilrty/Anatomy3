package com.example.anatomy.client;

import com.example.anatomy.AnatomyHooks;
import com.example.anatomy.net.AnimPayload;
import com.example.anatomy.net.BodySyncPayload;
import com.example.anatomy.net.LimbPayload;
import com.example.anatomy.net.CombatActionPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public class AnatomyClient implements ClientModInitializer {
    private static KeyBinding kickKey;
    private static KeyBinding offhandKey;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(BodySyncPayload.ID,
                (payload, context) -> context.client().execute(() -> ClientBody.update(payload)));
        HudRenderCallback.EVENT.register(BodyHud::render);
        ClientPlayNetworking.registerGlobalReceiver(AnimPayload.ID,
                (payload, context) -> context.client().execute(() -> ClientAnimations.onAnim(payload)));
        ClientPlayNetworking.registerGlobalReceiver(LimbPayload.ID,
                (payload, context) -> context.client().execute(() -> ClientAnimations.onLimbs(payload)));
        AnatomyHooks.clientLegless = ClientAnimations::isLegless;
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientBody.received = false;
            ClientAnimations.clear();
        });

        // клавиши можно переназначить: Настройки → Управление → Anatomy
        kickKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.anatomy.kick", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.anatomy"));
        offhandKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.anatomy.offhand", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.anatomy"));

        ClientTickEvents.END_CLIENT_TICK.register(AnatomyClient::onTick);
    }

    private static void onTick(MinecraftClient mc) {
        while (kickKey.wasPressed()) {
            Entity target = target(mc);
            if (target != null) send(CombatActionPayload.KICK, target);
        }
        while (offhandKey.wasPressed()) {
            if (mc.player == null) continue;
            mc.player.swingHand(Hand.OFF_HAND); // мгновенная анимация у себя
            Entity target = target(mc);
            if (target == null) continue;
            boolean grab = mc.player.isSneaking() && mc.player.getOffHandStack().isEmpty() && target instanceof PlayerEntity;
            send(grab ? CombatActionPayload.GRAB : CombatActionPayload.OFFHAND, target);
        }
    }

    private static Entity target(MinecraftClient mc) {
        if (mc.player == null || mc.currentScreen != null) return null;
        return mc.crosshairTarget instanceof EntityHitResult hit ? hit.getEntity() : null;
    }

    private static void send(byte action, Entity target) {
        if (ClientPlayNetworking.canSend(CombatActionPayload.ID)) {
            ClientPlayNetworking.send(new CombatActionPayload(action, target.getId()));
        }
    }
}

package com.example.anatomy;

import com.example.anatomy.net.AnimPayload;
import com.example.anatomy.net.LimbPayload;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Рассылает анимации и состояние конечностей всем, кто видит сущность. */
public final class Animations {
    private static final Map<UUID, Byte> LAST_LIMBS = new HashMap<>();

    private Animations() {}

    public static void play(Entity e, byte type, int extra, int duration) {
        broadcast(e, new AnimPayload(e.getId(), type, (byte) extra, (short) duration));
    }

    static byte limbFlags(Body b) {
        int f = 0;
        if (b.isDestroyed(BodyPart.RIGHT_ARM)) f |= LimbPayload.RIGHT_ARM;
        if (b.isDestroyed(BodyPart.LEFT_ARM)) f |= LimbPayload.LEFT_ARM;
        if (b.isDestroyed(BodyPart.RIGHT_LEG)) f |= LimbPayload.RIGHT_LEG;
        if (b.isDestroyed(BodyPart.LEFT_LEG)) f |= LimbPayload.LEFT_LEG;
        return (byte) f;
    }

    /** Каждый тик: если конечности изменились — разослать. */
    static void updateLimbs(ServerPlayerEntity p, Body b) {
        byte flags = limbFlags(b);
        Byte last = LAST_LIMBS.put(p.getUuid(), flags);
        if (last == null || last != flags) broadcast(p, new LimbPayload(p.getId(), flags));
    }

    /** Новый игрок увидел этого — отправить ему состояние конечностей. */
    static void onStartTracking(Entity tracked, ServerPlayerEntity viewer) {
        if (tracked instanceof ServerPlayerEntity p && ServerPlayNetworking.canSend(viewer, LimbPayload.ID)) {
            ServerPlayNetworking.send(viewer, new LimbPayload(p.getId(), limbFlags(AnatomyMod.body(p))));
        }
    }

    private static void broadcast(Entity e, CustomPayload payload) {
        for (ServerPlayerEntity viewer : PlayerLookup.tracking(e)) {
            if (ServerPlayNetworking.canSend(viewer, payload.getId())) ServerPlayNetworking.send(viewer, payload);
        }
        if (e instanceof ServerPlayerEntity self && ServerPlayNetworking.canSend(self, payload.getId())) {
            ServerPlayNetworking.send(self, payload);
        }
    }
}

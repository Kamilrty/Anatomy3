package com.example.anatomy.net;

import com.example.anatomy.AnatomyMod;
import com.example.anatomy.Body;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер → клиент: состояние тела для отрисовки HUD. */
public record BodySyncPayload(float[] parts, float[] organs, boolean[] missing, boolean[] bleeding, boolean[] sutured)
        implements CustomPayload {

    public static final CustomPayload.Id<BodySyncPayload> ID = new CustomPayload.Id<>(Identifier.of(AnatomyMod.MOD_ID, "body_sync"));
    public static final PacketCodec<PacketByteBuf, BodySyncPayload> CODEC = PacketCodec.of(BodySyncPayload::write, BodySyncPayload::read);

    public static BodySyncPayload of(Body b) {
        return new BodySyncPayload(b.part.clone(), b.organ.clone(), b.missing.clone(), b.bleeding.clone(), b.sutured.clone());
    }

    private void write(PacketByteBuf buf) {
        writeFloats(buf, parts);
        writeFloats(buf, organs);
        writeBools(buf, missing);
        writeBools(buf, bleeding);
        writeBools(buf, sutured);
    }

    private static BodySyncPayload read(PacketByteBuf buf) {
        return new BodySyncPayload(readFloats(buf), readFloats(buf), readBools(buf), readBools(buf), readBools(buf));
    }

    private static void writeFloats(PacketByteBuf buf, float[] a) {
        buf.writeVarInt(a.length);
        for (float v : a) buf.writeFloat(v);
    }

    private static float[] readFloats(PacketByteBuf buf) {
        float[] a = new float[buf.readVarInt()];
        for (int i = 0; i < a.length; i++) a[i] = buf.readFloat();
        return a;
    }

    private static void writeBools(PacketByteBuf buf, boolean[] a) {
        buf.writeVarInt(a.length);
        for (boolean v : a) buf.writeBoolean(v);
    }

    private static boolean[] readBools(PacketByteBuf buf) {
        boolean[] a = new boolean[buf.readVarInt()];
        for (int i = 0; i < a.length; i++) a[i] = buf.readBoolean();
        return a;
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

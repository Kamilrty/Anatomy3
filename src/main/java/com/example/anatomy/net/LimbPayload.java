package com.example.anatomy.net;

import com.example.anatomy.AnatomyMod;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Сервер → клиенты: какие конечности игрока уничтожены (для хромоты и т.п.).
 * Биты: 1 правая рука, 2 левая рука, 4 правая нога, 8 левая нога.
 */
public record LimbPayload(int entityId, byte flags) implements CustomPayload {
    public static final int RIGHT_ARM = 1, LEFT_ARM = 2, RIGHT_LEG = 4, LEFT_LEG = 8;

    public static final CustomPayload.Id<LimbPayload> ID = new CustomPayload.Id<>(Identifier.of(AnatomyMod.MOD_ID, "limbs"));
    public static final PacketCodec<PacketByteBuf, LimbPayload> CODEC = PacketCodec.of(
            (p, buf) -> { buf.writeVarInt(p.entityId); buf.writeByte(p.flags); },
            buf -> new LimbPayload(buf.readVarInt(), buf.readByte()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

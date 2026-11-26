package com.example.anatomy.net;

import com.example.anatomy.AnatomyMod;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер → клиенты: проиграть анимацию у сущности. */
public record AnimPayload(int entityId, byte type, byte extra, short duration) implements CustomPayload {
    public static final byte KICK = 0;      // extra: 0 = правая нога, 1 = левая
    public static final byte GRAB = 1;      // вторая рука вытянута вперёд
    public static final byte RIP_HOLD = 2;  // обе руки у груди цели
    public static final byte RIP_PULL = 3;  // рывок на себя

    public static final CustomPayload.Id<AnimPayload> ID = new CustomPayload.Id<>(Identifier.of(AnatomyMod.MOD_ID, "anim"));
    public static final PacketCodec<PacketByteBuf, AnimPayload> CODEC = PacketCodec.of(
            (p, buf) -> { buf.writeVarInt(p.entityId); buf.writeByte(p.type); buf.writeByte(p.extra); buf.writeShort(p.duration); },
            buf -> new AnimPayload(buf.readVarInt(), buf.readByte(), buf.readByte(), buf.readShort()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

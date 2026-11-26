package com.example.anatomy.net;

import com.example.anatomy.AnatomyMod;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клиент → сервер: пинок / удар второй рукой / захват по сущности entityId. */
public record CombatActionPayload(byte action, int entityId) implements CustomPayload {
    public static final byte KICK = 0;
    public static final byte OFFHAND = 1;
    public static final byte GRAB = 2;

    public static final CustomPayload.Id<CombatActionPayload> ID = new CustomPayload.Id<>(Identifier.of(AnatomyMod.MOD_ID, "combat_action"));
    public static final PacketCodec<PacketByteBuf, CombatActionPayload> CODEC = PacketCodec.of(
            (p, buf) -> { buf.writeByte(p.action); buf.writeVarInt(p.entityId); },
            buf -> new CombatActionPayload(buf.readByte(), buf.readVarInt()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

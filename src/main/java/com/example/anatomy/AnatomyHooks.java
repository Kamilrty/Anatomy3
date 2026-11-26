package com.example.anatomy;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.function.Predicate;

/** Мостик между общим кодом и клиентом (чтобы сервер не трогал клиентские классы). */
public final class AnatomyHooks {
    /** Устанавливается клиентом: без обеих ног ли этот игрок (по данным с сервера). */
    public static Predicate<PlayerEntity> clientLegless = p -> false;

    private AnatomyHooks() {}

    /** Без обеих ног — игрок ползает (поза "плавания" на суше). */
    public static boolean isLegless(PlayerEntity p) {
        if (p instanceof ServerPlayerEntity sp) {
            if (!sp.isAlive() || !AnatomyMod.isVulnerable(sp)) return false;
            Body b = AnatomyMod.body(sp);
            return b.isDestroyed(BodyPart.LEFT_LEG) && b.isDestroyed(BodyPart.RIGHT_LEG);
        }
        return p.getWorld().isClient && clientLegless.test(p);
    }
}

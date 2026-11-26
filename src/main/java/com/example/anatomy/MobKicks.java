package com.example.anatomy;

import com.example.anatomy.net.AnimPayload;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.mob.ZombifiedPiglinEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Мобы тоже пинаются:
 *  - зомби иногда вместо удара сбивает с ног (отброс + замедление);
 *  - скелет отпинывает игрока, который подошёл вплотную.
 */
final class MobKicks {
    private static final Map<AbstractSkeletonEntity, Long> SKELETON_READY = new WeakHashMap<>();

    private MobKicks() {}

    /** Вызывается после того, как игрок получил урон. */
    static void onPlayerHit(ServerPlayerEntity p, DamageSource s) {
        Entity attacker = s.getAttacker();
        if (!(attacker instanceof ZombieEntity) || attacker instanceof ZombifiedPiglinEntity) return;
        if (s.getSource() != attacker || p.getRandom().nextFloat() >= Config.ZOMBIE_KICK_CHANCE) return;

        Animations.play(attacker, AnimPayload.KICK, p.getRandom().nextInt(2), 8);
        p.takeKnockback(0.9, attacker.getX() - p.getX(), attacker.getZ() - p.getZ());
        p.velocityModified = true;
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 2, false, false));
        BodyPart leg = p.getRandom().nextBoolean() ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        AnatomyMod.body(p).damagePart(leg, 1f, false, false, p.getRandom());
        p.getWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, SoundCategory.HOSTILE, 1f, 0.7f);
        p.sendMessage(Text.literal("Зомби сбил тебя с ног!").formatted(Formatting.RED), true);
    }

    static void tick(ServerWorld world) {
        long now = world.getTime();
        double r = Config.SKELETON_KICK_RANGE;
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (!p.isAlive() || !AnatomyMod.isVulnerable(p)) continue;
            for (AbstractSkeletonEntity sk : world.getEntitiesByClass(AbstractSkeletonEntity.class,
                    p.getBoundingBox().expand(r), s -> s.isAlive() && s.getTarget() == p && s.squaredDistanceTo(p) <= r * r)) {
                Long ready = SKELETON_READY.get(sk);
                if (ready != null && now < ready) continue;
                SKELETON_READY.put(sk, now + Config.SKELETON_KICK_COOLDOWN);

                DamageRouter.kickHit = true;
                try {
                    p.damage(world.getDamageSources().mobAttack(sk), 1f);
                } finally {
                    DamageRouter.kickHit = false;
                }
                p.takeKnockback(1.1, sk.getX() - p.getX(), sk.getZ() - p.getZ());
                p.velocityModified = true;
                Animations.play(sk, AnimPayload.KICK, 0, 8);
                world.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, SoundCategory.HOSTILE, 1f, 1.2f);
            }
        }
    }
}

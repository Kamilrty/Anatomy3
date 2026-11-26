package com.example.anatomy;

import com.example.anatomy.net.AnimPayload;
import com.example.anatomy.net.CombatActionPayload;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Боёвка: пинок ногой, удар второй рукой, захват второй рукой.
 * Всё зависит от состояния тела: без ног не пнёшь, без руки не ударишь.
 */
final class Combat {
    private record Grab(UUID grabber, long until) {}

    private static final Map<UUID, Long> KICK_READY = new HashMap<>();
    private static final Map<UUID, Long> OFFHAND_READY = new HashMap<>();
    /** жертва → кто её держит */
    private static final Map<UUID, Grab> GRABS = new HashMap<>();

    private Combat() {}

    static void handle(ServerPlayerEntity p, CombatActionPayload payload) {
        if (!p.isAlive() || p.isSpectator()) return;
        Entity e = p.getServerWorld().getEntityById(payload.entityId());
        if (!(e instanceof LivingEntity target) || !target.isAlive() || target == p) return;
        double reach = p.getEntityInteractionRange() + 1.0;
        if (p.squaredDistanceTo(target) > reach * reach) return; // защита от читов

        long now = p.getServer().getTicks();
        switch (payload.action()) {
            case CombatActionPayload.KICK -> kick(p, target, now);
            case CombatActionPayload.OFFHAND -> offhand(p, target, now);
            case CombatActionPayload.GRAB -> grab(p, target, now);
            default -> {}
        }
    }

    // ------------------------------------------------------------ пинок

    private static void kick(ServerPlayerEntity p, LivingEntity target, long now) {
        if (!ready(KICK_READY, p, now)) return;
        Body b = AnatomyMod.body(p);
        BodyPart leg = b.ratio(BodyPart.LEFT_LEG) >= b.ratio(BodyPart.RIGHT_LEG) ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        if (b.isDestroyed(leg)) {
            info(p, "Нечем пинать — ноги уничтожены.");
            return;
        }
        boolean hurt = b.isRedZone(leg);
        float factor = hurt ? 0.5f : 1f;
        KICK_READY.put(p.getUuid(), now + Config.KICK_COOLDOWN);
        Animations.play(p, AnimPayload.KICK, leg == BodyPart.LEFT_LEG ? 1 : 0, 8);

        // пинок сбивает блок щитом
        if (target instanceof PlayerEntity tp && tp.isBlocking()) tp.disableShield();

        target.timeUntilRegen = 0;
        DamageRouter.kickHit = true;
        try {
            target.damage(p.getDamageSources().playerAttack(p), Config.KICK_DAMAGE * factor);
        } finally {
            DamageRouter.kickHit = false;
        }
        target.takeKnockback(Config.KICK_KNOCKBACK * factor, p.getX() - target.getX(), p.getZ() - target.getZ());
        target.velocityModified = true;

        p.getWorld().playSound(null, target.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, SoundCategory.PLAYERS, 1f, 0.8f);
        p.addExhaustion(0.3f);

        // пинать раненой ногой больно
        if (hurt && AnatomyMod.isVulnerable(p)) {
            b.damagePart(leg, 1f, false, false, p.getRandom());
            info(p, "Пинок отдался болью в ноге!");
        }
    }

    // ------------------------------------------------------------ вторая рука

    private static BodyPart offArm(ServerPlayerEntity p) {
        return p.getMainArm() == Arm.RIGHT ? BodyPart.LEFT_ARM : BodyPart.RIGHT_ARM;
    }

    private static void offhand(ServerPlayerEntity p, LivingEntity target, long now) {
        if (!ready(OFFHAND_READY, p, now)) return;
        Body b = AnatomyMod.body(p);
        BodyPart arm = offArm(p);
        if (b.isDestroyed(arm)) {
            info(p, "Вторая рука не слушается.");
            return;
        }
        ItemStack off = p.getOffHandStack();
        float damage = (1f + bonus(off, true)) * Config.OFFHAND_DAMAGE_FACTOR * (b.isRedZone(arm) ? 0.6f : 1f);
        OFFHAND_READY.put(p.getUuid(), now + cooldown(off));

        p.swingHand(Hand.OFF_HAND, true);
        target.timeUntilRegen = 0; // позволяет чередовать удары двумя руками
        if (target.damage(p.getDamageSources().playerAttack(p), damage)) {
            target.takeKnockback(0.25, p.getX() - target.getX(), p.getZ() - target.getZ());
            target.velocityModified = true;
            if (!off.isEmpty() && off.isDamageable()) off.damage(1, p, EquipmentSlot.OFFHAND);
            p.getWorld().playSound(null, target.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.PLAYERS, 1f, 1.1f);
        }
        p.addExhaustion(0.1f);
    }

    /** Сумма бонуса урона (damage=true) или скорости атаки (damage=false) у предмета. */
    private static float bonus(ItemStack stack, boolean damage) {
        if (stack.isEmpty()) return 0f;
        AttributeModifiersComponent c = stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        float sum = 0;
        for (AttributeModifiersComponent.Entry en : c.modifiers()) {
            boolean match = damage
                    ? en.attribute().equals(EntityAttributes.GENERIC_ATTACK_DAMAGE)
                    : en.attribute().equals(EntityAttributes.GENERIC_ATTACK_SPEED);
            if (match && en.modifier().operation() == EntityAttributeModifier.Operation.ADD_VALUE) {
                sum += (float) en.modifier().value();
            }
        }
        return sum;
    }

    /** Перезарядка второй руки — по скорости атаки оружия в ней. */
    private static int cooldown(ItemStack stack) {
        float speed = 4.0f + bonus(stack, false);
        if (speed <= 0.1f) speed = 0.1f;
        return Math.max(Config.OFFHAND_MIN_COOLDOWN, Math.round(20f / speed));
    }

    // ------------------------------------------------------------ захват

    private static void grab(ServerPlayerEntity p, LivingEntity target, long now) {
        if (!(target instanceof ServerPlayerEntity victim) || !p.getOffHandStack().isEmpty()) {
            offhand(p, target, now); // не игрок или рука занята — обычный удар
            return;
        }
        if (!ready(OFFHAND_READY, p, now)) return;
        if (AnatomyMod.body(p).isDestroyed(offArm(p))) {
            info(p, "Вторая рука не слушается.");
            return;
        }
        OFFHAND_READY.put(p.getUuid(), now + Config.GRAB_COOLDOWN);
        p.swingHand(Hand.OFF_HAND, true);
        victim.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, Config.GRAB_TICKS, 3, false, false));
        Animations.play(p, AnimPayload.GRAB, 0, Config.GRAB_TICKS);
        GRABS.put(victim.getUuid(), new Grab(p.getUuid(), now + Config.GRAB_TICKS));
        info(p, "Ты схватил " + victim.getName().getString() + "!");
        victim.sendMessage(Text.literal(p.getName().getString() + " схватил тебя!").formatted(Formatting.RED), true);
    }

    /** Держит ли grabber жертву прямо сейчас. */
    static boolean holds(ServerPlayerEntity grabber, ServerPlayerEntity victim) {
        Grab g = GRABS.get(victim.getUuid());
        return g != null && g.grabber().equals(grabber.getUuid()) && grabber.getServer().getTicks() < g.until();
    }

    // ------------------------------------------------------------ утилиты

    private static boolean ready(Map<UUID, Long> map, ServerPlayerEntity p, long now) {
        Long r = map.get(p.getUuid());
        return r == null || now >= r;
    }

    private static void info(ServerPlayerEntity p, String msg) {
        p.sendMessage(Text.literal(msg).formatted(Formatting.GRAY), true);
    }
}

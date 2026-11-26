package com.example.anatomy;

import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.mob.Monster;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.random.Random;

import java.util.List;

/** Решает, куда попал урон: в какую часть тела и какие органы. */
final class DamageRouter {
    /** true во время пинка — урон идёт в ноги или туловище, но не в голову. */
    static boolean kickHit = false;

    private DamageRouter() {}

    static void route(ServerPlayerEntity p, DamageSource s, float amount) {
        Body b = AnatomyMod.body(p);
        Random r = p.getRandom();

        if (s.isIn(DamageTypeTags.IS_FALL)) {                 // падение — по ногам
            b.damagePart(BodyPart.LEFT_LEG, amount / 2, false, false, r);
            b.damagePart(BodyPart.RIGHT_LEG, amount / 2, false, false, r);
            return;
        }
        if (s.isIn(DamageTypeTags.IS_EXPLOSION)) {            // взрыв — по всему телу
            b.spread(amount, true, r);
            BodyPart hit = BodyPart.VALUES[r.nextInt(BodyPart.VALUES.length)];
            if (r.nextFloat() < Config.BLEED_CHANCE) b.bleeding[hit.ordinal()] = true;
            return;
        }
        if (s.isIn(DamageTypeTags.IS_DROWNING)) {             // утопление — лёгкие
            b.damageOrgan(r.nextBoolean() ? Organ.LEFT_LUNG : Organ.RIGHT_LUNG, amount);
            b.damagePart(BodyPart.TORSO, amount * 0.5f, false, false, r);
            return;
        }
        if (s.isOf(DamageTypes.STARVE)) {                     // голод — желудок
            b.damageOrgan(Organ.STOMACH, amount);
            b.damagePart(BodyPart.TORSO, amount * 0.5f, false, false, r);
            return;
        }
        if (s.isOf(DamageTypes.MAGIC) || s.isOf(DamageTypes.INDIRECT_MAGIC) || s.isOf(DamageTypes.WITHER)) {
            float a = amount * liverMultiplier(b);            // яд/иссушение — сильнее при больной печени
            b.spread(a, false, r);
            b.damageOrgan(Organ.LIVER, a * 0.3f);
            return;
        }
        if (s.isIn(DamageTypeTags.IS_FIRE) || s.isIn(DamageTypeTags.IS_FREEZING) || s.isIn(DamageTypeTags.IS_LIGHTNING)) {
            b.spread(amount, false, r);
            return;
        }

        // Физический урон: удар, стрела, кактус...
        BodyPart part = pickPart(p, s, r);
        b.damagePart(part, amount, true, true, r);
        tryMobRip(p, s, b, part, r);
    }

    private static float liverMultiplier(Body b) {
        if (b.missing[Organ.LIVER.ordinal()]) return 2.0f;
        float ratio = b.organRatio(Organ.LIVER);
        if (ratio <= 0) return 1.75f;
        if (ratio < 0.5f) return 1.4f;
        return 1.0f;
    }

    private static BodyPart pickPart(ServerPlayerEntity p, DamageSource s, Random r) {
        if (kickHit) {
            if (r.nextFloat() < Config.KICK_LEG_CHANCE) return r.nextBoolean() ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
            return BodyPart.TORSO;
        }
        Entity direct = s.getSource();
        if (s.isIn(DamageTypeTags.IS_PROJECTILE) && direct != null) {
            // стрела попадает туда, на какой высоте прилетела
            double rel = (direct.getY() - p.getY()) / p.getHeight();
            if (rel >= 0.75) return BodyPart.HEAD;
            if (rel >= 0.375) {
                int k = r.nextInt(5);
                return k < 3 ? BodyPart.TORSO : (k == 3 ? BodyPart.LEFT_ARM : BodyPart.RIGHT_ARM);
            }
            return r.nextBoolean() ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        }
        // ближний бой: голова 12%, туловище 40%, руки по 14%, ноги по 10%
        int roll = r.nextInt(100);
        if (roll < 12) return BodyPart.HEAD;
        if (roll < 52) return BodyPart.TORSO;
        if (roll < 66) return BodyPart.LEFT_ARM;
        if (roll < 80) return BodyPart.RIGHT_ARM;
        if (roll < 90) return BodyPart.LEFT_LEG;
        return BodyPart.RIGHT_LEG;
    }

    /** Враждебный моб может вырвать орган из части тела в красной зоне. */
    private static void tryMobRip(ServerPlayerEntity p, DamageSource s, Body b, BodyPart part, Random r) {
        Entity attacker = s.getAttacker();
        if (!(attacker instanceof Monster) || s.getSource() != attacker) return;
        if (!b.isRedZone(part) || r.nextFloat() >= Config.MOB_RIP_CHANCE) return;
        List<Organ> organs = b.presentOrgans(part);
        if (organs.isEmpty()) return;

        Organ o = organs.get(r.nextInt(organs.size()));
        b.removeOrgan(o);
        p.dropStack(new ItemStack(ModItems.get(o.kind)));
        p.getWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_SLIME_SQUISH, SoundCategory.HOSTILE, 1.2f, 0.6f);
        p.sendMessage(Text.literal(attacker.getName().getString() + " вырвал тебе " + o.kind.accusative + "! Подбери и вшей обратно.")
                .formatted(Formatting.DARK_RED), false);
    }
}

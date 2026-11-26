package com.example.anatomy;

import com.example.anatomy.net.BodySyncPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.HungerManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.MaceItem;
import net.minecraft.item.RangedWeaponItem;
import net.minecraft.item.ToolItem;
import net.minecraft.item.TridentItem;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Каждый тик: кровотечение, заживление, последствия травм, синхронизация. */
final class BodyTicker {
    private static final Identifier ARM_DAMAGE = id("arm_damage");
    private static final Identifier ARM_SPEED = id("arm_speed");
    private static final Identifier ARM_MINING = id("arm_mining");
    private static final Identifier LEG_SPEED = id("leg_speed");
    private static final Identifier LEG_JUMP = id("leg_jump");

    private static final Map<UUID, Integer> LAST_FOOD = new HashMap<>();

    private BodyTicker() {}

    private static Identifier id(String path) {
        return Identifier.of(AnatomyMod.MOD_ID, path);
    }

    static void tick(MinecraftServer server) {
        long now = server.getTicks();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            Body b = AnatomyMod.body(p);

            if (p.isAlive() && AnatomyMod.isVulnerable(p)) {
                // ванильное здоровье всегда полное — сердечки не используются
                if (p.getHealth() < p.getMaxHealth()) p.setHealth(p.getMaxHealth());

                bleeding(p, b, now);
                healing(p, b, now);
                effects(p, b, now);
                limbs(p, b);

                if (b.isDead()) {
                    AnatomyMod.kill(p, AnatomyMod.bleedingSource(p));
                }
            }

            Animations.updateLimbs(p, b);

            if ((b.dirty || now % 40 == 0) && ServerPlayNetworking.canSend(p, BodySyncPayload.ID)) {
                ServerPlayNetworking.send(p, BodySyncPayload.of(b));
                b.dirty = false;
            }
        }
    }

    private static void bleeding(ServerPlayerEntity p, Body b, long now) {
        if (now % Config.BLEED_INTERVAL != 0) return;
        for (BodyPart part : BodyPart.VALUES) {
            if (b.bleeding[part.ordinal()]) {
                b.damagePart(part, Config.BLEED_DAMAGE, false, false, p.getRandom());
            }
        }
    }

    private static void healing(ServerPlayerEntity p, Body b, long now) {
        // швы: глубокая рана медленно заживает до 50%, потом швы больше не нужны
        if (now % Config.SUTURE_REGEN_INTERVAL == 0) {
            for (BodyPart part : BodyPart.VALUES) {
                int i = part.ordinal();
                if (!b.sutured[i]) continue;
                b.part[i] = Math.min(part.maxHp, b.part[i] + 1f);
                if (b.ratio(part) >= Config.DEEP_WOUND) b.sutured[i] = false;
                b.dirty = true;
            }
        }

        // естественное заживление от сытости; больное сердце — вдвое медленнее
        int interval = b.organRatio(Organ.HEART) < 0.5f ? Config.NATURAL_REGEN_INTERVAL * 2 : Config.NATURAL_REGEN_INTERVAL;
        HungerManager hunger = p.getHungerManager();
        if (now % interval == 0 && hunger.getFoodLevel() >= 18) {
            if (b.naturalHeal(1f)) p.addExhaustion(6f);
        }

        // эффект регенерации (зелье, золотое яблоко) — продвинутое лечение органов
        StatusEffectInstance regen = p.getStatusEffect(StatusEffects.REGENERATION);
        if (regen != null) {
            int every = Math.max(1, 50 >> regen.getAmplifier());
            if (now % every == 0) b.medicalHeal(1f);
        }
    }

    private static void effects(ServerPlayerEntity p, Body b, long now) {
        // глаза: оба потеряны — полная слепота (один — затемнение на клиенте)
        boolean leftEye = b.works(Organ.LEFT_EYE), rightEye = b.works(Organ.RIGHT_EYE);
        if (!leftEye && !rightEye && now % 20 == 0) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 60, 0, true, false));
        }

        // лёгкие: под водой воздух уходит быстрее, бег сильнее утомляет
        int lungsBad = (b.works(Organ.LEFT_LUNG) ? 0 : 1) + (b.works(Organ.RIGHT_LUNG) ? 0 : 1);
        if (lungsBad > 0) {
            if (p.isSubmergedInWater() && p.getAir() > -19) p.setAir(Math.max(-19, p.getAir() - lungsBad));
            if (p.isSprinting()) p.addExhaustion(0.05f * lungsBad);
        }

        // желудок: еда восполняет меньше голода
        HungerManager hunger = p.getHungerManager();
        int food = hunger.getFoodLevel();
        Integer last = LAST_FOOD.get(p.getUuid());
        if (last != null && food > last) {
            float factor = stomachFactor(b);
            if (factor < 1f) {
                food = last + Math.round((food - last) * factor);
                hunger.setFoodLevel(food);
            }
        }
        LAST_FOOD.put(p.getUuid(), food);

        // мозг: при сильном повреждении временами мутит
        if (b.organRatio(Organ.BRAIN) < 0.5f && now % 600 == 0 && p.getRandom().nextBoolean()) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 200, 0, true, false));
        }
    }

    private static float stomachFactor(Body b) {
        float r = b.organRatio(Organ.STOMACH);
        if (r <= 0) return 0.25f;   // уничтожен или вырван
        if (r < 0.5f) return 0.6f;
        return 1f;
    }

    private static void limbs(ServerPlayerEntity p, Body b) {
        int armsGone = 0, armsHurt = 0, legsGone = 0, legsHurt = 0;
        for (BodyPart part : BodyPart.VALUES) {
            boolean gone = b.isDestroyed(part);
            boolean hurt = !gone && b.isRedZone(part);
            if (part.isArm()) { if (gone) armsGone++; else if (hurt) armsHurt++; }
            if (part.isLeg()) { if (gone) legsGone++; else if (hurt) legsHurt++; }
        }

        double armPenalty = 0.35 * armsGone + 0.15 * armsHurt;
        Attributes.set(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, ARM_DAMAGE, -armPenalty);
        Attributes.set(p, EntityAttributes.GENERIC_ATTACK_SPEED, ARM_SPEED, -armPenalty);
        Attributes.set(p, EntityAttributes.PLAYER_BLOCK_BREAK_SPEED, ARM_MINING, -(0.4 * armsGone + 0.2 * armsHurt));

        // без обеих рук оружие и инструменты выпадают (зелья, еда, бинты — можно держать)
        if (armsGone == 2) {
            ItemStack main = p.getMainHandStack();
            if (isWeaponOrTool(main.getItem())) {
                p.dropItem(main.copy(), false, true);
                main.setCount(0);
            }
            ItemStack off = p.getOffHandStack();
            if (isWeaponOrTool(off.getItem())) {
                p.dropItem(off.copy(), false, true);
                off.setCount(0);
            }
        }

        // ноги: медленнее и хуже прыжок; без обеих — почти ползком
        double move = legsGone == 2 ? -0.8 : -(0.3 * legsGone + 0.15 * legsHurt);
        double jump = legsGone == 2 ? -1.0 : -(0.3 * legsGone);
        Attributes.set(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, LEG_SPEED, move);
        Attributes.set(p, EntityAttributes.GENERIC_JUMP_STRENGTH, LEG_JUMP, jump);
    }

    private static boolean isWeaponOrTool(Item item) {
        return item instanceof ToolItem || item instanceof RangedWeaponItem
                || item instanceof TridentItem || item instanceof MaceItem;
    }
}

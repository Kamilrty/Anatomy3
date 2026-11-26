package com.example.anatomy;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

/** Состояние тела одного игрока. Хранится на игроке и сохраняется в мир. */
public final class Body {
    public static final Codec<Body> CODEC = NbtCompound.CODEC.xmap(Body::fromNbt, Body::toNbt);

    public final float[] part = new float[BodyPart.VALUES.length];
    public final float[] organ = new float[Organ.VALUES.length];
    public final boolean[] missing = new boolean[Organ.VALUES.length];
    public final boolean[] bleeding = new boolean[BodyPart.VALUES.length];
    public final boolean[] sutured = new boolean[BodyPart.VALUES.length];

    /** Нужно отправить состояние клиенту. */
    public boolean dirty = true;

    public Body() {
        reset();
    }

    public void reset() {
        for (BodyPart p : BodyPart.VALUES) {
            part[p.ordinal()] = p.maxHp;
            bleeding[p.ordinal()] = false;
            sutured[p.ordinal()] = false;
        }
        for (Organ o : Organ.VALUES) {
            organ[o.ordinal()] = o.maxHp;
            missing[o.ordinal()] = false;
        }
        dirty = true;
    }

    // ------------------------------------------------------------ запросы

    public float ratio(BodyPart p) {
        return part[p.ordinal()] / p.maxHp;
    }

    public boolean isRedZone(BodyPart p) {
        return ratio(p) < Config.RED_ZONE;
    }

    public boolean isDestroyed(BodyPart p) {
        return part[p.ordinal()] <= 0;
    }

    /** Орган на месте и не уничтожен. */
    public boolean works(Organ o) {
        return !missing[o.ordinal()] && organ[o.ordinal()] > 0;
    }

    public float organRatio(Organ o) {
        return missing[o.ordinal()] ? 0 : organ[o.ordinal()] / o.maxHp;
    }

    public float totalHp() {
        float t = 0;
        for (float v : part) t += v;
        return t;
    }

    public boolean isDead() {
        return !works(Organ.BRAIN)
                || !works(Organ.HEART)
                || totalHp() < BodyPart.TOTAL_MAX * Config.CRITICAL_TOTAL;
    }

    public boolean anyBleeding() {
        for (boolean b : bleeding) if (b) return true;
        return false;
    }

    /** Органы внутри части тела, которые ещё работают. */
    public List<Organ> workingOrgans(BodyPart p) {
        List<Organ> list = new ArrayList<>();
        for (Organ o : Organ.VALUES) if (o.part == p && works(o)) list.add(o);
        return list;
    }

    /** Органы внутри части тела, которые физически на месте (даже уничтоженные). */
    public List<Organ> presentOrgans(BodyPart p) {
        List<Organ> list = new ArrayList<>();
        for (Organ o : Organ.VALUES) if (o.part == p && !missing[o.ordinal()]) list.add(o);
        return list;
    }

    /** Органы, которые можно вырвать: лежат в частях тела в красной зоне. */
    public List<Organ> rippableOrgans() {
        List<Organ> list = new ArrayList<>();
        for (Organ o : Organ.VALUES) if (!missing[o.ordinal()] && isRedZone(o.part)) list.add(o);
        return list;
    }

    public Organ findMissing(OrganKind kind) {
        for (Organ o : Organ.VALUES) if (o.kind == kind && missing[o.ordinal()]) return o;
        return null;
    }

    // ------------------------------------------------------------ урон

    public void damagePart(BodyPart p, float amount, boolean canBleed, boolean hitOrgans, Random r) {
        if (amount <= 0) return;
        int i = p.ordinal();
        float after = part[i] - amount;
        float overflow = 0;
        if (after < 0) {
            overflow = -after;
            after = 0;
        }
        part[i] = after;

        List<Organ> inside = workingOrgans(p);
        if (!inside.isEmpty()) {
            // чем сильнее разбита часть тела — тем выше шанс задеть орган;
            // если часть уже разрушена, весь лишний урон уходит в органы
            float chance = Config.ORGAN_HIT_BASE + (1f - after / p.maxHp) * Config.ORGAN_HIT_SCALING;
            if (overflow > 0 || (hitOrgans && r.nextFloat() < chance)) {
                Organ o = inside.get(r.nextInt(inside.size()));
                damageOrgan(o, amount * Config.ORGAN_DAMAGE_FACTOR + overflow);
            }
        } else if (overflow > 0 && p != BodyPart.TORSO && p != BodyPart.HEAD) {
            // разрушенная конечность передаёт часть урона в туловище
            damagePart(BodyPart.TORSO, overflow * Config.LIMB_OVERFLOW_TO_TORSO, false, true, r);
        }

        if (canBleed && amount >= Config.BLEED_MIN_DAMAGE && r.nextFloat() < Config.BLEED_CHANCE) {
            bleeding[i] = true;
        }
        dirty = true;
    }

    public void damageOrgan(Organ o, float amount) {
        if (missing[o.ordinal()] || amount <= 0) return;
        organ[o.ordinal()] = Math.max(0, organ[o.ordinal()] - amount);
        dirty = true;
    }

    /** Урон по всему телу (взрыв, огонь, магия) пропорционально размеру частей. */
    public void spread(float amount, boolean hitOrgans, Random r) {
        for (BodyPart p : BodyPart.VALUES) {
            damagePart(p, amount * p.maxHp / BodyPart.TOTAL_MAX, false, hitOrgans, r);
        }
    }

    public void removeOrgan(Organ o) {
        missing[o.ordinal()] = true;
        organ[o.ordinal()] = 0;
        dirty = true;
    }

    // ------------------------------------------------------------ лечение

    /** Зелья, регенерация, золотое яблоко: лечат и части тела, и органы (включая глаза). */
    public void medicalHeal(float amount) {
        healParts(amount, false);
        float organHeal = amount * Config.ORGAN_MEDICAL_HEAL_FACTOR;
        for (Organ o : Organ.VALUES) {
            int i = o.ordinal();
            if (!missing[i] && organ[i] < o.maxHp) {
                organ[i] = Math.min(o.maxHp, organ[i] + organHeal);
                dirty = true;
            }
        }
    }

    /** Естественное заживление: только лёгкие раны (не глубокие и не кровоточащие). */
    public boolean naturalHeal(float amount) {
        BodyPart best = null;
        for (BodyPart p : BodyPart.VALUES) {
            int i = p.ordinal();
            if (bleeding[i] || part[i] >= p.maxHp || ratio(p) < Config.DEEP_WOUND) continue;
            if (best == null || ratio(p) < ratio(best)) best = p;
        }
        if (best == null) return false;
        part[best.ordinal()] = Math.min(best.maxHp, part[best.ordinal()] + amount);
        dirty = true;
        return true;
    }

    /** Распределяет лечение по самым раненым частям тела. */
    private void healParts(float amount, boolean onlyLight) {
        float left = amount;
        while (left > 0.001f) {
            BodyPart worst = null;
            for (BodyPart p : BodyPart.VALUES) {
                if (part[p.ordinal()] >= p.maxHp) continue;
                if (onlyLight && ratio(p) < Config.DEEP_WOUND) continue;
                if (worst == null || ratio(p) < ratio(worst)) worst = p;
            }
            if (worst == null) break;
            int i = worst.ordinal();
            float add = Math.min(Math.min(0.5f, left), worst.maxHp - part[i]);
            part[i] += add;
            left -= add;
            dirty = true;
        }
    }

    // ------------------------------------------------------------ сохранение

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        for (BodyPart p : BodyPart.VALUES) {
            nbt.putFloat("part_" + p.name(), part[p.ordinal()]);
            nbt.putBoolean("bleed_" + p.name(), bleeding[p.ordinal()]);
            nbt.putBoolean("suture_" + p.name(), sutured[p.ordinal()]);
        }
        for (Organ o : Organ.VALUES) {
            nbt.putFloat("organ_" + o.name(), organ[o.ordinal()]);
            nbt.putBoolean("missing_" + o.name(), missing[o.ordinal()]);
        }
        return nbt;
    }

    public static Body fromNbt(NbtCompound nbt) {
        Body b = new Body();
        for (BodyPart p : BodyPart.VALUES) {
            if (nbt.contains("part_" + p.name())) b.part[p.ordinal()] = nbt.getFloat("part_" + p.name());
            b.bleeding[p.ordinal()] = nbt.getBoolean("bleed_" + p.name());
            b.sutured[p.ordinal()] = nbt.getBoolean("suture_" + p.name());
        }
        for (Organ o : Organ.VALUES) {
            if (nbt.contains("organ_" + o.name())) b.organ[o.ordinal()] = nbt.getFloat("organ_" + o.name());
            b.missing[o.ordinal()] = nbt.getBoolean("missing_" + o.name());
        }
        b.dirty = true;
        return b;
    }
}

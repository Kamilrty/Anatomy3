package com.example.anatomy;

/** Все настройки баланса. 20 тиков = 1 секунда. */
public final class Config {
    private Config() {}

    // ---------- смерть ----------
    /** Смерть, если суммарное здоровье частей тела ниже этой доли (0.15 = 15%). */
    public static final float CRITICAL_TOTAL = 0.15f;
    /** "Красная зона" части тела — ниже этой доли здоровья. */
    public static final float RED_ZONE = 0.3f;
    /** Ниже этой доли рана считается глубокой: сама не заживает, нужны швы. */
    public static final float DEEP_WOUND = 0.5f;

    // ---------- урон по органам ----------
    public static final float ORGAN_HIT_BASE = 0.25f;     // шанс задеть орган при целой части тела
    public static final float ORGAN_HIT_SCALING = 0.5f;   // + до 50% по мере разрушения части тела
    public static final float ORGAN_DAMAGE_FACTOR = 0.8f; // доля урона, которая уходит в орган
    public static final float LIMB_OVERFLOW_TO_TORSO = 0.5f;

    // ---------- кровотечение ----------
    public static final float BLEED_MIN_DAMAGE = 3.0f;
    public static final float BLEED_CHANCE = 0.35f;
    public static final int BLEED_INTERVAL = 40;
    public static final float BLEED_DAMAGE = 0.5f;

    // ---------- лечение ----------
    public static final int NATURAL_REGEN_INTERVAL = 80;   // при сытости >= 18
    public static final int SUTURE_REGEN_INTERVAL = 100;
    public static final float ORGAN_MEDICAL_HEAL_FACTOR = 0.5f; // зелья лечат органы на половину от силы
    public static final float TRANSPLANT_HP = 0.3f;        // вшитый орган приживается с 30% здоровья

    // ---------- вырывание ----------
    public static final int RIP_TICKS = 30;                 // 1.5 сек удержания
    public static final float MOB_RIP_CHANCE = 0.15f;
    /** Во сколько раз быстрее вырывание, если держишь цель второй рукой. */
    public static final int GRAB_RIP_SPEEDUP = 2;

    // ---------- пинок ----------
    public static final float KICK_DAMAGE = 2.0f;
    public static final float KICK_KNOCKBACK = 1.4f;
    public static final int KICK_COOLDOWN = 30;          // 1.5 сек
    public static final float KICK_LEG_CHANCE = 0.7f;    // по цели: 70% ноги, 30% туловище

    // ---------- вторая рука ----------
    public static final float OFFHAND_DAMAGE_FACTOR = 0.6f;
    public static final int OFFHAND_MIN_COOLDOWN = 8;

    // ---------- захват ----------
    public static final int GRAB_TICKS = 40;             // 2 сек
    public static final int GRAB_COOLDOWN = 60;

    // ---------- пинки мобов ----------
    public static final float ZOMBIE_KICK_CHANCE = 0.15f;
    public static final double SKELETON_KICK_RANGE = 2.2;
    public static final int SKELETON_KICK_COOLDOWN = 60;
}

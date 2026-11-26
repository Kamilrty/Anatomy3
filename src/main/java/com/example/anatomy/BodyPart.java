package com.example.anatomy;

public enum BodyPart {
    HEAD("Голова", 10),
    TORSO("Туловище", 30),
    LEFT_ARM("Левая рука", 10),
    RIGHT_ARM("Правая рука", 10),
    LEFT_LEG("Левая нога", 12),
    RIGHT_LEG("Правая нога", 12);

    public static final BodyPart[] VALUES = values();
    public static final float TOTAL_MAX;

    static {
        float t = 0;
        for (BodyPart p : VALUES) t += p.maxHp;
        TOTAL_MAX = t;
    }

    public final String title;
    public final float maxHp;

    BodyPart(String title, float maxHp) {
        this.title = title;
        this.maxHp = maxHp;
    }

    public boolean isArm() { return this == LEFT_ARM || this == RIGHT_ARM; }
    public boolean isLeg() { return this == LEFT_LEG || this == RIGHT_LEG; }
}

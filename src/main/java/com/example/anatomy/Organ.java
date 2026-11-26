package com.example.anatomy;

public enum Organ {
    BRAIN(BodyPart.HEAD, OrganKind.BRAIN, "Мозг", 6),
    LEFT_EYE(BodyPart.HEAD, OrganKind.EYE, "Левый глаз", 2),
    RIGHT_EYE(BodyPart.HEAD, OrganKind.EYE, "Правый глаз", 2),
    HEART(BodyPart.TORSO, OrganKind.HEART, "Сердце", 8),
    LEFT_LUNG(BodyPart.TORSO, OrganKind.LUNG, "Левое лёгкое", 6),
    RIGHT_LUNG(BodyPart.TORSO, OrganKind.LUNG, "Правое лёгкое", 6),
    LIVER(BodyPart.TORSO, OrganKind.LIVER, "Печень", 6),
    STOMACH(BodyPart.TORSO, OrganKind.STOMACH, "Желудок", 6);

    public static final Organ[] VALUES = values();

    public final BodyPart part;
    public final OrganKind kind;
    public final String title;
    public final float maxHp;

    Organ(BodyPart part, OrganKind kind, String title, float maxHp) {
        this.part = part;
        this.kind = kind;
        this.title = title;
        this.maxHp = maxHp;
    }
}

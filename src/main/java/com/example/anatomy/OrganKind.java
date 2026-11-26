package com.example.anatomy;

/** Тип органа — одному типу соответствует один предмет (оба глаза = "глаз"). */
public enum OrganKind {
    BRAIN("brain", "мозг"),
    EYE("eye", "глаз"),
    HEART("heart", "сердце"),
    LUNG("lung", "лёгкое"),
    LIVER("liver", "печень"),
    STOMACH("stomach", "желудок");

    public final String id;
    /** Винительный падеж: "вырвал тебе ___". */
    public final String accusative;

    OrganKind(String id, String accusative) {
        this.id = id;
        this.accusative = accusative;
    }
}

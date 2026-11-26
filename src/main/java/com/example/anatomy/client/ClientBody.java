package com.example.anatomy.client;

import com.example.anatomy.BodyPart;
import com.example.anatomy.Organ;
import com.example.anatomy.net.BodySyncPayload;

/** Копия состояния тела на клиенте — для HUD. */
public final class ClientBody {
    public static boolean received = false;
    static float[] parts = new float[BodyPart.VALUES.length];
    static float[] organs = new float[Organ.VALUES.length];
    static boolean[] missing = new boolean[Organ.VALUES.length];
    static boolean[] bleeding = new boolean[BodyPart.VALUES.length];
    static boolean[] sutured = new boolean[BodyPart.VALUES.length];

    private ClientBody() {}

    static void update(BodySyncPayload p) {
        if (p.parts().length != parts.length || p.organs().length != organs.length) return;
        parts = p.parts();
        organs = p.organs();
        missing = p.missing();
        bleeding = p.bleeding();
        sutured = p.sutured();
        received = true;
    }

    static float ratio(BodyPart part) {
        return parts[part.ordinal()] / part.maxHp;
    }

    static float organRatio(Organ o) {
        return missing[o.ordinal()] ? 0 : organs[o.ordinal()] / o.maxHp;
    }

    static boolean works(Organ o) {
        return !missing[o.ordinal()] && organs[o.ordinal()] > 0;
    }
}

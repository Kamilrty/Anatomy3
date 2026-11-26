package com.example.anatomy.client;

import com.example.anatomy.net.AnimPayload;
import com.example.anatomy.net.LimbPayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;

import java.util.HashMap;
import java.util.Map;

/**
 * Клиентские анимации. Углы в радианах; pitch < 0 — конечность вперёд.
 */
public final class ClientAnimations {
    private record Anim(byte type, byte extra, float startAge, int duration) {}

    private static final Map<Integer, Anim> ANIMS = new HashMap<>();
    private static final Map<Integer, Byte> LIMBS = new HashMap<>();

    private ClientAnimations() {}

    static void onAnim(AnimPayload p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        Entity e = mc.world.getEntityById(p.entityId());
        if (e == null) return;
        ANIMS.put(p.entityId(), new Anim(p.type(), p.extra(), e.age, p.duration()));
    }

    static void onLimbs(LimbPayload p) {
        if (p.flags() == 0) LIMBS.remove(p.entityId());
        else LIMBS.put(p.entityId(), p.flags());
    }

    static void clear() {
        ANIMS.clear();
        LIMBS.clear();
    }

    static boolean isLegless(PlayerEntity p) {
        byte f = LIMBS.getOrDefault(p.getId(), (byte) 0);
        return (f & LimbPayload.LEFT_LEG) != 0 && (f & LimbPayload.RIGHT_LEG) != 0;
    }

    public static void apply(BipedEntityModel<?> m, LivingEntity e, float progress) {
        Byte limbs = LIMBS.get(e.getId());
        if (limbs != null) injuries(m, limbs, progress);

        Anim a = ANIMS.get(e.getId());
        if (a == null) return;
        float t = progress - a.startAge();
        if (t < 0 || t > a.duration()) {
            if (t > a.duration() + 40 || t < -40) ANIMS.remove(e.getId());
            return;
        }
        float p = t / a.duration();

        switch (a.type()) {
            case AnimPayload.KICK -> {
                // резкий выброс ноги вперёд и возврат
                float swing = MathHelper.sin(p * MathHelper.PI);
                ModelPart leg = a.extra() == 1 ? m.leftLeg : m.rightLeg;
                ModelPart arm = a.extra() == 1 ? m.rightArm : m.leftArm; // противоположная рука для баланса
                leg.pitch = -1.6f * swing;
                leg.yaw = 0;
                arm.pitch += -0.7f * swing;
                m.body.pitch = 0.15f * swing; // лёгкий отклон корпуса
            }
            case AnimPayload.GRAB -> {
                // вторая рука вытянута и держит
                float k = Math.min(1f, t / 3f);
                boolean leftIsOff = e.getMainArm() == Arm.RIGHT;
                ModelPart arm = leftIsOff ? m.leftArm : m.rightArm;
                arm.pitch = MathHelper.lerp(k, arm.pitch, -1.45f);
                arm.yaw = MathHelper.lerp(k, arm.yaw, leftIsOff ? 0.2f : -0.2f);
                arm.roll = 0;
            }
            case AnimPayload.RIP_HOLD -> {
                // обе руки у груди цели, мелкая дрожь от усилия
                float shake = MathHelper.sin(progress * 2.2f) * 0.06f;
                m.rightArm.pitch = -1.35f + shake;
                m.leftArm.pitch = -1.35f - shake;
                m.rightArm.yaw = -0.3f;
                m.leftArm.yaw = 0.3f;
                m.rightArm.roll = 0;
                m.leftArm.roll = 0;
            }
            case AnimPayload.RIP_PULL -> {
                // рывок на себя: руки резко уходят вниз-назад
                float ease = 1f - (1f - p) * (1f - p);
                float pitch = -1.4f + 1.9f * ease;
                m.rightArm.pitch = pitch;
                m.leftArm.pitch = pitch;
                m.rightArm.yaw = -0.3f * (1f - ease);
                m.leftArm.yaw = 0.3f * (1f - ease);
                m.body.pitch = -0.2f * MathHelper.sin(p * MathHelper.PI);
            }
            default -> {}
        }
    }

    /** Уничтоженные конечности: рука висит плетью, нога волочится. */
    private static void injuries(BipedEntityModel<?> m, byte f, float progress) {
        float sway = MathHelper.sin(progress * 0.08f) * 0.04f;
        if ((f & LimbPayload.RIGHT_ARM) != 0) {
            m.rightArm.pitch = sway;
            m.rightArm.yaw = 0;
            m.rightArm.roll = 0.12f;
        }
        if ((f & LimbPayload.LEFT_ARM) != 0) {
            m.leftArm.pitch = -sway;
            m.leftArm.yaw = 0;
            m.leftArm.roll = -0.12f;
        }
        boolean rl = (f & LimbPayload.RIGHT_LEG) != 0, ll = (f & LimbPayload.LEFT_LEG) != 0;
        if (rl && ll) { // ползёт — ноги тащатся
            m.rightLeg.pitch = 0.05f;
            m.leftLeg.pitch = 0.05f;
        } else if (rl) { // хромает — нога почти не сгибается
            m.rightLeg.pitch = m.rightLeg.pitch * 0.2f + 0.1f;
        } else if (ll) {
            m.leftLeg.pitch = m.leftLeg.pitch * 0.2f + 0.1f;
        }
    }
}

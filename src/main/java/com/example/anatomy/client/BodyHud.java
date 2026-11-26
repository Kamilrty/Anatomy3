package com.example.anatomy.client;

import com.example.anatomy.BodyPart;
import com.example.anatomy.Organ;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import java.util.EnumMap;
import java.util.Map;

/**
 * Фигурка тела в левом нижнем углу вместо сердечек.
 * Пропорции как у игрока: голова 8×8, туловище 8×12, руки/ноги 4×12.
 * Вид спереди: правая рука игрока — слева на экране.
 */
final class BodyHud {
    private static final int S = 2; // 1 пиксель скина = 2 пикселя интерфейса

    private static final Map<BodyPart, int[]> PART = new EnumMap<>(BodyPart.class);
    private static final Map<Organ, int[]> ORGAN = new EnumMap<>(Organ.class);

    static {
        PART.put(BodyPart.HEAD, new int[]{4, 0, 8, 8});
        PART.put(BodyPart.TORSO, new int[]{4, 8, 8, 12});
        PART.put(BodyPart.RIGHT_ARM, new int[]{0, 8, 4, 12});
        PART.put(BodyPart.LEFT_ARM, new int[]{12, 8, 4, 12});
        PART.put(BodyPart.RIGHT_LEG, new int[]{4, 20, 4, 12});
        PART.put(BodyPart.LEFT_LEG, new int[]{8, 20, 4, 12});

        ORGAN.put(Organ.BRAIN, new int[]{5, 1, 6, 3});
        ORGAN.put(Organ.RIGHT_EYE, new int[]{5, 5, 2, 1});
        ORGAN.put(Organ.LEFT_EYE, new int[]{9, 5, 2, 1});
        ORGAN.put(Organ.RIGHT_LUNG, new int[]{5, 9, 2, 5});
        ORGAN.put(Organ.HEART, new int[]{7, 10, 2, 2});
        ORGAN.put(Organ.LEFT_LUNG, new int[]{9, 9, 2, 5});
        ORGAN.put(Organ.LIVER, new int[]{5, 15, 3, 2});
        ORGAN.put(Organ.STOMACH, new int[]{8, 15, 3, 3});
    }

    private BodyHud() {}

    static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!ClientBody.received || mc.player == null || mc.world == null || mc.options.hudHidden) return;
        if (mc.player.isCreative() || mc.player.isSpectator()) return;

        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();

        // один глаз потерян — затемнение 5% экрана с его стороны
        boolean left = ClientBody.works(Organ.LEFT_EYE), right = ClientBody.works(Organ.RIGHT_EYE);
        if (left != right) {
            int strip = Math.max(1, Math.round(w * 0.05f));
            int x0 = left ? w - strip : 0; // потерян правый → справа, левый → слева
            ctx.fill(x0, 0, x0 + strip, h, 0xE0000000);
            int fade = left ? x0 - strip : strip;
            ctx.fill(fade, 0, fade + strip, h, 0x60000000);
        }

        int ox = 6;
        int oy = h - 6 - 32 * S;
        boolean blink = (mc.world.getTime() / 8) % 2 == 0;

        for (BodyPart part : BodyPart.VALUES) {
            int[] r = PART.get(part);
            int x1 = ox + r[0] * S, y1 = oy + r[1] * S, x2 = x1 + r[2] * S, y2 = y1 + r[3] * S;
            ctx.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xAA000000);
            ctx.fill(x1, y1, x2, y2, color(ClientBody.ratio(part), 0xB0));
        }

        for (Organ o : Organ.VALUES) {
            int[] r = ORGAN.get(o);
            int x1 = ox + r[0] * S, y1 = oy + r[1] * S;
            int c = ClientBody.missing[o.ordinal()] ? 0xFF000000 : color(ClientBody.organRatio(o), 0xFF);
            ctx.fill(x1, y1, x1 + r[2] * S, y1 + r[3] * S, c);
        }

        for (BodyPart part : BodyPart.VALUES) {
            int[] r = PART.get(part);
            int i = part.ordinal();
            if (ClientBody.bleeding[i] && blink) { // мигающая капля крови в углу
                int x = ox + (r[0] + r[2]) * S - S, y = oy + r[1] * S;
                ctx.fill(x - S, y, x + S, y + 2 * S, 0xFFD01010);
            }
            if (ClientBody.sutured[i]) { // белый "шов" посередине
                int cx = ox + (r[0] * S) + r[2] * S / 2, cy = oy + r[1] * S + r[3] * S / 2;
                ctx.fill(cx - S, cy, cx + S, cy + 1, 0xFFFFFFFF);
            }
        }
    }

    private static int color(float ratio, int alpha) {
        int rgb;
        if (ratio <= 0) rgb = 0x3A3A3A;
        else if (ratio < 0.3f) rgb = 0xE53935;
        else if (ratio < 0.5f) rgb = 0xFF9800;
        else if (ratio < 0.75f) rgb = 0xCDDC39;
        else rgb = 0x4CAF50;
        return (alpha << 24) | rgb;
    }
}

package com.example.anatomy;

import com.example.anatomy.net.AnimPayload;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Вырывание органа у другого игрока.
 * Условия: пустая рука, присел (Shift), зажал ПКМ по цели 1.5 сек,
 * у цели есть часть тела в красной зоне. Если по тебе ударят — сорвётся.
 */
final class OrganRipping {
    private static final class State {
        final UUID target;
        long last;
        int progress;

        State(UUID target, long now) {
            this.target = target;
            this.last = now;
        }
    }

    private static final Map<UUID, State> RIPPING = new HashMap<>();

    private OrganRipping() {}

    static ActionResult onInteract(ServerPlayerEntity ripper, Entity target) {
        if (!(target instanceof ServerPlayerEntity victim)) return ActionResult.PASS;
        if (!ripper.isSneaking() || !ripper.getMainHandStack().isEmpty()) return ActionResult.PASS;
        if (!AnatomyMod.isVulnerable(victim) || !victim.isAlive()) return ActionResult.PASS;

        Body vb = AnatomyMod.body(victim);
        List<Organ> options = vb.rippableOrgans();
        if (options.isEmpty()) {
            ripper.sendMessage(Text.literal("Цель слишком цела — сначала разбей её.").formatted(Formatting.GRAY), true);
            return ActionResult.PASS;
        }

        long now = ripper.getServer().getTicks();
        State s = RIPPING.get(ripper.getUuid());
        if (s == null || !s.target.equals(victim.getUuid()) || now - s.last > 10) {
            s = new State(victim.getUuid(), now);
            RIPPING.put(ripper.getUuid(), s);
        } else {
            int delta = (int) (now - s.last);
            // держишь цель второй рукой — вырываешь быстрее
            s.progress += Combat.holds(ripper, victim) ? delta * Config.GRAB_RIP_SPEEDUP : delta;
            s.last = now;
        }

        Animations.play(ripper, AnimPayload.RIP_HOLD, 0, 12);

        int bars = Math.min(10, s.progress * 10 / Config.RIP_TICKS);
        ripper.sendMessage(Text.literal("Вырываешь орган [" + "|".repeat(bars) + "·".repeat(10 - bars) + "]")
                .formatted(Formatting.DARK_RED), true);
        victim.sendMessage(Text.literal("Тебе вырывают орган! Бей в ответ!").formatted(Formatting.RED, Formatting.BOLD), true);

        if (s.progress >= Config.RIP_TICKS) {
            RIPPING.remove(ripper.getUuid());
            Animations.play(ripper, AnimPayload.RIP_PULL, 0, 10);
            Organ o = options.get(ripper.getRandom().nextInt(options.size()));
            vb.removeOrgan(o);
            ripper.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.get(o.kind)));
            victim.getWorld().playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_SLIME_SQUISH, SoundCategory.PLAYERS, 1.5f, 0.5f);
            ripper.sendMessage(Text.literal("Ты вырвал " + o.kind.accusative + "!").formatted(Formatting.DARK_RED), true);
            victim.sendMessage(Text.literal(ripper.getName().getString() + " вырвал тебе " + o.kind.accusative + "!")
                    .formatted(Formatting.DARK_RED), false);
            if (vb.isDead()) AnatomyMod.kill(victim, victim.getDamageSources().playerAttack(ripper));
        }
        return ActionResult.SUCCESS;
    }

    /** Игрок получил урон — его попытка вырвать орган срывается. */
    static void interrupt(ServerPlayerEntity player) {
        RIPPING.remove(player.getUuid());
    }
}

package com.example.anatomy;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.TypedActionResult;

/**
 * Лечение ванильными предметами (ПКМ в воздух):
 *  - шерсть или нитки в руке              → бинт: останавливает кровотечение
 *  - палка в руке + нитки во второй руке  → швы на глубокую рану
 *  - орган в руке + нитки во второй руке  → вшить орган на место
 */
final class Treatment {
    private Treatment() {}

    static TypedActionResult<ItemStack> use(ServerPlayerEntity p) {
        ItemStack main = p.getMainHandStack();
        ItemStack off = p.getOffHandStack();
        Body b = AnatomyMod.body(p);

        if (main.isOf(Items.STICK) && off.isOf(Items.STRING)) return suture(p, b, main, off);
        if (main.getItem() instanceof OrganItem organItem && off.isOf(Items.STRING)) return transplant(p, b, organItem, main, off);
        if (main.isIn(ItemTags.WOOL) || main.isOf(Items.STRING)) return bandage(p, b, main);
        return TypedActionResult.pass(main);
    }

    private static TypedActionResult<ItemStack> bandage(ServerPlayerEntity p, Body b, ItemStack main) {
        BodyPart target = null;
        for (BodyPart part : BodyPart.VALUES) {
            if (b.bleeding[part.ordinal()] && (target == null || b.ratio(part) < b.ratio(target))) target = part;
        }
        if (target == null) {
            info(p, "Кровотечения нет.", Formatting.GRAY);
            return TypedActionResult.pass(main);
        }
        b.bleeding[target.ordinal()] = false;
        b.dirty = true;
        consume(p, main);
        p.getWorld().playSound(null, p.getBlockPos(), SoundEvents.BLOCK_WOOL_PLACE, SoundCategory.PLAYERS, 1f, 1.2f);
        info(p, "Перевязка: " + target.title.toLowerCase() + " — кровь остановлена.", Formatting.GREEN);
        return TypedActionResult.success(main);
    }

    private static TypedActionResult<ItemStack> suture(ServerPlayerEntity p, Body b, ItemStack main, ItemStack off) {
        BodyPart target = null;
        for (BodyPart part : BodyPart.VALUES) {
            int i = part.ordinal();
            if (b.sutured[i] || b.ratio(part) >= Config.DEEP_WOUND) continue;
            if (target == null || b.ratio(part) < b.ratio(target)) target = part;
        }
        if (target == null) {
            info(p, "Глубоких ран нет.", Formatting.GRAY);
            return TypedActionResult.pass(main);
        }
        b.sutured[target.ordinal()] = true;
        b.bleeding[target.ordinal()] = false;
        b.dirty = true;
        consume(p, off);
        p.getItemCooldownManager().set(Items.STICK, 20);
        p.getWorld().playSound(null, p.getBlockPos(), SoundEvents.BLOCK_WOOL_BREAK, SoundCategory.PLAYERS, 1f, 0.8f);
        info(p, "Швы наложены: " + target.title.toLowerCase() + ". Рана заживает.", Formatting.GREEN);
        return TypedActionResult.success(main);
    }

    private static TypedActionResult<ItemStack> transplant(ServerPlayerEntity p, Body b, OrganItem item, ItemStack main, ItemStack off) {
        Organ slot = b.findMissing(item.kind);
        if (slot == null) {
            info(p, "У тебя нет пустого места для: " + item.kind.accusative + ".", Formatting.GRAY);
            return TypedActionResult.pass(main);
        }
        b.missing[slot.ordinal()] = false;
        b.organ[slot.ordinal()] = slot.maxHp * Config.TRANSPLANT_HP;
        b.dirty = true;
        consume(p, main);
        consume(p, off);
        p.getWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_SLIME_SQUISH_SMALL, SoundCategory.PLAYERS, 1f, 1f);
        info(p, slot.title + " вшит на место. Подлечись зельем, чтобы он окреп.", Formatting.GREEN);
        return TypedActionResult.success(main);
    }

    private static void consume(ServerPlayerEntity p, ItemStack stack) {
        if (!p.getAbilities().creativeMode) stack.decrement(1);
    }

    private static void info(ServerPlayerEntity p, String msg, Formatting color) {
        p.sendMessage(Text.literal(msg).formatted(color), true);
    }
}

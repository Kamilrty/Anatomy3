package com.example.anatomy;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

public class OrganItem extends Item {
    public final OrganKind kind;

    public OrganItem(OrganKind kind, Settings settings) {
        super(settings);
        this.kind = kind;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.literal("Нитки во второй руке + ПКМ — вшить").formatted(Formatting.GRAY));
    }
}

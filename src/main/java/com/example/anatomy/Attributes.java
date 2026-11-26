package com.example.anatomy;

import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

/** Ставит/обновляет/снимает модификатор атрибута. value = доля (−0.3 = −30%). */
final class Attributes {
    private Attributes() {}

    static void set(PlayerEntity player, RegistryEntry<EntityAttribute> attribute, Identifier id, double value) {
        EntityAttributeInstance inst = player.getAttributeInstance(attribute);
        if (inst == null) return;
        EntityAttributeModifier current = inst.getModifier(id);
        if (value == 0.0) {
            if (current != null) inst.removeModifier(id);
            return;
        }
        if (current != null && current.value() == value) return;
        inst.removeModifier(id);
        inst.addTemporaryModifier(new EntityAttributeModifier(id, value, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}

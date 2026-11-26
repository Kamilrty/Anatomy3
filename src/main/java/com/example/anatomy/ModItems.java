package com.example.anatomy;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

import java.util.EnumMap;
import java.util.Map;

public final class ModItems {
    private static final Map<OrganKind, Item> ITEMS = new EnumMap<>(OrganKind.class);

    private ModItems() {}

    static void init() {
        for (OrganKind kind : OrganKind.values()) {
            Item item = Registry.register(Registries.ITEM, Identifier.of(AnatomyMod.MOD_ID, kind.id),
                    new OrganItem(kind, new Item.Settings().maxCount(16)));
            ITEMS.put(kind, item);
        }
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> ITEMS.values().forEach(entries::add));
    }

    public static Item get(OrganKind kind) {
        return ITEMS.get(kind);
    }
}

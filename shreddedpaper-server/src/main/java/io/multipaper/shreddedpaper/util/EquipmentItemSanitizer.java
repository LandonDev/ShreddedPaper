package io.multipaper.shreddedpaper.util;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

public final class EquipmentItemSanitizer {

    private static final DataComponentType<?>[] RENDER_COMPONENTS = new DataComponentType<?>[] {
        DataComponents.ITEM_MODEL,
        DataComponents.CUSTOM_MODEL_DATA,
        DataComponents.EQUIPPABLE,
        DataComponents.ENCHANTMENT_GLINT_OVERRIDE,
        DataComponents.DYED_COLOR,
        DataComponents.TRIM,
        DataComponents.PROFILE,
        DataComponents.BASE_COLOR,
        DataComponents.BANNER_PATTERNS,
        DataComponents.CHARGED_PROJECTILES,
        DataComponents.POTION_CONTENTS,
        DataComponents.MAP_COLOR,
        DataComponents.MAP_ID,
    };

    private EquipmentItemSanitizer() {
    }

    public static ItemStack sanitize(ItemStack original) {
        if (original == null || original.isEmpty()) {
            return original;
        }

        ItemStack stripped = new ItemStack(original.getItemHolder(), original.getCount());
        for (DataComponentType<?> type : RENDER_COMPONENTS) {
            copy(original, stripped, type);
        }

        if (original.isEnchanted() && !stripped.has(DataComponents.ENCHANTMENT_GLINT_OVERRIDE)) {
            stripped.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
        }
        return stripped;
    }

    @SuppressWarnings("unchecked")
    private static <T> void copy(ItemStack from, ItemStack to, DataComponentType<T> type) {
        T value = from.get(type);
        if (value != null && !value.equals(to.get(type))) {
            to.set(type, value);
        }
    }
}

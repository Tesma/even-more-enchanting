package io.github.tesma.evenmoreenchanting.neoforge.effect;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import org.apache.commons.lang3.mutable.MutableBoolean;

/** Lets the wearer breathe underwater as if it were air. */
final class WaterBreathingHandler {
    private WaterBreathingHandler() {}

    static void onBreathe(LivingBreatheEvent event) {
        if (!event.canBreathe() && event.getEntity().isEyeInFluid(FluidTags.WATER) && isProtected(event.getEntity())) {
            event.setCanBreathe(true);
        }
    }

    private static boolean isProtected(LivingEntity entity) {
        MutableBoolean found = new MutableBoolean();
        EnchantmentHelper.runIterationOnEquipment(entity, (enchantment, level, item) -> {
            if (enchantment.value().effects().has(ModEnchantmentEffects.WATER_BREATHING.get())) {
                found.setTrue();
            }
        });
        return found.isTrue();
    }
}

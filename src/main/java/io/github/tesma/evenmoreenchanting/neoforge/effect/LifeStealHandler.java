package io.github.tesma.evenmoreenchanting.neoforge.effect;

import com.mojang.datafixers.util.Pair;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Heals attackers for part of the health their target really lost. */
final class LifeStealHandler {
    /**
     * Health of targets between the start and the end of a hit. Needed because the damage reported at the end can be
     * more than the target had left, and a killing blow would otherwise heal far too much.
     */
    private static final Map<LivingEntity, Float> HEALTH_BEFORE_HIT = new WeakHashMap<>();

    private LifeStealHandler() {}

    static void beforeDamage(LivingDamageEvent.Pre event) {
        if (healedFraction(event.getEntity(), event.getSource()) > 0) {
            HEALTH_BEFORE_HIT.put(event.getEntity(), event.getEntity().getHealth());
        }
    }

    static void afterDamage(LivingDamageEvent.Post event) {
        Float before = HEALTH_BEFORE_HIT.remove(event.getEntity());
        if (before != null && event.getSource().getEntity() instanceof LivingEntity attacker && attacker.isAlive()) {
            float lost = Math.min(event.getHealthDamage(), before);
            if (lost > 0) {
                attacker.heal(lost * healedFraction(event.getEntity(), event.getSource()));
            }
        }
    }

    private static float healedFraction(LivingEntity target, DamageSource source) {
        ItemStack weapon = source.getWeaponItem();
        // Thorns counts the held item as the weapon, although it did not cause the damage.
        if (weapon == null || weapon.isEmpty() || source.getEntity() == target || source.is(DamageTypes.THORNS)) {
            return 0;
        }
        Pair<LevelBasedValue, Integer> lifeSteal = EnchantmentHelper.getHighestLevel(weapon, ModEnchantmentEffects.LIFE_STEAL.get());
        return lifeSteal == null ? 0 : lifeSteal.getFirst().calculate(lifeSteal.getSecond());
    }
}

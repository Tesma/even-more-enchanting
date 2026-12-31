package io.github.tesma.evenmoreenchanting.neoforge.effect;

import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Keeps an effect such as night vision going while a player wears an item. The effect is renewed before it runs out,
 * instead of lasting forever, so that nobody is stuck with it if this mod is removed.
 */
final class WornEffectHandler {
    private static final int DURATION = 600;
    /** Night vision starts to flicker at 200 ticks. */
    private static final int RENEW_BELOW = 260;
    private static final int CHECK_INTERVAL = 20;

    private WornEffectHandler() {}

    /** Regularly, because milk and commands can remove the effect at any time. */
    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide() && player.tickCount % CHECK_INTERVAL == 0) {
            EnchantmentHelper.runIterationOnEquipment(player, (enchantment, level, item) -> {
                Holder<MobEffect> effect = enchantment.value().effects().get(ModEnchantmentEffects.WORN_EFFECT.get());
                if (effect != null) {
                    renew(player, effect);
                }
            });
        }
    }

    static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
            forEachEffect(event.getFrom(), event.getSlot(), player, effect -> {
                if (isOurs(player.getEffect(effect))) {
                    player.removeEffect(effect);
                }
            });
            forEachEffect(event.getTo(), event.getSlot(), player, effect -> renew(player, effect));
        }
    }

    private static void forEachEffect(ItemStack item, EquipmentSlot slot, Player player, Consumer<Holder<MobEffect>> action) {
        EnchantmentHelper.runIterationOnItem(item, slot, player, (enchantment, level, inUse) -> {
            Holder<MobEffect> effect = enchantment.value().effects().get(ModEnchantmentEffects.WORN_EFFECT.get());
            if (effect != null) {
                action.accept(effect);
            }
        });
    }

    private static void renew(Player player, Holder<MobEffect> effect) {
        MobEffectInstance current = player.getEffect(effect);
        if (current == null || !current.isInfiniteDuration() && current.getDuration() < RENEW_BELOW) {
            player.addEffect(new MobEffectInstance(effect, DURATION, 0, true, false, false));
        }
    }

    /** Potions, beacons and commands show particles or an icon, so theirs are left alone. */
    private static boolean isOurs(MobEffectInstance effect) {
        return effect != null && effect.isAmbient() && !effect.isVisible() && !effect.showIcon()
                && !effect.isInfiniteDuration() && effect.getDuration() <= DURATION;
    }
}

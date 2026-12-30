package io.github.tesma.evenmoreenchanting.neoforge.effect;

import com.mojang.serialization.Codec;
import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Behaviours an enchantment file can use in its {@code effects}. The code never asks for a specific enchantment,
 * so datapacks can change the numbers or give the same behaviour to an enchantment of their own.
 */
public final class ModEnchantmentEffects {
    private static final DeferredRegister<DataComponentType<?>> REGISTER =
            DeferredRegister.create(Registries.ENCHANTMENT_EFFECT_COMPONENT_TYPE, EvenMoreEnchanting.MOD_ID);

    /** Reflects blocked attacks. For items that block, such as shields. */
    public static final Supplier<DataComponentType<Ricochet>> RICOCHET = register("ricochet", Ricochet.CODEC);
    /** Heals the attacker for this fraction of the health the target lost. */
    public static final Supplier<DataComponentType<LevelBasedValue>> LIFE_STEAL = register("life_steal", LevelBasedValue.CODEC);
    /** Smelts what mined blocks drop. */
    public static final Supplier<DataComponentType<Unit>> AUTO_SMELT = register("auto_smelt", Unit.CODEC);

    /** Gives players this effect for as long as they wear the item. */
    public static final Supplier<DataComponentType<Holder<MobEffect>>> WORN_EFFECT = register("worn_effect", MobEffect.CODEC);
    /** The wearer cannot drown in water. */
    public static final Supplier<DataComponentType<Unit>> WATER_BREATHING = register("water_breathing", Unit.CODEC);

    private ModEnchantmentEffects() {}

    private static <T> Supplier<DataComponentType<T>> register(String name, Codec<T> codec) {
        return REGISTER.register(name, () -> DataComponentType.<T>builder().persistent(codec).build());
    }

    public static void register(IEventBus modBus) {
        REGISTER.register(modBus);
        // Last, so that changes made by other mods are already included.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RicochetHandler::onBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LifeStealHandler::beforeDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LifeStealHandler::afterDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, AutoSmeltHandler::onDrops);
        NeoForge.EVENT_BUS.addListener(WornEffectHandler::onTick);
        NeoForge.EVENT_BUS.addListener(WornEffectHandler::onEquipmentChange);
        NeoForge.EVENT_BUS.addListener(WaterBreathingHandler::onBreathe);
    }
}

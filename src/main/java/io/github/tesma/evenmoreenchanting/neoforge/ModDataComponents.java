package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Extra data our mod stores on items. */
public final class ModDataComponents {
    static final DeferredRegister.DataComponents REGISTER =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, EvenMoreEnchanting.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<EnchantmentLedger>> LEDGER =
            REGISTER.registerComponentType("ledger", builder -> builder.persistent(EnchantmentLedger.CODEC));

    private ModDataComponents() {}
}

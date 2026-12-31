package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.neoforge.cleansing.ModCleansing;
import io.github.tesma.evenmoreenchanting.neoforge.config.ProgressionConfig;
import io.github.tesma.evenmoreenchanting.neoforge.effect.ModEnchantmentEffects;
import io.github.tesma.evenmoreenchanting.neoforge.table.ModTables;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge entry point: the loader creates one instance of this class at startup. */
@Mod(EvenMoreEnchanting.MOD_ID)
public final class EvenMoreEnchantingNeoForge {
    public EvenMoreEnchantingNeoForge(IEventBus modBus, ModContainer container) {
        ModDataComponents.REGISTER.register(modBus);
        ModTables.register(modBus);
        ModCleansing.register(modBus);
        ModEnchantmentEffects.register(modBus);
        modBus.addListener(ProgressionData::register);
        container.registerConfig(ModConfig.Type.SYNCED, ProgressionConfig.SPEC);
        NeoForge.EVENT_BUS.addListener(ModCommands::register);
        NeoForge.EVENT_BUS.addListener(GrindstoneLedgerCleanup::onOpen);

        EvenMoreEnchanting.LOGGER.info("Loading {} {}",
                container.getModInfo().getDisplayName(), container.getModInfo().getVersion());
    }
}

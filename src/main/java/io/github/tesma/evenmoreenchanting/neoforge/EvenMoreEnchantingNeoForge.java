package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/** NeoForge entry point: the loader creates one instance of this class at startup. */
@Mod(EvenMoreEnchanting.MOD_ID)
public final class EvenMoreEnchantingNeoForge {
    public EvenMoreEnchantingNeoForge(ModContainer container) {
        EvenMoreEnchanting.LOGGER.info("Loading {} {}",
                container.getModInfo().getDisplayName(), container.getModInfo().getVersion());
    }
}

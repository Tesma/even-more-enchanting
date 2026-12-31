package io.github.tesma.evenmoreenchanting.neoforge.client;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.neoforge.cleansing.ModCleansing;
import io.github.tesma.evenmoreenchanting.neoforge.table.ModTables;
import net.minecraft.client.core.registries.ClientRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Client-only entry point. Never loaded on a dedicated server. */
@Mod(value = EvenMoreEnchanting.MOD_ID, dist = Dist.CLIENT)
public final class EvenMoreEnchantingClient {
    public EvenMoreEnchantingClient(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        // Turns on the "Config" button in the mod list, with NeoForge's own settings screen.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        NeoForge.EVENT_BUS.addListener(ItemDescriptionTooltips::onTooltip);
        // The game links a screen to its menu by giving both the same id.
        modBus.addListener((RegisterEvent event) -> event.register(ClientRegistries.MENU_SCREEN,
                screens -> {
                    screens.register(ModTables.MENU.getId(), TieredEnchantingScreen.CONSTRUCTOR);
                    screens.register(ModCleansing.MENU.getId(), CleansingAltarScreen.CONSTRUCTOR);
                }));
    }
}

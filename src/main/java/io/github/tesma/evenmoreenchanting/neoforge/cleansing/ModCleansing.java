package io.github.tesma.evenmoreenchanting.neoforge.cleansing;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.table.TableTier;
import io.github.tesma.evenmoreenchanting.neoforge.table.ModTables;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers the Cleansing Altar: block, item, menu and prices. */
public final class ModCleansing {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EvenMoreEnchanting.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(EvenMoreEnchanting.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, EvenMoreEnchanting.MOD_ID);

    /** As tough as the vanilla enchanting table: needs a pickaxe and survives explosions. */
    public static final DeferredBlock<CleansingAltarBlock> ALTAR = BLOCKS.registerBlock("cleansing_altar", CleansingAltarBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).requiresCorrectToolForDrops().strength(5.0F, 1200.0F).lightLevel(state -> 10));

    public static final DeferredHolder<MenuType<?>, MenuType<CleansingMenu>> MENU =
            MENUS.register("cleansing_altar", () -> new MenuType<>(CleansingMenu::new, FeatureFlags.VANILLA_SET));

    static {
        ITEMS.registerSimpleBlockItem(ALTAR);
    }

    private ModCleansing() {}

    /** Must come after the tables, because the altar is listed behind them in the creative inventory. */
    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(CurseCleansing::register);
        modBus.addListener(ModCleansing::addToCreativeTab);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.insertAfter(new ItemStack(ModTables.block(TableTier.FORBIDDEN)), new ItemStack(ALTAR), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }
}

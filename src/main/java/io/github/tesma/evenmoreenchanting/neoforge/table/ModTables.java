package io.github.tesma.evenmoreenchanting.neoforge.table;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.table.TableTier;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers the enchanting tables: blocks, items and the menu they share. */
public final class ModTables {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EvenMoreEnchanting.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(EvenMoreEnchanting.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, EvenMoreEnchanting.MOD_ID);

    private static final Map<TableTier, DeferredBlock<TieredEnchantingTableBlock>> TABLES = new EnumMap<>(TableTier.class);

    public static final DeferredHolder<MenuType<?>, MenuType<TieredEnchantingMenu>> MENU =
            MENUS.register("enchanting_table", () -> new MenuType<>(TieredEnchantingMenu::new, FeatureFlags.VANILLA_SET));

    static {
        for (TableTier tier : TableTier.values()) {
            DeferredBlock<TieredEnchantingTableBlock> block = BLOCKS.registerBlock(tier.blockId(),
                    properties -> new TieredEnchantingTableBlock(tier, properties), () -> properties(tier));
            ITEMS.registerSimpleBlockItem(block);
            TABLES.put(tier, block);
        }
    }

    private ModTables() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(ModTables::addToCreativeTab);
    }

    public static TieredEnchantingTableBlock block(TableTier tier) {
        return TABLES.get(tier).get();
    }

    private static BlockBehaviour.Properties properties(TableTier tier) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of();
        return switch (tier) {
            case BASIC -> properties.mapColor(MapColor.WOOD).strength(2.5F).sound(BlockSoundSets.WOOD).ignitedByLava();
            case ADVANCED -> stone(properties, MapColor.COLOR_BLUE, 7);
            case MASTER -> stone(properties, MapColor.COLOR_PURPLE, 10);
            case FORBIDDEN -> stone(properties, MapColor.COLOR_BLACK, 5);
        };
    }

    /** As tough as the vanilla enchanting table: needs a pickaxe and survives explosions. */
    private static BlockBehaviour.Properties stone(BlockBehaviour.Properties properties, MapColor color, int light) {
        return properties.mapColor(color).requiresCorrectToolForDrops().strength(5.0F, 1200.0F).lightLevel(state -> light);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            ItemStack previous = new ItemStack(Items.ENCHANTING_TABLE);
            for (TableTier tier : TableTier.values()) {
                ItemStack table = new ItemStack(block(tier));
                event.insertAfter(previous, table, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                previous = table;
            }
        }
    }
}

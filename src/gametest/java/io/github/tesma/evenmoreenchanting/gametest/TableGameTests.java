package io.github.tesma.evenmoreenchanting.gametest;

import static io.github.tesma.evenmoreenchanting.gametest.CoreGameTests.enchantment;
import static io.github.tesma.evenmoreenchanting.gametest.CoreGameTests.price;

import io.github.tesma.evenmoreenchanting.core.table.Bookshelves;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.table.TableTier;
import io.github.tesma.evenmoreenchanting.core.upgrade.EnchantmentAction;
import io.github.tesma.evenmoreenchanting.core.xp.ExperienceMath;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import io.github.tesma.evenmoreenchanting.neoforge.config.ProgressionConfig;
import io.github.tesma.evenmoreenchanting.neoforge.table.ModTables;
import io.github.tesma.evenmoreenchanting.neoforge.table.TieredEnchantingMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;

/** Tests of the enchanting table blocks and their menu. */
final class TableGameTests {
    static final Map<String, Consumer<GameTestHelper>> TESTS = Map.of(
            "tables_have_the_planned_abilities", TableGameTests::tablesHaveThePlannedAbilities,
            "table_sells_upgrades", TableGameTests::tableSellsUpgrades,
            "bookshelves_unlock_levels", TableGameTests::bookshelvesUnlockLevels,
            "invalid_clicks_do_nothing", TableGameTests::invalidClicksDoNothing,
            "items_move_in_and_out", TableGameTests::itemsMoveInAndOut,
            "tables_can_be_crafted", TableGameTests::tablesCanBeCrafted,
            "tables_drop_themselves", TableGameTests::tablesDropThemselves);

    private TableGameTests() {}

    private static void tablesHaveThePlannedAbilities(GameTestHelper helper) {
        // Compares with the defaults in TableTier, so this does not need updating after rebalancing.
        for (TableTier tier : TableTier.values()) {
            helper.assertValueEqual(ProgressionConfig.TABLES.capabilities(tier, 3),
                    new TableCapabilities(tier.defaultMaxTier(), tier.defaultMaxLevel(), tier.defaultCostPercent(), tier.ignoresConflictsByDefault(), false,
                            new Bookshelves(3, 15), tier.movesEnchantmentsByDefault(), tier.movesEnchantmentsByDefault()), tier + " table");
        }
        helper.succeed();
    }

    private static void tableSellsUpgrades(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        TieredEnchantingMenu menu = open(helper, player, TableTier.BASIC, 0);
        long remaining = PlayerExperience.points(player) - menu.capabilities().adjustCost(price(helper, Enchantments.SHARPNESS, 1));
        menu.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));

        helper.assertTrue(click(helper, menu, player, Enchantments.SHARPNESS), "Sharpness I was refused");
        helper.assertValueEqual(level(helper, menu, Enchantments.SHARPNESS), 1, "level");
        helper.assertValueEqual(PlayerExperience.points(player), remaining, "points after paying");
        helper.assertFalse(click(helper, menu, player, Enchantments.SHARPNESS), "A basic table sold level II");
        helper.assertFalse(click(helper, menu, player, Enchantments.MENDING), "A basic table sold a tier 3 enchantment");
        helper.assertValueEqual(PlayerExperience.points(player), remaining, "points after refusals");
        helper.succeed();
    }

    private static void bookshelvesUnlockLevels(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        TieredEnchantingMenu menu = open(helper, player, TableTier.ADVANCED, 8);
        menu.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));

        helper.assertValueEqual(menu.capabilities().bookshelves(), new Bookshelves(8, 15), "bookshelves");
        for (int level = 1; level <= 3; level++) {
            helper.assertTrue(click(helper, menu, player, Enchantments.SHARPNESS), "Refused level " + level);
        }
        helper.assertFalse(click(helper, menu, player, Enchantments.SHARPNESS), "Level IV needs 12 bookshelves");

        // Bookshelves count while the table is open, in both directions.
        placeBookshelves(helper, 15);
        helper.assertTrue(click(helper, menu, player, Enchantments.SHARPNESS), "Refused level IV with 15 bookshelves");
        placeBookshelves(helper, 0);
        helper.assertFalse(click(helper, menu, player, Enchantments.SHARPNESS), "Sold level V without bookshelves");
        helper.assertValueEqual(level(helper, menu, Enchantments.SHARPNESS), 4, "level");
        helper.succeed();
    }

    /** Button numbers come from the client, so a cheater can send anything. */
    private static void invalidClicksDoNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        TieredEnchantingMenu menu = open(helper, player, TableTier.FORBIDDEN, 0);
        helper.assertFalse(click(helper, menu, player, Enchantments.SHARPNESS), "Sold an upgrade without an item");

        menu.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
        for (int button : new int[] {-1, Integer.MIN_VALUE, Integer.MAX_VALUE, 100_000}) {
            helper.assertFalse(menu.clickMenuButton(player, button), "Accepted button " + button);
        }
        helper.assertFalse(click(helper, menu, player, Enchantments.VANISHING_CURSE), "Sold a curse");
        helper.assertFalse(click(helper, menu, player, Enchantments.EFFICIENCY), "Sold efficiency for a sword");
        helper.assertTrue(ItemStack.matches(menu.item(), new ItemStack(Items.DIAMOND_SWORD)), "Item was changed");
        helper.assertValueEqual(PlayerExperience.points(player), ExperienceMath.totalPointsAtLevel(500), "points");
        helper.succeed();
    }

    private static void itemsMoveInAndOut(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
        player.getInventory().setItem(1, new ItemStack(Items.DIRT, 64));
        TieredEnchantingMenu menu = open(helper, player, TableTier.BASIC, 0);

        menu.quickMoveStack(player, 30);
        helper.assertTrue(menu.item().isEmpty(), "Dirt was accepted");
        menu.quickMoveStack(player, 29);
        helper.assertTrue(menu.item().is(Items.DIAMOND_SWORD), "Sword was not moved in");
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "Sword was duplicated");
        menu.quickMoveStack(player, 0);
        helper.assertTrue(menu.item().isEmpty(), "Sword was not moved out");
        helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND_SWORD), 1, "swords in the inventory");
        helper.assertValueEqual(player.getInventory().countItem(Items.DIRT), 64, "dirt in the inventory");
        helper.succeed();
    }

    private static void tablesCanBeCrafted(GameTestHelper helper) {
        Item basic = item(TableTier.BASIC);
        Item advanced = item(TableTier.ADVANCED);
        Item master = item(TableTier.MASTER);
        crafts(helper, basic,
                null, Items.BOOK, null,
                Items.LAPIS_LAZULI, Items.OAK_PLANKS, Items.LAPIS_LAZULI,
                Items.BIRCH_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS);
        crafts(helper, advanced,
                Items.OBSIDIAN, Items.BOOK, Items.OBSIDIAN,
                Items.DIAMOND, basic, Items.DIAMOND,
                Items.OBSIDIAN, null, Items.OBSIDIAN);
        crafts(helper, master,
                Items.CRYING_OBSIDIAN, Items.DIAMOND_BLOCK, Items.CRYING_OBSIDIAN,
                Items.NETHERITE_INGOT, advanced, Items.NETHERITE_INGOT,
                Items.CRYING_OBSIDIAN, null, Items.CRYING_OBSIDIAN);
        crafts(helper, item(TableTier.FORBIDDEN),
                Items.ECHO_SHARD, Items.SCULK_CATALYST, Items.ECHO_SHARD,
                Items.NETHERITE_INGOT, master, Items.NETHERITE_INGOT,
                Items.ECHO_SHARD, null, Items.ECHO_SHARD);
        helper.succeed();
    }

    private static void crafts(GameTestHelper helper, Item result, Item... grid) {
        List<ItemStack> items = new ArrayList<>();
        for (Item item : grid) {
            items.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
        }
        CraftingInput input = CraftingInput.of(3, 3, items);
        ServerLevel level = helper.getLevel();
        ItemStack crafted = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
        helper.assertTrue(crafted.is(result) && crafted.getCount() == 1, "Expected " + result + ", got " + crafted);
    }

    private static void tablesDropThemselves(GameTestHelper helper) {
        for (TableTier tier : TableTier.values()) {
            List<ItemStack> drops = Block.getDrops(ModTables.block(tier).defaultBlockState(), helper.getLevel(), BlockPos.ZERO, null, null, ItemStack.EMPTY);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(item(tier)), tier + " drops " + drops);
        }
        helper.assertTrue(new ItemStack(Items.WOODEN_AXE).isCorrectToolForDrops(ModTables.block(TableTier.BASIC).defaultBlockState()), "Axe does not fit the basic table");
        helper.assertTrue(new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(ModTables.block(TableTier.MASTER).defaultBlockState()), "Pickaxe does not fit the master table");
        helper.succeed();
    }

    private static Item item(TableTier tier) {
        return ModTables.block(tier).asItem();
    }

    /** High above the ground, away from anything else in the test world. */
    private static BlockPos tablePos(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).above(20);
    }

    private static void placeBookshelves(GameTestHelper helper, int count) {
        for (int i = 0; i < EnchantingTableBlock.BOOKSHELF_OFFSETS.size(); i++) {
            BlockPos pos = tablePos(helper).offset(EnchantingTableBlock.BOOKSHELF_OFFSETS.get(i));
            helper.getLevel().setBlockAndUpdate(pos, (i < count ? Blocks.BOOKSHELF : Blocks.AIR).defaultBlockState());
        }
    }

    private static TieredEnchantingMenu open(GameTestHelper helper, ServerPlayer player, TableTier tier, int bookshelves) {
        placeBookshelves(helper, bookshelves);
        return new TieredEnchantingMenu(1, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), tablePos(helper)), ModTables.block(tier));
    }

    private static boolean click(GameTestHelper helper, TieredEnchantingMenu menu, ServerPlayer player, ResourceKey<Enchantment> key) {
        return menu.clickMenuButton(player, menu.buttonId(EnchantmentAction.UPGRADE, enchantment(helper, key)));
    }

    private static int level(GameTestHelper helper, TieredEnchantingMenu menu, ResourceKey<Enchantment> key) {
        return menu.item().getEnchantmentLevel(enchantment(helper, key));
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setExperienceLevels(500);
        return player;
    }
}

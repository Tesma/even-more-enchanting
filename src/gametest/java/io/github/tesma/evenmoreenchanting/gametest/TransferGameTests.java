package io.github.tesma.evenmoreenchanting.gametest;

import static io.github.tesma.evenmoreenchanting.gametest.CoreGameTests.enchantment;
import static io.github.tesma.evenmoreenchanting.gametest.CoreGameTests.price;

import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentProgression;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.table.TableTier;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.upgrade.EnchantmentAction;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantedItems;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentTransfers;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.GrindstoneLedgerCleanup;
import io.github.tesma.evenmoreenchanting.neoforge.ModDataComponents;
import io.github.tesma.evenmoreenchanting.neoforge.ProgressionData;
import io.github.tesma.evenmoreenchanting.neoforge.config.ProgressionConfig;
import io.github.tesma.evenmoreenchanting.neoforge.table.ModTables;
import io.github.tesma.evenmoreenchanting.neoforge.table.TieredEnchantingMenu;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;

/** Tests of recovery and transfer, and of every known way to try to get more experience out than was put in. */
final class TransferGameTests {
    private static final TableCapabilities ANY = TableCapabilities.UNRESTRICTED;

    static final Map<String, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
            Map.entry("recovery_returns_half", TransferGameTests::recoveryReturnsHalf),
            Map.entry("recovery_refusals", TransferGameTests::recoveryRefusals),
            Map.entry("loot_enchantments_refund_nothing", TransferGameTests::lootEnchantmentsRefundNothing),
            Map.entry("transfer_moves_level_and_payments", TransferGameTests::transferMovesLevelAndPayments),
            Map.entry("transfer_refusals_change_nothing", TransferGameTests::transferRefusalsChangeNothing),
            Map.entry("transferring_loot_is_not_free", TransferGameTests::transferringLootIsNotFree),
            Map.entry("transfer_chain_never_gains", TransferGameTests::transferChainNeverGains),
            Map.entry("grindstone_clears_payments", TransferGameTests::grindstoneClearsPayments),
            Map.entry("anvil_does_not_duplicate_payments", TransferGameTests::anvilDoesNotDuplicatePayments),
            Map.entry("crafting_repair_clears_payments", TransferGameTests::craftingRepairClearsPayments),
            Map.entry("smithing_keeps_payments_once", TransferGameTests::smithingKeepsPaymentsOnce),
            Map.entry("shipped_prices_beat_grindstone", TransferGameTests::shippedPricesBeatGrindstone),
            Map.entry("only_strong_tables_move_enchantments", TransferGameTests::onlyStrongTablesMoveEnchantments));

    private TransferGameTests() {}

    private static void recoveryReturnsHalf(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack sword = bought(helper, player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 3);
        buy(helper, player, sword, Enchantments.LOOTING, 1);
        long paid = EnchantedItems.ledger(sword).totalPaid(Enchantments.SHARPNESS);
        long before = PlayerExperience.points(player);

        helper.assertValueEqual(recover(helper, player, sword, Enchantments.SHARPNESS), new Allowed(3, paid / 2), "recovery");
        helper.assertValueEqual(PlayerExperience.points(player), before + paid / 2, "points");
        helper.assertValueEqual(level(helper, sword, Enchantments.SHARPNESS), 0, "sharpness");
        helper.assertValueEqual(level(helper, sword, Enchantments.LOOTING), 1, "looting");
        helper.assertValueEqual(EnchantedItems.ledger(sword).totalPaid(Enchantments.LOOTING), price(helper, Enchantments.LOOTING, 1), "looting payment");
        expect(helper, recover(helper, player, sword, Enchantments.SHARPNESS), Reason.NOT_PRESENT);

        recover(helper, player, sword, Enchantments.LOOTING);
        helper.assertTrue(ItemStack.matches(sword, new ItemStack(Items.DIAMOND_SWORD)), "Something is left on the item");
        helper.succeed();
    }

    private static void recoveryRefusals(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack sword = bought(helper, player, Items.DIAMOND_SWORD, Enchantments.UNBREAKING, 3);
        buy(helper, player, sword, Enchantments.MENDING, 1);
        sword.enchant(enchantment(helper, Enchantments.VANISHING_CURSE), 1);
        ItemStack before = sword.copy();

        expect(helper, recover(helper, player, sword, Enchantments.UNBREAKING), Reason.STILL_REQUIRED);
        expect(helper, recover(helper, player, sword, Enchantments.VANISHING_CURSE), Reason.NOT_REMOVABLE);
        expect(helper, EnchantmentTransfers.recover(player, sword, enchantment(helper, Enchantments.MENDING), capabilities(TableTier.ADVANCED)), Reason.WRONG_TABLE);
        helper.assertTrue(ItemStack.matches(sword, before), "Item was changed");
        helper.succeed();
    }

    private static void lootEnchantmentsRefundNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantment(helper, Enchantments.SHARPNESS), 4);
        helper.assertValueEqual(recover(helper, player, sword, Enchantments.SHARPNESS), new Allowed(4, 0), "loot sword");

        // Levels I to IV from loot, only level V bought.
        sword.enchant(enchantment(helper, Enchantments.SHARPNESS), 4);
        buy(helper, player, sword, Enchantments.SHARPNESS, 1);
        helper.assertValueEqual(recover(helper, player, sword, Enchantments.SHARPNESS),
                new Allowed(5, price(helper, Enchantments.SHARPNESS, 5) / 2), "partly bought sword");
        helper.succeed();
    }

    private static void transferMovesLevelAndPayments(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack source = bought(helper, player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 3);
        ItemStack target = bought(helper, player, Items.NETHERITE_SWORD, Enchantments.LOOTING, 1);
        long paid = EnchantedItems.ledger(source).totalPaid(Enchantments.SHARPNESS);
        long before = PlayerExperience.points(player);

        helper.assertValueEqual(transfer(helper, player, source, target, Enchantments.SHARPNESS), new Allowed(3, Math.ceilDiv(paid, 4)), "transfer");
        helper.assertValueEqual(PlayerExperience.points(player), before - Math.ceilDiv(paid, 4), "points");
        helper.assertTrue(ItemStack.matches(source, new ItemStack(Items.DIAMOND_SWORD)), "Source kept something");
        helper.assertValueEqual(level(helper, target, Enchantments.SHARPNESS), 3, "level on the target");
        helper.assertValueEqual(EnchantedItems.ledger(target).totalPaid(Enchantments.SHARPNESS), paid, "payments on the target");
        helper.assertValueEqual(EnchantedItems.ledger(target).totalPaid(Enchantments.LOOTING), price(helper, Enchantments.LOOTING, 1), "older payments on the target");
        helper.succeed();
    }

    private static void transferRefusalsChangeNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack source = bought(helper, player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 1);
        ItemStack original = source.copy();
        long before = PlayerExperience.points(player);

        refusesTarget(helper, player, source, ItemStack.EMPTY, Reason.NO_TARGET);
        refusesTarget(helper, player, source, new ItemStack(Items.DIAMOND_AXE), Reason.DIFFERENT_KIND);
        refusesTarget(helper, player, source, enchanted(helper, Enchantments.SHARPNESS), Reason.ALREADY_PRESENT);
        refusesTarget(helper, player, source, enchanted(helper, Enchantments.SMITE), Reason.CONFLICT);
        expect(helper, EnchantmentTransfers.transfer(player, source, new ItemStack(Items.IRON_SWORD), enchantment(helper, Enchantments.SHARPNESS),
                capabilities(TableTier.BASIC)), Reason.WRONG_TABLE);

        ItemStack mending = enchanted(helper, Enchantments.MENDING);
        expect(helper, transfer(helper, player, mending, new ItemStack(Items.IRON_SWORD), Enchantments.MENDING), Reason.MISSING_PREREQUISITE);
        helper.assertValueEqual(PlayerExperience.points(player), before, "points");

        ServerPlayer poor = player(helper);
        poor.setExperienceLevels(0);
        expect(helper, transfer(helper, poor, source, new ItemStack(Items.IRON_SWORD), Enchantments.SHARPNESS), Reason.NOT_ENOUGH_EXPERIENCE);
        helper.assertTrue(ItemStack.matches(source, original), "Source was changed");
        helper.succeed();
    }

    private static void transferringLootIsNotFree(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack target = new ItemStack(Items.IRON_SWORD);
        helper.assertValueEqual(transfer(helper, player, enchanted(helper, Enchantments.LOOTING), target, Enchantments.LOOTING),
                new Allowed(1, Math.ceilDiv(price(helper, Enchantments.LOOTING, 1), 4)), "transfer of a loot enchantment");
        helper.assertValueEqual(recover(helper, player, target, Enchantments.LOOTING), new Allowed(1, 0), "refund after the transfer");
        helper.succeed();
    }

    /** Buy, move back and forth, recover, repeat: the player must lose points every round. */
    private static void transferChainNeverGains(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack first = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack second = new ItemStack(Items.DIAMOND_SWORD);
        TableCapabilities forbidden = capabilities(TableTier.FORBIDDEN);
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);
        for (int round = 0; round < 20; round++) {
            long before = PlayerExperience.points(player);
            long spent = 0;
            helper.assertTrue(EnchantmentUpgrader.upgrade(player, first, sharpness, ANY) instanceof Allowed, "Could not buy");
            spent += before - PlayerExperience.points(player);
            helper.assertTrue(EnchantmentTransfers.transfer(player, first, second, sharpness, forbidden) instanceof Allowed, "Could not move");
            helper.assertTrue(EnchantmentTransfers.transfer(player, second, first, sharpness, forbidden) instanceof Allowed, "Could not move back");
            expect(helper, EnchantmentTransfers.recover(player, second, sharpness, forbidden), Reason.NOT_PRESENT);
            helper.assertTrue(EnchantmentTransfers.recover(player, first, sharpness, forbidden) instanceof Allowed, "Could not recover");
            helper.assertTrue(PlayerExperience.points(player) <= before - spent / 2, "Gained experience in round " + round);
        }
        helper.succeed();
    }

    private static void grindstoneClearsPayments(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack sword = bought(helper, player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 3);
        GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory(), ContainerLevelAccess.NULL);
        GrindstoneLedgerCleanup.watch(menu);

        menu.getSlot(0).set(sword);
        ItemStack result = menu.getSlot(GrindstoneMenu.RESULT_SLOT).getItem();
        helper.assertTrue(result.is(Items.DIAMOND_SWORD), "No result");
        helper.assertFalse(result.has(ModDataComponents.LEDGER.get()), "Payments survived the grindstone");
        helper.assertTrue(sword.has(ModDataComponents.LEDGER.get()), "The item was changed before the result was taken");

        // Putting the same item in again creates a new result.
        menu.getSlot(0).set(ItemStack.EMPTY);
        menu.getSlot(0).set(sword);
        result = menu.getSlot(GrindstoneMenu.RESULT_SLOT).getItem();
        helper.assertFalse(result.isEmpty() || result.has(ModDataComponents.LEDGER.get()), "Payments survived the second time");
        helper.succeed();
    }

    private static void anvilDoesNotDuplicatePayments(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack left = bought(helper, player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 2);
        ItemStack right = bought(helper, player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 2);
        long paidForBoth = 2 * EnchantedItems.ledger(left).totalPaid(Enchantments.SHARPNESS);

        AnvilMenu menu = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.NULL);
        menu.getSlot(0).set(left);
        menu.getSlot(1).set(right);
        ItemStack result = menu.getSlot(2).getItem();
        helper.assertValueEqual(level(helper, result, Enchantments.SHARPNESS), 3, "combined level");
        helper.assertTrue(EnchantedItems.ledger(result).totalPaid(Enchantments.SHARPNESS) <= paidForBoth, "Payments were created");
        helper.assertTrue(EnchantedItems.ledger(result).paidFor(Enchantments.SHARPNESS, 3).isEmpty(), "Level III was never bought");
        helper.succeed();
    }

    private static void craftingRepairClearsPayments(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack first = bought(helper, player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 1);
        CraftingInput input = CraftingInput.of(2, 1, List.of(first, new ItemStack(Items.DIAMOND_SWORD)));
        ItemStack result = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
        helper.assertTrue(result.is(Items.DIAMOND_SWORD), "No result");
        helper.assertFalse(result.has(ModDataComponents.LEDGER.get()), "Payments survived");
        helper.succeed();
    }

    private static void smithingKeepsPaymentsOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack sword = bought(helper, player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 2);
        EnchantmentLedger paid = EnchantedItems.ledger(sword);
        // Taking the result sends packets, so this player needs a connection.
        ServerPlayer smith = helper.makeMockServerPlayerInLevel();
        SmithingMenu menu = new SmithingMenu(1, smith.getInventory(), ContainerLevelAccess.NULL);
        menu.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        menu.getSlot(1).set(sword);
        menu.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));

        ItemStack result = menu.getSlot(3).getItem().copy();
        helper.assertTrue(result.is(Items.NETHERITE_SWORD), "No result");
        helper.assertValueEqual(EnchantedItems.ledger(result), paid, "payments after smithing");
        menu.getSlot(3).onTake(smith, result);
        helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "The original item still exists");
        helper.succeed();
    }

    /** If a price is lower than what the grindstone pays, players can buy and grind forever. Catches balancing mistakes. */
    private static void shippedPricesBeatGrindstone(GameTestHelper helper) {
        int cheapest = 100;
        for (TableTier tier : TableTier.values()) {
            cheapest = Math.min(cheapest, tier.defaultCostPercent());
        }
        int percent = cheapest;
        helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(enchantment -> {
            EnchantmentProgression progression = ProgressionData.of(enchantment);
            long total = 0;
            for (int level = 1; progression.enabled() && level <= enchantment.value().getMaxLevel(); level++) {
                total += progression.cost().pointsFor(level) * percent / 100;
                int grindstone = enchantment.value().getMinCost(level);
                helper.assertTrue(total >= grindstone, enchantment.key().identifier() + " " + level + " costs " + total
                        + " points at the cheapest table, but a grindstone gives up to " + grindstone);
            }
        });
        helper.succeed();
    }

    private static void onlyStrongTablesMoveEnchantments(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (TableTier tier : TableTier.values()) {
            TieredEnchantingMenu menu = new TieredEnchantingMenu(1, player.getInventory(),
                    ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO).above(40)), ModTables.block(tier));
            boolean strong = tier.movesEnchantmentsByDefault();
            helper.assertFalse(menu.getSlot(1).mayPlace(new ItemStack(Items.IRON_SWORD)), tier + " accepts a second item without a first");
            menu.getSlot(0).set(bought(helper, player, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 1));
            helper.assertValueEqual(menu.getSlot(1).mayPlace(new ItemStack(Items.IRON_SWORD)), strong, tier + " accepts a second item");
            menu.getSlot(1).set(new ItemStack(Items.IRON_SWORD));

            Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);
            helper.assertValueEqual(menu.clickMenuButton(player, menu.buttonId(EnchantmentAction.TRANSFER, sharpness)), strong, tier + " transfers");
            helper.assertValueEqual(level(helper, menu.target(), Enchantments.SHARPNESS), strong ? 1 : 0, tier + " target level");
            menu.getSlot(0).set(menu.target().copy());
            helper.assertValueEqual(menu.clickMenuButton(player, menu.buttonId(EnchantmentAction.RECOVER, sharpness)), strong, tier + " recovers");

            menu.getSlot(0).set(ItemStack.EMPTY);
            menu.getSlot(1).set(new ItemStack(Items.IRON_SWORD));
            helper.assertTrue(menu.getSlot(1).mayPickup(player), tier + " keeps the second item");
            helper.assertFalse(menu.getSlot(1).mayPlace(new ItemStack(Items.IRON_SWORD)), tier + " takes the second item back without a first");
        }
        helper.succeed();
    }

    private static ItemStack bought(GameTestHelper helper, ServerPlayer player, Item item, ResourceKey<Enchantment> key, int levels) {
        ItemStack stack = new ItemStack(item);
        buy(helper, player, stack, key, levels);
        return stack;
    }

    private static void buy(GameTestHelper helper, ServerPlayer player, ItemStack item, ResourceKey<Enchantment> key, int levels) {
        for (int i = 0; i < levels; i++) {
            ActionResult result = EnchantmentUpgrader.upgrade(player, item, enchantment(helper, key), ANY);
            helper.assertTrue(result instanceof Allowed, "Could not buy " + key.identifier() + ": " + result);
        }
    }

    private static ActionResult recover(GameTestHelper helper, ServerPlayer player, ItemStack item, ResourceKey<Enchantment> key) {
        return EnchantmentTransfers.recover(player, item, enchantment(helper, key), ANY);
    }

    private static ActionResult transfer(GameTestHelper helper, ServerPlayer player, ItemStack source, ItemStack target, ResourceKey<Enchantment> key) {
        return EnchantmentTransfers.transfer(player, source, target, enchantment(helper, key), ANY);
    }

    private static void refusesTarget(GameTestHelper helper, ServerPlayer player, ItemStack source, ItemStack target, Reason reason) {
        ItemStack before = target.copy();
        expect(helper, transfer(helper, player, source, target, Enchantments.SHARPNESS), reason);
        helper.assertTrue(ItemStack.matches(target, before), "Target was changed: " + reason);
    }

    private static void expect(GameTestHelper helper, ActionResult result, Reason reason) {
        helper.assertTrue(result instanceof Refused refused && refused.reason() == reason, "Expected " + reason + ", got " + result);
        String message = ((Refused) result).message().getString();
        helper.assertFalse(message.contains("evenmoreenchanting."), "Missing translation: " + message);
    }

    private static TableCapabilities capabilities(TableTier tier) {
        return ProgressionConfig.TABLES.capabilities(tier, 15);
    }

    private static int level(GameTestHelper helper, ItemStack item, ResourceKey<Enchantment> key) {
        return item.getEnchantmentLevel(enchantment(helper, key));
    }

    private static ItemStack enchanted(GameTestHelper helper, ResourceKey<Enchantment> key) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantment(helper, key), 1);
        return sword;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setExperienceLevels(500);
        return player;
    }
}

package io.github.tesma.evenmoreenchanting.gametest;

import static io.github.tesma.evenmoreenchanting.gametest.CoreGameTests.enchantment;
import static io.github.tesma.evenmoreenchanting.gametest.CoreGameTests.price;

import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.progression.Prerequisite;
import io.github.tesma.evenmoreenchanting.core.table.Bookshelves;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.ModDataComponents;
import io.github.tesma.evenmoreenchanting.neoforge.ProgressionData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;

/** Tests of buying enchantment levels. */
final class UpgradeGameTests {
    private static final TableCapabilities ANY = TableCapabilities.UNRESTRICTED;

    static final Map<String, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
            Map.entry("upgrade_takes_payment_and_records_it", UpgradeGameTests::upgradeTakesPaymentAndRecordsIt),
            Map.entry("refused_upgrade_changes_nothing", UpgradeGameTests::refusedUpgradeChangesNothing),
            Map.entry("refusals_have_the_right_reason", UpgradeGameTests::refusalsHaveTheRightReason),
            Map.entry("prerequisite_unlocks_upgrade", UpgradeGameTests::prerequisiteUnlocksUpgrade),
            Map.entry("conflicts_can_be_bypassed", UpgradeGameTests::conflictsCanBeBypassed),
            Map.entry("creative_upgrade_is_free_and_worthless", UpgradeGameTests::creativeUpgradeIsFreeAndWorthless),
            Map.entry("lost_levels_leave_the_ledger", UpgradeGameTests::lostLevelsLeaveTheLedger),
            Map.entry("spending_is_exact", UpgradeGameTests::spendingIsExact),
            Map.entry("shipped_prerequisites_can_be_met", UpgradeGameTests::shippedPrerequisitesCanBeMet),
            Map.entry("commands_work", UpgradeGameTests::commandsWork),
            Map.entry("locked_enchantments_are_explained", UpgradeGameTests::lockedEnchantmentsAreExplained));

    private UpgradeGameTests() {}

    /** The table shows prices and conflicts of enchantments that cannot be bought yet. */
    private static void lockedEnchantmentsAreExplained(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL, 0);
        Holder<Enchantment> mending = enchantment(helper, Enchantments.MENDING);
        ItemStack bow = new ItemStack(Items.BOW);
        helper.assertValueEqual(EnchantmentUpgrader.price(player, bow, mending, ANY).orElseThrow().points(), price(helper, Enchantments.MENDING, 1), "price without experience and prerequisite");
        helper.assertTrue(EnchantmentUpgrader.rules(player.registryAccess()).conflictProblem(bow, mending, ANY).isEmpty(), "Mending conflicts with nothing");

        bow.enchant(enchantment(helper, Enchantments.INFINITY), 1);
        refuses(helper, bow, Enchantments.MENDING, ANY, Reason.MISSING_PREREQUISITE);
        helper.assertValueEqual(EnchantmentUpgrader.rules(player.registryAccess()).conflictProblem(bow, mending, ANY).orElseThrow().reason(), Reason.CONFLICT, "conflict behind the missing prerequisite");

        ItemStack mended = enchanted(helper, Enchantments.MENDING, 1);
        helper.assertTrue(EnchantmentUpgrader.price(player, mended, mending, ANY).isEmpty(), "The maximum level has a price");
        helper.succeed();
    }

    private static void upgradeTakesPaymentAndRecordsIt(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL, 500);
        long before = PlayerExperience.points(player);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);

        helper.assertValueEqual(EnchantmentUpgrader.upgrade(player, sword, sharpness, ANY), new Allowed(1, price(helper, Enchantments.SHARPNESS, 1)), "first upgrade");
        helper.assertValueEqual(EnchantmentUpgrader.upgrade(player, sword, sharpness, ANY), new Allowed(2, price(helper, Enchantments.SHARPNESS, 2)), "second upgrade");
        helper.assertValueEqual(sword.getEnchantmentLevel(sharpness), 2, "level");
        long paid = price(helper, Enchantments.SHARPNESS, 1) + price(helper, Enchantments.SHARPNESS, 2);
        helper.assertValueEqual(PlayerExperience.points(player), before - paid, "remaining points");
        helper.assertValueEqual(ledger(sword).totalPaid(Enchantments.SHARPNESS), paid, "recorded payment");
        helper.succeed();
    }

    private static void refusedUpgradeChangesNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL, 0);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        long before = PlayerExperience.points(player);

        expect(helper, EnchantmentUpgrader.upgrade(player, sword, enchantment(helper, Enchantments.LOOTING), ANY), Reason.NOT_ENOUGH_EXPERIENCE);
        helper.assertValueEqual(PlayerExperience.points(player), before, "points");
        helper.assertTrue(ItemStack.matches(sword, new ItemStack(Items.DIAMOND_SWORD)), "Item was changed");
        helper.succeed();
    }

    private static void refusalsHaveTheRightReason(GameTestHelper helper) {
        TableCapabilities basic = new TableCapabilities(1, 1, 100, false, false, Bookshelves.NOT_NEEDED, true, true);
        ItemStack sharpSword = enchanted(helper, Enchantments.SHARPNESS, 1);

        refuses(helper, sharpSword, Enchantments.VANISHING_CURSE, ANY, Reason.DISABLED);
        refuses(helper, new ItemStack(Items.DIAMOND_PICKAXE), Enchantments.SHARPNESS, ANY, Reason.NOT_APPLICABLE);
        refuses(helper, new ItemStack(Items.ENCHANTED_BOOK), Enchantments.SHARPNESS, ANY, Reason.NOT_APPLICABLE);
        refuses(helper, ItemStack.EMPTY, Enchantments.SHARPNESS, ANY, Reason.NOT_APPLICABLE);
        refuses(helper, new ItemStack(Items.DIAMOND_SWORD, 2), Enchantments.SHARPNESS, ANY, Reason.STACKED);
        refuses(helper, enchanted(helper, Enchantments.SHARPNESS, 5), Enchantments.SHARPNESS, ANY, Reason.MAX_LEVEL);
        refuses(helper, sharpSword, Enchantments.MENDING, basic, Reason.TIER_TOO_LOW);
        refuses(helper, sharpSword, Enchantments.SHARPNESS, basic, Reason.TABLE_LEVEL);
        refuses(helper, sharpSword, Enchantments.MENDING, ANY, Reason.MISSING_PREREQUISITE);
        refuses(helper, sharpSword, Enchantments.SMITE, ANY, Reason.CONFLICT);
        helper.succeed();
    }

    private static void prerequisiteUnlocksUpgrade(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL, 500);
        ItemStack sword = enchanted(helper, Enchantments.UNBREAKING, 3);
        helper.assertValueEqual(EnchantmentUpgrader.upgrade(player, sword, enchantment(helper, Enchantments.MENDING), ANY),
                new Allowed(1, price(helper, Enchantments.MENDING, 1)), "mending after unbreaking III");
        helper.succeed();
    }

    private static void conflictsCanBeBypassed(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL, 500);
        ItemStack sword = enchanted(helper, Enchantments.SHARPNESS, 1);
        TableCapabilities forbidden = new TableCapabilities(4, 255, 50, true, false, Bookshelves.NOT_NEEDED, true, true);
        Holder<Enchantment> smite = enchantment(helper, Enchantments.SMITE);

        long normalPrice = ProgressionData.of(smite).cost().pointsFor(1);
        helper.assertValueEqual(EnchantmentUpgrader.upgrade(player, sword, smite, forbidden), new Allowed(1, Math.ceilDiv(normalPrice, 2)), "smite at half price");
        helper.assertValueEqual(sword.getEnchantmentLevel(enchantment(helper, Enchantments.SHARPNESS)), 1, "sharpness");
        helper.succeed();
    }

    /** Otherwise creative mode could create items that refund experience in survival. */
    private static void creativeUpgradeIsFreeAndWorthless(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.CREATIVE, 0);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        helper.assertValueEqual(EnchantmentUpgrader.upgrade(player, sword, enchantment(helper, Enchantments.SHARPNESS), ANY), new Allowed(1, 0), "upgrade");
        helper.assertValueEqual(ledger(sword).totalPaid(Enchantments.SHARPNESS), 0L, "recorded payment");
        helper.succeed();
    }

    private static void lostLevelsLeaveTheLedger(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL, 500);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(ModDataComponents.LEDGER.get(), EnchantmentLedger.EMPTY
                .withPayment(Enchantments.SHARPNESS, 1, 5000)
                .withPayment(Enchantments.LOOTING, 1, 5000));

        EnchantmentUpgrader.upgrade(player, sword, enchantment(helper, Enchantments.SHARPNESS), ANY);
        helper.assertValueEqual(ledger(sword), EnchantmentLedger.EMPTY.withPayment(Enchantments.SHARPNESS, 1, price(helper, Enchantments.SHARPNESS, 1)), "ledger");
        helper.succeed();
    }

    /** The progress bar is a fraction, so rounding mistakes could create or destroy points. */
    private static void spendingIsExact(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL, 60);
        long expected = PlayerExperience.points(player);
        for (int cost = 0; cost <= expected; cost++) {
            PlayerExperience.spend(player, cost);
            expected -= cost;
            helper.assertValueEqual(PlayerExperience.points(player), expected, "points after spending " + cost);
        }
        PlayerExperience.spend(player, expected);
        helper.assertValueEqual(PlayerExperience.points(player), 0L, "points after spending everything");
        helper.succeed();
    }

    private static void shippedPrerequisitesCanBeMet(GameTestHelper helper) {
        helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(enchantment -> {
            for (Prerequisite prerequisite : ProgressionData.of(enchantment).requires()) {
                String name = enchantment.key().identifier() + " requires " + prerequisite;
                Holder<Enchantment> required = enchantment(helper, prerequisite.enchantment());
                helper.assertTrue(prerequisite.level() <= required.value().getMaxLevel(), "Level does not exist: " + name);
                helper.assertTrue(Enchantment.areCompatible(enchantment, required), "Conflict: " + name);
                helper.assertTrue(ProgressionData.of(required).requires().stream().noneMatch(back -> enchantment.is(back.enchantment())), "Circle: " + name);
            }
        });
        helper.succeed();
    }

    private static void commandsWork(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        long before = PlayerExperience.points(player);
        MessageRecorder chat = new MessageRecorder();
        CommandSourceStack source = player.createCommandSourceStack().withSource(chat).withPermission(PermissionSet.ALL_PERMISSIONS);
        Commands commands = helper.getLevel().getServer().getCommands();
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);

        commands.performPrefixedCommand(source, "evenmoreenchanting list");
        chat.assertReceived(helper, "Sharpness I: " + price(helper, Enchantments.SHARPNESS, 1) + " points, Tier " + ProgressionData.of(sharpness).tier());
        chat.assertReceived(helper, "Mending requires Unbreaking III");
        helper.assertValueEqual(PlayerExperience.points(player), before, "points after list");

        commands.performPrefixedCommand(source, "evenmoreenchanting upgrade minecraft:sharpness");
        chat.assertReceived(helper, "Upgraded to Sharpness I for " + price(helper, Enchantments.SHARPNESS, 1) + " experience points");
        helper.assertValueEqual(player.getMainHandItem().getEnchantmentLevel(sharpness), 1, "level");

        commands.performPrefixedCommand(source, "evenmoreenchanting upgrade minecraft:smite");
        chat.assertReceived(helper, "Smite conflicts with Sharpness");

        commands.performPrefixedCommand(source.withPermission(PermissionSet.NO_PERMISSIONS), "evenmoreenchanting upgrade minecraft:sharpness");
        helper.assertValueEqual(player.getMainHandItem().getEnchantmentLevel(sharpness), 1, "level without permission");
        helper.succeed();
    }

    /** Stands in for the chat of a player who is not really connected. */
    private static final class MessageRecorder implements CommandSource {
        private final List<String> messages = new ArrayList<>();

        void assertReceived(GameTestHelper helper, String message) {
            helper.assertTrue(messages.contains(message), "Expected \"" + message + "\" in " + messages);
        }

        @Override
        public void sendSystemMessage(Component message) {
            messages.add(message.getString());
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }

    private static void refuses(GameTestHelper helper, ItemStack item, ResourceKey<Enchantment> key, TableCapabilities table, Reason reason) {
        expect(helper, EnchantmentUpgrader.check(player(helper, GameType.SURVIVAL, 500), item, enchantment(helper, key), table), reason);
    }

    private static void expect(GameTestHelper helper, ActionResult result, Reason reason) {
        helper.assertTrue(result instanceof Refused refused && refused.reason() == reason, "Expected " + reason + ", got " + result);
        String message = ((Refused) result).message().getString();
        helper.assertFalse(message.contains("evenmoreenchanting."), "Missing translation: " + message);
    }

    private static ServerPlayer player(GameTestHelper helper, GameType mode, int level) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(mode);
        player.setExperienceLevels(level);
        return player;
    }

    private static ItemStack enchanted(GameTestHelper helper, ResourceKey<Enchantment> key, int level) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantment(helper, key), level);
        return sword;
    }

    private static EnchantmentLedger ledger(ItemStack item) {
        return item.getOrDefault(ModDataComponents.LEDGER.get(), EnchantmentLedger.EMPTY);
    }
}

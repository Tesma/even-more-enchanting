package io.github.tesma.evenmoreenchanting.gametest;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentDescriptions;
import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentProgression;
import io.github.tesma.evenmoreenchanting.core.progression.LevelCost;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.tree.RuneCircle;
import io.github.tesma.evenmoreenchanting.core.tree.TreeNode;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import io.github.tesma.evenmoreenchanting.core.xp.ExperienceMath;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.ModDataComponents;
import io.github.tesma.evenmoreenchanting.neoforge.ProgressionData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;

/** Tests of the data and registration the rest of the mod relies on. */
final class CoreGameTests {
    static final Map<String, Consumer<GameTestHelper>> TESTS = Map.of(
            "xp_curve_matches_player", CoreGameTests::xpCurveMatchesPlayer,
            "ledger_is_saved_with_item", CoreGameTests::ledgerIsSavedWithItem,
            "data_map_is_loaded", CoreGameTests::dataMapIsLoaded,
            "unconfigured_enchantment_uses_fallback", CoreGameTests::unconfiguredEnchantmentUsesFallback,
            "curses_are_disabled", CoreGameTests::cursesAreDisabled,
            "every_enchantment_is_explained", CoreGameTests::everyEnchantmentIsExplained,
            "tree_follows_prerequisites", CoreGameTests::treeFollowsPrerequisites,
            "tree_of_every_item_is_readable", CoreGameTests::treeOfEveryItemIsReadable);

    private CoreGameTests() {}

    private static void xpCurveMatchesPlayer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int level = 0; level <= 100; level++) {
            player.experienceLevel = level;
            helper.assertValueEqual(ExperienceMath.pointsToNextLevel(level), (long) player.getXpNeededForNextLevel(), "level " + level);
        }
        helper.succeed();
    }

    private static void ledgerIsSavedWithItem(GameTestHelper helper) {
        ResourceKey<Enchantment> removed = ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse("removedmod:gone"));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(ModDataComponents.LEDGER.get(), EnchantmentLedger.EMPTY
                .withPayment(Enchantments.SHARPNESS, 1, 50)
                .withPayment(removed, 2, 7));

        RegistryOps<JsonElement> ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        JsonElement saved = ItemStack.CODEC.encodeStart(ops, sword).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        helper.assertTrue(ItemStack.matches(sword, loaded), "Item changed after saving and loading: " + saved);
        helper.succeed();
    }

    /** Checks no prices, because those are meant to be rebalanced. */
    private static void dataMapIsLoaded(GameTestHelper helper) {
        helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .filter(enchantment -> enchantment.key().identifier().getNamespace().equals("minecraft") && !enchantment.is(EnchantmentTags.CURSE))
                .forEach(enchantment -> helper.assertTrue(enchantment.getData(ProgressionData.DATA_MAP) != null, "No price for " + enchantment.key().identifier()));
        helper.succeed();
    }

    private static void unconfiguredEnchantmentUsesFallback(GameTestHelper helper) {
        helper.assertValueEqual(EnchantmentProgression.fallback(enchantment(helper, Enchantments.LOOTING), 50),
                new EnchantmentProgression(1, new LevelCost(200, 200), true, List.of(), List.of(), List.of(), Optional.empty()), "looting");
        helper.assertValueEqual(EnchantmentProgression.fallback(enchantment(helper, Enchantments.SOUL_SPEED), 50).tier(), 2, "treasure tier");
        helper.succeed();
    }

    private static void cursesAreDisabled(GameTestHelper helper) {
        helper.assertFalse(ProgressionData.of(enchantment(helper, Enchantments.VANISHING_CURSE)).enabled(), "Curse is for sale");
        helper.succeed();
    }

    private static void everyEnchantmentIsExplained(GameTestHelper helper) {
        helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .filter(enchantment -> List.of("minecraft", EvenMoreEnchanting.MOD_ID).contains(enchantment.key().identifier().getNamespace()))
                .forEach(enchantment -> helper.assertTrue(EnchantmentDescriptions.of(enchantment).isPresent(), "No description for " + enchantment.key().identifier()));
        helper.succeed();
    }

    private static void treeFollowsPrerequisites(GameTestHelper helper) {
        UpgradeRules rules = EnchantmentUpgrader.rules(helper.getLevel().registryAccess());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        int branches = 0;
        for (Item item : List.of(Items.DIAMOND_PICKAXE, Items.BOW, Items.CROSSBOW, Items.TRIDENT, Items.DIAMOND_SWORD)) {
            ItemStack stack = new ItemStack(item);
            List<Holder<Enchantment>> offered = EnchantmentUpgrader.offers(player, stack, TableCapabilities.UNRESTRICTED).stream().map(Offer::enchantment).toList();
            List<TreeNode<Holder<Enchantment>>> tree = TreeNode.arrange(offered, (enchantment, other) ->
                    rules.requirements(stack, enchantment).stream().anyMatch(requirement -> requirement.enchantment().equals(other)));
            helper.assertValueEqual(tree.size(), offered.size(), "entries for " + item);
            for (TreeNode<Holder<Enchantment>> node : tree) {
                boolean needsNothing = rules.requirements(stack, node.value()).isEmpty();
                helper.assertValueEqual(node.isRoot(), needsNothing, node.value().getRegisteredName() + " starts a branch");
                branches += needsNothing ? 0 : 1;
            }
        }
        helper.assertTrue(branches > 0, "No enchantment needs another one");
        helper.succeed();
    }

    /** No two enchantments may overlap, and no line may run through an enchantment it does not belong to. */
    private static void treeOfEveryItemIsReadable(GameTestHelper helper) {
        UpgradeRules rules = EnchantmentUpgrader.rules(helper.getLevel().registryAccess());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        int checked = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            List<Offer> offers = EnchantmentUpgrader.offers(player, stack, TableCapabilities.UNRESTRICTED);
            List<TreeNode<Offer>> tree = TreeNode.arrange(offers, (offer, other) -> rules.requirements(stack, offer.enchantment()).stream()
                    .anyMatch(requirement -> requirement.enchantment().equals(other.enchantment())));
            List<RuneCircle.Place> places = RuneCircle.arrange(tree).places();
            for (int i = 0; i < places.size(); i++) {
                RuneCircle.Place from = tree.get(i).isRoot() ? new RuneCircle.Place(0, 0) : places.get(tree.get(i).parent());
                for (int j = 0; j < places.size(); j++) {
                    if (j != i && j != tree.get(i).parent()) {
                        double gap = distanceToLine(places.get(j), from, places.get(i));
                        helper.assertTrue(gap > 16, tree.get(j).value().enchantment().getRegisteredName() + " is only " + gap + " from the line to "
                                + tree.get(i).value().enchantment().getRegisteredName() + " on " + item);
                        checked++;
                    }
                }
            }
        }
        helper.assertTrue(checked > 0, "No item has several enchantments");
        helper.succeed();
    }

    /** Includes both ends, so this also finds enchantments that overlap. */
    private static double distanceToLine(RuneCircle.Place point, RuneCircle.Place from, RuneCircle.Place to) {
        double lengthX = to.x() - from.x();
        double lengthY = to.y() - from.y();
        double along = Math.clamp(((point.x() - from.x()) * lengthX + (point.y() - from.y()) * lengthY) / (lengthX * lengthX + lengthY * lengthY), 0.0, 1.0);
        return Math.hypot(from.x() + along * lengthX - point.x(), from.y() + along * lengthY - point.y());
    }

    static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().getOrThrow(key);
    }

    /** The normal price of one level, from the shipped data. */
    static long price(GameTestHelper helper, ResourceKey<Enchantment> key, int level) {
        return ProgressionData.of(enchantment(helper, key)).cost().pointsFor(level);
    }
}

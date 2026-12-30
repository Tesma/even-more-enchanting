package io.github.tesma.evenmoreenchanting.gametest;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentProgression;
import io.github.tesma.evenmoreenchanting.core.progression.LevelCost;
import io.github.tesma.evenmoreenchanting.core.xp.ExperienceMath;
import io.github.tesma.evenmoreenchanting.neoforge.ModDataComponents;
import io.github.tesma.evenmoreenchanting.neoforge.ProgressionData;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.player.Player;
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
            "curses_are_disabled", CoreGameTests::cursesAreDisabled);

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
                new EnchantmentProgression(1, new LevelCost(200, 200), true, List.of(), List.of(), List.of()), "looting");
        helper.assertValueEqual(EnchantmentProgression.fallback(enchantment(helper, Enchantments.SOUL_SPEED), 50).tier(), 2, "treasure tier");
        helper.succeed();
    }

    private static void cursesAreDisabled(GameTestHelper helper) {
        helper.assertFalse(ProgressionData.of(enchantment(helper, Enchantments.VANISHING_CURSE)).enabled(), "Curse is for sale");
        helper.succeed();
    }

    static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().getOrThrow(key);
    }

    /** The normal price of one level, from the shipped data. */
    static long price(GameTestHelper helper, ResourceKey<Enchantment> key, int level) {
        return ProgressionData.of(enchantment(helper, key)).cost().pointsFor(level);
    }
}

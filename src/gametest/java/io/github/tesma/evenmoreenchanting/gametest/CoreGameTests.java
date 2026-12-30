package io.github.tesma.evenmoreenchanting.gametest;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentProgression;
import io.github.tesma.evenmoreenchanting.core.progression.LevelCost;
import io.github.tesma.evenmoreenchanting.core.xp.ExperienceMath;
import io.github.tesma.evenmoreenchanting.neoforge.ModDataComponents;
import io.github.tesma.evenmoreenchanting.neoforge.ProgressionData;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Tests that need a running game. Not part of the released mod. Run with {@code gradlew runGameTestServer}. */
@EventBusSubscriber(modid = EvenMoreEnchanting.MOD_ID)
public final class CoreGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final int MAX_TICKS = 20;

    private static final Map<String, Consumer<GameTestHelper>> TESTS = Map.of(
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

    private static void dataMapIsLoaded(GameTestHelper helper) {
        helper.assertValueEqual(ProgressionData.of(enchantment(helper, Enchantments.MENDING)),
                new EnchantmentProgression(3, new LevelCost(1000, 0), true), "mending");
        helper.succeed();
    }

    private static void unconfiguredEnchantmentUsesFallback(GameTestHelper helper) {
        helper.assertValueEqual(ProgressionData.of(enchantment(helper, Enchantments.SHARPNESS)),
                new EnchantmentProgression(1, new LevelCost(50, 50), true), "sharpness");
        helper.succeed();
    }

    private static void cursesAreDisabled(GameTestHelper helper) {
        helper.assertFalse(ProgressionData.of(enchantment(helper, Enchantments.VANISHING_CURSE)).enabled(), "Curse is for sale");
        helper.succeed();
    }

    private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().getOrThrow(key);
    }

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, functions -> TESTS.forEach((name, test) -> functions.register(id(name), test)));
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"));
        TESTS.keySet().forEach(name -> event.registerTest(id(name), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                new TestData<>(environment, EMPTY_STRUCTURE, MAX_TICKS, 0, true))));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, path);
    }
}

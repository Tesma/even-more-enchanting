package io.github.tesma.evenmoreenchanting.gametest;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers the tests that need a running game. Not part of the released mod. Run with {@code gradlew runGameTestServer}. */
@EventBusSubscriber(modid = EvenMoreEnchanting.MOD_ID)
final class GameTestRegistration {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final int MAX_TICKS = 100;

    private GameTestRegistration() {}

    private static Map<String, Consumer<GameTestHelper>> allTests() {
        Map<String, Consumer<GameTestHelper>> tests = new HashMap<>(CoreGameTests.TESTS);
        tests.putAll(UpgradeGameTests.TESTS);
        tests.putAll(TableGameTests.TESTS);
        tests.putAll(TransferGameTests.TESTS);
        tests.putAll(NewEnchantmentGameTests.TESTS);
        tests.putAll(WornEnchantmentGameTests.TESTS);
        tests.putAll(CleansingGameTests.TESTS);
        return tests;
    }

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, functions -> allTests().forEach((name, test) -> functions.register(id(name), test)));
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"));
        allTests().keySet().forEach(name -> event.registerTest(id(name), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                new TestData<>(environment, EMPTY_STRUCTURE, MAX_TICKS, 0, true))));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, path);
    }
}

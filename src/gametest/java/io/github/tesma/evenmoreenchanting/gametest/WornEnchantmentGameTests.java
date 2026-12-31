package io.github.tesma.evenmoreenchanting.gametest;

import static io.github.tesma.evenmoreenchanting.gametest.CoreGameTests.enchantment;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/** Tests of the enchantments that work while an item is worn or held. */
final class WornEnchantmentGameTests {
    private static final ResourceKey<Enchantment> BLADE_KNOWLEDGE = key("blade_knowledge");
    private static final ResourceKey<Enchantment> HANDLING = key("handling");
    private static final ResourceKey<Enchantment> NIGHT_VISION = key("night_vision");
    private static final ResourceKey<Enchantment> AQUA_INFINITY = key("aqua_infinity");
    private static final ResourceKey<Enchantment> WINGS = key("wings");
    private static final ResourceKey<Enchantment> DOLPHINISM = key("dolphinism");

    static final Map<String, Consumer<GameTestHelper>> TESTS = Map.of(
            "new_enchantments_fit_the_right_items", WornEnchantmentGameTests::fitTheRightItems,
            "aqua_infinity_needs_both_enchantments", WornEnchantmentGameTests::aquaInfinityNeedsBothEnchantments,
            "blade_knowledge_gives_more_experience", WornEnchantmentGameTests::bladeKnowledgeGivesMoreExperience,
            "handling_and_dolphinism_make_faster", WornEnchantmentGameTests::handlingAndDolphinismMakeFaster,
            "night_vision_lasts_while_worn", WornEnchantmentGameTests::nightVisionLastsWhileWorn,
            "night_vision_leaves_potions_alone", WornEnchantmentGameTests::nightVisionLeavesPotionsAlone,
            "aqua_infinity_prevents_drowning", WornEnchantmentGameTests::aquaInfinityPreventsDrowning,
            "wings_allow_flying_while_worn", WornEnchantmentGameTests::wingsAllowFlyingWhileWorn,
            "ricochet_works_between_players", WornEnchantmentGameTests::ricochetWorksBetweenPlayers);

    private WornEnchantmentGameTests() {}

    private static void fitTheRightItems(GameTestHelper helper) {
        Map<ResourceKey<Enchantment>, List<Item>> fitting = Map.of(
                BLADE_KNOWLEDGE, List.of(Items.DIAMOND_SWORD),
                HANDLING, List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE),
                NIGHT_VISION, List.of(Items.DIAMOND_HELMET),
                AQUA_INFINITY, List.of(Items.DIAMOND_HELMET),
                WINGS, List.of(Items.DIAMOND_CHESTPLATE),
                DOLPHINISM, List.of(Items.DIAMOND_BOOTS));
        List<Item> items = List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.DIAMOND_PICKAXE, Items.DIAMOND_HELMET,
                Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.BOW);
        fitting.forEach((key, expected) -> {
            for (Item item : items) {
                helper.assertValueEqual(new ItemStack(item).supportsEnchantment(enchantment(helper, key)), expected.contains(item), key.identifier() + " on " + item);
            }
        });
        helper.succeed();
    }

    private static void aquaInfinityNeedsBothEnchantments(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setExperienceLevels(500);
        ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
        for (ResourceKey<Enchantment> required : List.of(Enchantments.AQUA_AFFINITY, Enchantments.RESPIRATION)) {
            ActionResult result = EnchantmentUpgrader.check(player, helmet, enchantment(helper, AQUA_INFINITY), TableCapabilities.UNRESTRICTED);
            helper.assertTrue(result instanceof Refused refused && refused.reason() == Reason.MISSING_PREREQUISITE, "Without " + required.identifier() + ": " + result);
            helmet.enchant(enchantment(helper, required), enchantment(helper, required).value().getMaxLevel());
        }
        ActionResult result = EnchantmentUpgrader.check(player, helmet, enchantment(helper, AQUA_INFINITY), TableCapabilities.UNRESTRICTED);
        helper.assertTrue(result instanceof Allowed, "With both: " + result);
        helper.succeed();
    }

    private static void bladeKnowledgeGivesMoreExperience(GameTestHelper helper) {
        Mob killer = helper.spawnWithNoFreeWill(EntityTypes.HUSK, BlockPos.ZERO);
        for (int level = 0; level <= 3; level++) {
            killer.setItemSlot(EquipmentSlot.MAINHAND, enchanted(helper, Items.DIAMOND_SWORD, BLADE_KNOWLEDGE, level));
            helper.assertValueEqual(EnchantmentHelper.processMobExperience(helper.getLevel(), killer, killer, 100), 100 + 25 * level, "experience at level " + level);
        }
        helper.succeed();
    }

    private static void handlingAndDolphinismMakeFaster(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
        tick(player);
        double attackSpeed = player.getAttributeValue(Attributes.ATTACK_SPEED);
        double swimSpeed = player.getAttributeValue(NeoForgeMod.SWIM_SPEED);
        float delay = player.getCurrentItemAttackStrengthDelay();
        for (int level = 1; level <= 2; level++) {
            player.setItemSlot(EquipmentSlot.MAINHAND, enchanted(helper, Items.DIAMOND_AXE, HANDLING, level));
            player.setItemSlot(EquipmentSlot.FEET, enchanted(helper, Items.DIAMOND_BOOTS, DOLPHINISM, level));
            tick(player);
            assertClose(helper, player.getAttributeValue(Attributes.ATTACK_SPEED), attackSpeed * (1 + 0.15 * level), "attack speed");
            assertClose(helper, player.getAttributeValue(NeoForgeMod.SWIM_SPEED), swimSpeed + 0.4 * level, "swim speed");
            helper.assertTrue(player.getCurrentItemAttackStrengthDelay() < delay, "The wait between attacks did not get shorter");
        }
        leave(helper, player);
        helper.succeed();
    }

    private static void nightVisionLastsWhileWorn(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setItemSlot(EquipmentSlot.HEAD, enchanted(helper, Items.DIAMOND_HELMET, NIGHT_VISION, 1));
        tick(player);
        helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "No night vision after putting it on");
        player.removeAllEffects();
        // Longer than one renewal lasts. Below 200 ticks, night vision flickers.
        for (int tick = 0; tick < 1500; tick++) {
            tick(player);
            MobEffectInstance effect = player.getEffect(MobEffects.NIGHT_VISION);
            helper.assertTrue(tick < 20 || effect != null && effect.getDuration() > 200, "Night vision fades at tick " + tick + ": " + effect);
        }
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        tick(player);
        helper.assertFalse(player.hasEffect(MobEffects.NIGHT_VISION), "Night vision stays without the enchantment");
        leave(helper, player);
        helper.succeed();
    }

    private static void nightVisionLeavesPotionsAlone(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 3600));
        player.setItemSlot(EquipmentSlot.HEAD, enchanted(helper, Items.DIAMOND_HELMET, NIGHT_VISION, 1));
        for (int tick = 0; tick < 50; tick++) {
            tick(player);
        }
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        tick(player);
        MobEffectInstance potion = player.getEffect(MobEffects.NIGHT_VISION);
        helper.assertTrue(potion != null && potion.isVisible() && potion.getDuration() > 3000, "The potion was changed: " + potion);
        leave(helper, player);
        helper.succeed();
    }

    private static void aquaInfinityPreventsDrowning(GameTestHelper helper) {
        Mob enchantedCow = drowningCow(helper, 0, enchanted(helper, Items.DIAMOND_HELMET, AQUA_INFINITY, 1));
        Mob normalCow = drowningCow(helper, 3, new ItemStack(Items.DIAMOND_HELMET));
        BlockPos[] places = {enchantedCow.blockPosition(), normalCow.blockPosition()};
        RunningChunks.start(helper, places).thenExecuteAfter(60, () -> {
            helper.assertTrue(normalCow.getHealth() < normalCow.getMaxHealth(), "The cow without the enchantment did not drown");
            helper.assertValueEqual(enchantedCow.getHealth(), enchantedCow.getMaxHealth(), "health with the enchantment");
            helper.assertTrue(enchantedCow.getAirSupply() > 0, "Has no air");
            RunningChunks.release(helper, places);
        }).thenSucceed();
    }

    /** A cow in a glass box full of water, almost out of air. */
    private static Mob drowningCow(GameTestHelper helper, int x, ItemStack helmet) {
        for (BlockPos pos : BlockPos.betweenClosed(x, 1, 0, x + 2, 5, 2)) {
            boolean inside = pos.getX() == x + 1 && pos.getZ() == 1 && pos.getY() > 1 && pos.getY() < 5;
            helper.setBlock(pos, inside ? Blocks.WATER : Blocks.GLASS);
        }
        Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(x + 1, 2, 1));
        cow.setItemSlot(EquipmentSlot.HEAD, helmet);
        cow.setAirSupply(10);
        return cow;
    }

    private static void wingsAllowFlyingWhileWorn(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        tick(player);
        helper.assertFalse(player.mayFly(), "Can fly without the enchantment");
        player.setItemSlot(EquipmentSlot.CHEST, enchanted(helper, Items.DIAMOND_CHESTPLATE, WINGS, 1));
        tick(player);
        helper.assertTrue(player.mayFly(), "Cannot fly");
        player.getAbilities().flying = true;
        tick(player);
        helper.assertTrue(player.getAbilities().flying, "Stopped flying");
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        tick(player);
        tick(player);
        helper.assertFalse(player.mayFly() || player.getAbilities().flying, "Still flies after taking it off");
        leave(helper, player);
        helper.succeed();
    }

    private static void ricochetWorksBetweenPlayers(GameTestHelper helper) {
        ServerPlayer blocker = player(helper);
        ServerPlayer attacker = player(helper);
        attacker.snapTo(blocker.position().add(0, 0, 2), 180, 0);
        for (int level = 0; level <= 1; level++) {
            blocker.setItemSlot(EquipmentSlot.MAINHAND, enchanted(helper, Items.SHIELD, key("ricochet"), level));
            blocker.startUsingItem(InteractionHand.MAIN_HAND);
            attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            // Long enough to raise the shield, and for the attack to reach its full strength.
            for (int tick = 0; tick < 30; tick++) {
                tick(blocker);
                tick(attacker);
            }
            attacker.attack(blocker);
            helper.assertValueEqual(blocker.getHealth(), blocker.getMaxHealth(), "health of the blocker");
            helper.assertValueEqual(attacker.getHealth() < attacker.getMaxHealth(), level > 0, "attacker was hurt with Ricochet " + level);
        }
        leave(helper, blocker);
        leave(helper, attacker);
        helper.succeed();
    }

    /** The game only updates players who are connected, so the tests do it. */
    private static void tick(ServerPlayer player) {
        player.tickCount++;
        player.doTick();
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        // New players look in a random direction, and a shield only blocks what is in front.
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(BlockPos.ZERO).above(60)), 0, 0);
        player.setYHeadRot(0);
        player.connection.markClientLoaded();
        return player;
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void assertClose(GameTestHelper helper, double actual, double expected, String name) {
        helper.assertTrue(Math.abs(actual - expected) < 0.001, "Expected " + name + " to be " + expected + ", was " + actual);
    }

    private static ItemStack enchanted(GameTestHelper helper, Item item, ResourceKey<Enchantment> key, int level) {
        ItemStack stack = new ItemStack(item);
        if (level > 0) {
            stack.enchant(enchantment(helper, key), level);
        }
        return stack;
    }

    private static ResourceKey<Enchantment> key(String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, name));
    }
}

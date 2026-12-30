package io.github.tesma.evenmoreenchanting.gametest;

import static io.github.tesma.evenmoreenchanting.gametest.CoreGameTests.enchantment;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import io.github.tesma.evenmoreenchanting.core.table.Bookshelves;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentTransfers;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.ProgressionData;
import io.github.tesma.evenmoreenchanting.neoforge.config.ProgressionConfig;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Tests of Ricochet, Vampirism, Auto Smelter and Indestructible, and of the rules added for them. */
final class NewEnchantmentGameTests {
    private static final ResourceKey<Enchantment> RICOCHET = key("ricochet");
    private static final ResourceKey<Enchantment> VAMPIRISM = key("vampirism");
    private static final ResourceKey<Enchantment> AUTO_SMELTER = key("auto_smelter");
    private static final ResourceKey<Enchantment> INDESTRUCTIBLE = key("indestructible");

    private static final TableCapabilities FORBIDDEN = new TableCapabilities(4, 255, 100, true, false, Bookshelves.NOT_NEEDED, true, true);
    private static final TableCapabilities NO_LIMITS = new TableCapabilities(4, 255, 100, true, true, Bookshelves.NOT_NEEDED, true, true);

    static final Map<String, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
            Map.entry("hard_conflicts_block_every_table", NewEnchantmentGameTests::hardConflictsBlockEveryTable),
            Map.entry("item_cost_is_taken_once", NewEnchantmentGameTests::itemCostIsTakenOnce),
            Map.entry("transfer_item_can_be_configured", NewEnchantmentGameTests::transferItemCanBeConfigured),
            Map.entry("indestructible_prevents_wear", NewEnchantmentGameTests::indestructiblePreventsWear),
            Map.entry("vampirism_heals_part_of_damage", NewEnchantmentGameTests::vampirismHealsPartOfDamage),
            Map.entry("vampirism_ignores_overkill_and_thorns", NewEnchantmentGameTests::vampirismIgnoresOverkillAndThorns),
            Map.entry("auto_smelter_uses_furnace_recipes", NewEnchantmentGameTests::autoSmelterUsesFurnaceRecipes),
            Map.entry("ricochet_returns_melee_damage", NewEnchantmentGameTests::ricochetReturnsMeleeDamage),
            Map.entry("ricochet_returns_tridents", helper -> ricochetReturnsTridents(helper, false)),
            Map.entry("ricochet_returns_loyalty_tridents", helper -> ricochetReturnsTridents(helper, true)),
            Map.entry("returned_projectiles_stay_uncollectable", NewEnchantmentGameTests::returnedProjectilesStayUncollectable),
            Map.entry("ricochet_returns_arrows_once", NewEnchantmentGameTests::ricochetReturnsArrowsOnce));

    private static final int ROW_LENGTH = 9;
    /** Tests run next to each other, so one that ends must not stop a chunk that another one still needs. */
    private static final Map<ChunkPos, Integer> CHUNK_USERS = new HashMap<>();

    private NewEnchantmentGameTests() {}

    private static void hardConflictsBlockEveryTable(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (ResourceKey<Enchantment> other : List.of(AUTO_SMELTER, Enchantments.FORTUNE)) {
            // Both orders, because only Silk Touch lists the conflict.
            refuses(helper, player, pickaxe(helper, Enchantments.SILK_TOUCH, Enchantments.EFFICIENCY), other, FORBIDDEN, Reason.HARD_CONFLICT);
            refuses(helper, player, pickaxe(helper, other, Enchantments.EFFICIENCY), Enchantments.SILK_TOUCH, FORBIDDEN, Reason.HARD_CONFLICT);
            ActionResult allowed = EnchantmentUpgrader.upgrade(player, pickaxe(helper, Enchantments.SILK_TOUCH, Enchantments.EFFICIENCY), enchantment(helper, other), NO_LIMITS);
            helper.assertTrue(allowed instanceof Allowed, "Still blocked after turning it off: " + allowed);
        }
        ActionResult moved = EnchantmentTransfers.transfer(player, pickaxe(helper, AUTO_SMELTER), pickaxe(helper, Enchantments.SILK_TOUCH),
                enchantment(helper, AUTO_SMELTER), FORBIDDEN);
        helper.assertTrue(moved instanceof Refused refused && refused.reason() == Reason.HARD_CONFLICT, "Transfer: " + moved);

        ActionResult both = EnchantmentUpgrader.upgrade(player, pickaxe(helper, Enchantments.FORTUNE), enchantment(helper, AUTO_SMELTER), FORBIDDEN);
        helper.assertTrue(both instanceof Allowed, "Fortune and Auto Smelter belong together: " + both);
        helper.succeed();
    }

    private static void itemCostIsTakenOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        List<ItemCost> costs = ProgressionData.of(enchantment(helper, INDESTRUCTIBLE)).items();
        helper.assertFalse(costs.isEmpty(), "Indestructible costs no item");
        refuses(helper, player, sword, INDESTRUCTIBLE, FORBIDDEN, Reason.MISSING_ITEMS);

        ItemCost cost = costs.getFirst();
        player.getInventory().setItem(5, new ItemStack(cost.item(), cost.count() + 2));
        ActionResult result = EnchantmentUpgrader.upgrade(player, sword, enchantment(helper, INDESTRUCTIBLE), FORBIDDEN);
        helper.assertTrue(result instanceof Allowed, "Refused: " + result);
        helper.assertValueEqual(player.getInventory().countItem(cost.item()), 2, "items left");

        EnchantmentTransfers.recover(player, sword, enchantment(helper, INDESTRUCTIBLE), FORBIDDEN);
        helper.assertValueEqual(player.getInventory().countItem(cost.item()), 2, "items after recovery");
        helper.succeed();
    }

    private static void transferItemCanBeConfigured(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack source = pickaxe(helper, AUTO_SMELTER);
        ItemStack target = new ItemStack(Items.IRON_PICKAXE);
        ModConfigSpec.ConfigValue<String> item = ProgressionConfig.SPEC.getValues().get("transfer_and_recovery.transfer_item");
        ModConfigSpec.ConfigValue<Integer> count = ProgressionConfig.SPEC.getValues().get("transfer_and_recovery.transfer_item_count");
        String oldItem = item.get();
        int oldCount = count.get();
        try {
            item.set("minecraft:diamond");
            count.set(2);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND));
            ActionResult refused = EnchantmentTransfers.transfer(player, source, target, enchantment(helper, AUTO_SMELTER), FORBIDDEN);
            helper.assertTrue(refused instanceof Refused result && result.reason() == Reason.MISSING_ITEMS, "One diamond was enough: " + refused);
            // Spread over two slots.
            player.getInventory().setItem(7, new ItemStack(Items.DIAMOND, 4));
            ActionResult moved = EnchantmentTransfers.transfer(player, source, target, enchantment(helper, AUTO_SMELTER), FORBIDDEN);
            helper.assertTrue(moved instanceof Allowed, "Refused: " + moved);
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 3, "diamonds left");
        } finally {
            item.set(oldItem);
            count.set(oldCount);
        }
        helper.succeed();
    }

    private static void indestructiblePreventsWear(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (Item item : List.of(Items.WOODEN_SWORD, Items.GOLDEN_HELMET, Items.ELYTRA, Items.FISHING_ROD)) {
            ItemStack protectedItem = enchanted(helper, item, INDESTRUCTIBLE, 1);
            ItemStack normalItem = new ItemStack(item);
            protectedItem.hurtAndBreak(10_000, helper.getLevel(), player, broken -> {});
            normalItem.hurtAndBreak(1, helper.getLevel(), player, broken -> {});
            helper.assertValueEqual(protectedItem.getDamageValue(), 0, "damage of " + item);
            helper.assertValueEqual(normalItem.getDamageValue(), 1, "damage of a normal " + item);
        }
        helper.succeed();
    }

    private static void vampirismHealsPartOfDamage(GameTestHelper helper) {
        for (int level = 1; level <= 3; level++) {
            Mob attacker = mob(helper, EntityTypes.HUSK, 0);
            Mob target = mob(helper, EntityTypes.IRON_GOLEM, 2);
            attacker.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.DIAMOND_SWORD, VAMPIRISM, level));
            attacker.setHealth(5);
            target.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 20);
            float lost = target.getMaxHealth() - target.getHealth();
            helper.assertTrue(lost > 0, "No damage was dealt");
            assertClose(helper, attacker.getHealth(), 5 + lost * 0.05F * level, "health at level " + level);
            attacker.discard();
            target.discard();
        }
        helper.succeed();
    }

    private static void vampirismIgnoresOverkillAndThorns(GameTestHelper helper) {
        Mob attacker = mob(helper, EntityTypes.HUSK, 0);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.DIAMOND_SWORD, VAMPIRISM, 3));
        attacker.setHealth(5);

        Mob golem = mob(helper, EntityTypes.IRON_GOLEM, 2);
        golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().thorns(attacker), 20);
        helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "Thorns did no damage");
        assertClose(helper, attacker.getHealth(), 5, "health after thorns damage");

        Mob weak = mob(helper, EntityTypes.IRON_GOLEM, 4);
        weak.setHealth(2);
        weak.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 1000);
        assertClose(helper, attacker.getHealth(), 5 + 2 * 0.15F, "health after overkill");
        helper.succeed();
    }

    private static void autoSmelterUsesFurnaceRecipes(GameTestHelper helper) {
        ItemStack smelter = pickaxe(helper, AUTO_SMELTER);
        helper.assertValueEqual(mine(helper, Blocks.IRON_ORE, smelter), Map.of(Items.IRON_INGOT, 1), "iron ore");
        helper.assertValueEqual(mine(helper, Blocks.STONE, smelter), Map.of(Items.STONE, 1), "stone");
        helper.assertValueEqual(mine(helper, Blocks.DIAMOND_ORE, smelter), Map.of(Items.DIAMOND, 1), "diamond ore");
        helper.assertValueEqual(mine(helper, Blocks.IRON_ORE, new ItemStack(Items.DIAMOND_PICKAXE)), Map.of(Items.RAW_IRON, 1), "without the enchantment");

        smelter.enchant(enchantment(helper, Enchantments.FORTUNE), 3);
        int ingots = 0;
        for (int i = 0; i < 100; i++) {
            Map<Item, Integer> drops = mine(helper, Blocks.IRON_ORE, smelter);
            helper.assertValueEqual(drops.keySet(), Set.of(Items.IRON_INGOT), "drops with Fortune");
            ingots += drops.get(Items.IRON_INGOT);
        }
        // Fortune III gives 2.2 on average, and never fewer than 1.
        helper.assertTrue(ingots > 130, "Fortune had no effect: " + ingots + " ingots from 100 ores");
        helper.succeed();
    }

    /** Breaks a block with a tool and returns what it dropped. */
    private static Map<Item, Integer> mine(GameTestHelper helper, Block block, ItemStack tool) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = pos(helper, 0);
        Block.dropResources(block.defaultBlockState(), level, pos, null, null, tool);
        Map<Item, Integer> drops = new HashMap<>();
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))) {
            drops.merge(drop.getItem().getItem(), drop.getItem().getCount(), Integer::sum);
            drop.discard();
        }
        return drops;
    }

    private static void ricochetReturnsMeleeDamage(GameTestHelper helper) {
        Mob blocker = blocker(helper, true);
        Mob attacker = mob(helper, EntityTypes.IRON_GOLEM, 2);
        Mob normalBlocker = blocker(helper, false);
        Mob otherAttacker = mob(helper, EntityTypes.IRON_GOLEM, 2);
        helper.runAfterDelay(10, () -> {
            hit(helper, attacker, blocker);
            helper.assertValueEqual(blocker.getHealth(), blocker.getMaxHealth(), "health of the blocker");
            assertClose(helper, attacker.getHealth(), attacker.getMaxHealth() - 8 * 0.25F, "health of the attacker");
            hit(helper, otherAttacker, normalBlocker);
            helper.assertValueEqual(otherAttacker.getHealth(), otherAttacker.getMaxHealth(), "health without the enchantment");
            helper.succeed();
        });
    }

    private static void hit(GameTestHelper helper, LivingEntity attacker, LivingEntity target) {
        target.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 8);
    }

    private static void ricochetReturnsArrowsOnce(GameTestHelper helper) {
        setRowLoaded(helper, true);
        Mob blocker = blocker(helper, true);
        Mob shooter = mob(helper, EntityTypes.IRON_GOLEM, 7);
        Arrow arrow = new Arrow(helper.getLevel(), shooter, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        throwThenCheck(helper, arrow, shooter, blocker, () -> {
            helper.assertValueEqual(blocker.getHealth(), blocker.getMaxHealth(), "health of the blocker");
            helper.assertTrue(shooter.getHealth() < shooter.getMaxHealth(), "The arrow did not hit its shooter; it is at " + arrow.position()
                    + ", shooter at " + shooter.position() + ", blocker at " + blocker.position());
            helper.assertTrue(arrow.getOwner() == blocker, "The arrow still belongs to its shooter");
            helper.assertTrue(arrow.entityTags().stream().anyMatch(tag -> tag.startsWith(EvenMoreEnchanting.MOD_ID)), "The arrow could be returned again");
        });
    }

    private static void ricochetReturnsTridents(GameTestHelper helper, boolean loyalty) {
        setRowLoaded(helper, true);
        Mob blocker = blocker(helper, true);
        Mob shooter = mob(helper, EntityTypes.IRON_GOLEM, 7);
        ItemStack item = loyalty ? enchanted(helper, Items.TRIDENT, Enchantments.LOYALTY, 3) : new ItemStack(Items.TRIDENT);
        ThrownTrident trident = new ThrownTrident(helper.getLevel(), shooter, item);
        throwThenCheck(helper, trident, shooter, blocker, () -> {
            helper.assertValueEqual(blocker.getHealth(), blocker.getMaxHealth(), "health of the blocker");
            helper.assertTrue(shooter.getHealth() < shooter.getMaxHealth(), "The trident did not hit its thrower");
            int tridents = helper.getLevel().getEntitiesOfClass(ThrownTrident.class, blocker.getBoundingBox().inflate(12, 80, 3)).size();
            helper.assertTrue(tridents <= 1, "The trident was duplicated");
        });
    }

    /** A player blocks, because only players make projectiles collectable. */
    private static void returnedProjectilesStayUncollectable(GameTestHelper helper) {
        setRowLoaded(helper, true);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        player.snapTo(Vec3.atBottomCenterOf(pos(helper, 0)), -90, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.SHIELD, RICOCHET, 1));
        Mob shooter = mob(helper, EntityTypes.IRON_GOLEM, 7);
        ThrownTrident trident = new ThrownTrident(helper.getLevel(), shooter, new ItemStack(Items.TRIDENT));
        helper.assertTrue(trident.pickup == AbstractArrow.Pickup.DISALLOWED, "Tridents of mobs are collectable in this version");
        trident.addTag("trident_under_test");
        trident.setPos(shooter.getEyePosition().add(-2, 0, 0));
        trident.setOwner(shooter);
        AtomicBoolean seen = new AtomicBoolean();
        // Test players have no real connection, which would normally report that the game has loaded and update them.
        player.connection.markClientLoaded();
        helper.onEachTick(player::doTick);
        helper.runAfterDelay(1, () -> player.startUsingItem(InteractionHand.MAIN_HAND));
        helper.onEachTick(() -> helper.getLevel().getEntitiesOfClass(ThrownTrident.class, shooter.getBoundingBox().inflate(12, 80, 3),
                found -> found.entityTags().contains("trident_under_test") && found.getOwner() == player).forEach(found -> {
                    seen.set(true);
                    helper.assertTrue(found.pickup == AbstractArrow.Pickup.DISALLOWED, "The player can collect the trident");
                }));
        throwThenCheck(helper, trident, shooter, player, () -> {
            helper.getLevel().getServer().getPlayerList().remove(player);
            helper.assertTrue(seen.get(), "The trident was not returned; blocking: " + player.isBlocking() + ", health " + player.getHealth());
        });
    }

    /** Throws once everything along the row is being updated and the shield is up, then checks the result 30 ticks later. */
    private static void throwThenCheck(GameTestHelper helper, AbstractArrow projectile, LivingEntity shooter, LivingEntity target, Runnable check) {
        helper.startSequence()
                .thenIdle(10)
                .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().isPositionEntityTicking(pos(helper, -1))
                        && helper.getLevel().isPositionEntityTicking(pos(helper, ROW_LENGTH)), "The chunks are not running yet"))
                .thenExecuteAfter(6, () -> {
                    Vec3 start = shooter.getEyePosition().add(-2, 0, 0);
                    Vec3 path = target.getEyePosition().subtract(start);
                    projectile.setPos(start);
                    projectile.shoot(path.x, path.y, path.z, 2, 0);
                    helper.getLevel().addFreshEntity(projectile);
                })
                .thenExecuteAfter(30, check)
                .thenExecute(() -> setRowLoaded(helper, false))
                .thenSucceed();
    }

    /** The row is longer than the test area, so part of it can be in a chunk that is not running. */
    private static void setRowLoaded(GameTestHelper helper, boolean loaded) {
        for (int distance : new int[] {-1, ROW_LENGTH}) {
            BlockPos pos = pos(helper, distance);
            ChunkPos chunk = ChunkPos.containing(pos);
            int users = CHUNK_USERS.merge(chunk, loaded ? 1 : -1, Integer::sum);
            helper.getLevel().setChunkForced(chunk.x(), chunk.z(), users > 0);
        }
    }

    /** A mob that holds up a shield and looks towards the other mobs. */
    private static Mob blocker(GameTestHelper helper, boolean ricochet) {
        Mob blocker = mob(helper, EntityTypes.HUSK, 0);
        blocker.setItemInHand(InteractionHand.MAIN_HAND, ricochet ? enchanted(helper, Items.SHIELD, RICOCHET, 1) : new ItemStack(Items.SHIELD));
        blocker.startUsingItem(InteractionHand.MAIN_HAND);
        return blocker;
    }

    /** A motionless, floating mob high above the ground. Mobs stand in a row along the x axis and look along it. */
    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, int distance) {
        T mob = helper.spawnWithNoFreeWill(type, BlockPos.ZERO);
        mob.setNoGravity(true);
        mob.setPos(Vec3.atBottomCenterOf(pos(helper, distance)));
        mob.setYRot(-90);
        mob.setYHeadRot(-90);
        mob.setXRot(0);
        return mob;
    }

    private static BlockPos pos(GameTestHelper helper, int distance) {
        return helper.absolutePos(BlockPos.ZERO).offset(distance, 60, 0);
    }

    private static void refuses(GameTestHelper helper, ServerPlayer player, ItemStack item, ResourceKey<Enchantment> key, TableCapabilities table, Reason reason) {
        ItemStack before = item.copy();
        ActionResult result = EnchantmentUpgrader.upgrade(player, item, enchantment(helper, key), table);
        helper.assertTrue(result instanceof Refused refused && refused.reason() == reason, "Expected " + reason + ", got " + result);
        String message = ((Refused) result).message().getString();
        helper.assertFalse(message.contains("evenmoreenchanting."), "Missing translation: " + message);
        helper.assertTrue(ItemStack.matches(item, before), "Item was changed");
    }

    private static void assertClose(GameTestHelper helper, float actual, float expected, String name) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01F, "Expected " + name + " to be " + expected + ", was " + actual);
    }

    @SafeVarargs
    private static ItemStack pickaxe(GameTestHelper helper, ResourceKey<Enchantment>... keys) {
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        for (ResourceKey<Enchantment> key : keys) {
            pickaxe.enchant(enchantment(helper, key), enchantment(helper, key).value().getMaxLevel());
        }
        return pickaxe;
    }

    private static ItemStack enchanted(GameTestHelper helper, Item item, ResourceKey<Enchantment> key, int level) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(enchantment(helper, key), level);
        return stack;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setExperienceLevels(500);
        return player;
    }

    private static ResourceKey<Enchantment> key(String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, name));
    }
}

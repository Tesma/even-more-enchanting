package io.github.tesma.evenmoreenchanting.gametest;

import static io.github.tesma.evenmoreenchanting.gametest.CoreGameTests.enchantment;

import io.github.tesma.evenmoreenchanting.core.cleansing.CurseRemoval;
import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantedItems;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.cleansing.CleansingMenu;
import io.github.tesma.evenmoreenchanting.neoforge.cleansing.CurseCleansing;
import io.github.tesma.evenmoreenchanting.neoforge.cleansing.ModCleansing;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;

final class CleansingGameTests {
    static final Map<String, Consumer<GameTestHelper>> TESTS = Map.of(
            "every_curse_can_be_removed_for_a_price", CleansingGameTests::everyCurseHasAPrice,
            "cleansing_removes_only_the_curse", CleansingGameTests::cleansingRemovesOnlyTheCurse,
            "refused_cleansing_changes_nothing", CleansingGameTests::refusedCleansingChangesNothing,
            "altar_frees_worn_armour", CleansingGameTests::altarFreesWornArmour,
            "altar_ignores_invalid_clicks", CleansingGameTests::altarIgnoresInvalidClicks,
            "altar_lists_worn_items_first", CleansingGameTests::altarListsWornItemsFirst,
            "altar_can_be_crafted_and_mined", CleansingGameTests::altarCanBeCraftedAndMined);

    private CleansingGameTests() {}

    private static void everyCurseHasAPrice(GameTestHelper helper) {
        for (Holder<Enchantment> curse : helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getTagOrEmpty(EnchantmentTags.CURSE)) {
            CurseRemoval price = curse.getData(CurseCleansing.DATA_MAP);
            helper.assertTrue(price != null && price.points() > 0 && !price.items().isEmpty(), curse.getRegisteredName() + " costs " + price);
        }
        helper.assertTrue(enchantment(helper, Enchantments.SHARPNESS).getData(CurseCleansing.DATA_MAP) == null, "The altar removes Sharpness");
        helper.succeed();
    }

    private static void cleansingRemovesOnlyTheCurse(GameTestHelper helper) {
        ServerPlayer player = richPlayer(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        EnchantmentUpgrader.upgrade(player, sword, enchantment(helper, Enchantments.SHARPNESS), TableCapabilities.UNRESTRICTED);
        EnchantmentLedger paid = EnchantedItems.ledger(sword);
        curse(helper, sword, Enchantments.VANISHING_CURSE);
        curse(helper, sword, Enchantments.BINDING_CURSE);
        CurseRemoval price = enchantment(helper, Enchantments.VANISHING_CURSE).getData(CurseCleansing.DATA_MAP);
        long points = PlayerExperience.points(player);
        ItemCost cost = price.items().getFirst();
        int owned = player.getInventory().countItem(cost.item());

        ActionResult result = CurseCleansing.cleanse(player, sword, enchantment(helper, Enchantments.VANISHING_CURSE));
        helper.assertTrue(result instanceof Allowed, "Refused: " + result);
        helper.assertValueEqual(level(helper, sword, Enchantments.VANISHING_CURSE), 0, "removed curse");
        helper.assertValueEqual(level(helper, sword, Enchantments.BINDING_CURSE), 1, "other curse");
        helper.assertValueEqual(level(helper, sword, Enchantments.SHARPNESS), 1, "other enchantment");
        helper.assertValueEqual(EnchantedItems.ledger(sword), paid, "recorded payments");
        helper.assertValueEqual(PlayerExperience.points(player), points - price.points(), "points left");
        helper.assertValueEqual(player.getInventory().countItem(cost.item()), owned - cost.count(), "items left");
        helper.succeed();
    }

    private static void refusedCleansingChangesNothing(GameTestHelper helper) {
        ItemStack cursed = new ItemStack(Items.DIAMOND_SWORD);
        curse(helper, cursed, Enchantments.VANISHING_CURSE);
        cursed.enchant(enchantment(helper, Enchantments.SHARPNESS), 1);
        ServerPlayer rich = richPlayer(helper);
        ServerPlayer withoutItems = richPlayer(helper);
        withoutItems.getInventory().clearContent();
        ServerPlayer withoutPoints = richPlayer(helper);
        withoutPoints.setExperienceLevels(0);
        refuses(helper, withoutItems, cursed, Enchantments.VANISHING_CURSE, Reason.MISSING_ITEMS);
        refuses(helper, withoutPoints, cursed, Enchantments.VANISHING_CURSE, Reason.NOT_ENOUGH_EXPERIENCE);
        refuses(helper, rich, cursed, Enchantments.SHARPNESS, Reason.NOT_REMOVABLE);
        refuses(helper, rich, cursed, Enchantments.BINDING_CURSE, Reason.NOT_PRESENT);

        ItemStack book = EnchantmentHelper.createBook(new EnchantmentInstance(enchantment(helper, Enchantments.VANISHING_CURSE), 1));
        refuses(helper, rich, book, Enchantments.VANISHING_CURSE, Reason.NOT_REMOVABLE);
        helper.assertTrue(CurseCleansing.cursesOn(book).isEmpty(), "Books are listed");
        helper.succeed();
    }

    private static void refuses(GameTestHelper helper, ServerPlayer player, ItemStack item, ResourceKey<Enchantment> key, Reason reason) {
        ItemStack before = item.copy();
        long points = PlayerExperience.points(player);
        int totems = player.getInventory().countItem(Items.TOTEM_OF_UNDYING);
        ActionResult result = CurseCleansing.cleanse(player, item, enchantment(helper, key));
        helper.assertTrue(result instanceof Refused refused && refused.reason() == reason, "Expected " + reason + ", got " + result);
        helper.assertTrue(ItemStack.matches(before, item) && PlayerExperience.points(player) == points
                && player.getInventory().countItem(Items.TOTEM_OF_UNDYING) == totems, "Something changed after " + reason);
    }

    private static void altarFreesWornArmour(GameTestHelper helper) {
        ServerPlayer player = richPlayer(helper);
        ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
        curse(helper, helmet, Enchantments.BINDING_CURSE);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertFalse(headSlot(player).mayPickup(player), "The curse does not hold the helmet");

        CleansingMenu menu = open(helper, player);
        Slot slot = menu.cursedSlots().getFirst();
        helper.assertTrue(menu.clickMenuButton(player, menu.buttonId(slot, enchantment(helper, Enchantments.BINDING_CURSE))), "Refused");
        helper.assertTrue(headSlot(player).mayPickup(player), "The helmet still cannot be taken off");
        helper.assertTrue(menu.cursedSlots().isEmpty(), "Still listed as cursed");
        helper.succeed();
    }

    private static Slot headSlot(ServerPlayer player) {
        return player.inventoryMenu.slots.stream()
                .filter(slot -> slot.getItem() == player.getItemBySlot(EquipmentSlot.HEAD)).findFirst().orElseThrow();
    }

    private static void altarIgnoresInvalidClicks(GameTestHelper helper) {
        ServerPlayer player = richPlayer(helper);
        ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
        curse(helper, helmet, Enchantments.BINDING_CURSE);
        helmet.enchant(enchantment(helper, Enchantments.PROTECTION), 2);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        ItemStack before = helmet.copy();
        CleansingMenu menu = open(helper, player);
        Slot worn = menu.cursedSlots().getFirst();
        long points = PlayerExperience.points(player);
        for (int id : new int[] {-1, Integer.MIN_VALUE, Integer.MAX_VALUE, 1_000_000,
                menu.buttonId(worn, enchantment(helper, Enchantments.PROTECTION)),
                menu.buttonId(menu.slots.getFirst(), enchantment(helper, Enchantments.BINDING_CURSE))}) {
            helper.assertFalse(menu.clickMenuButton(player, id), "Accepted " + id);
        }
        // A changed client could still try to take off the helmet here, although the slot is not shown.
        for (ContainerInput input : ContainerInput.values()) {
            menu.clicked(worn.index, 0, input, player);
        }
        helper.assertTrue(ItemStack.matches(player.getItemBySlot(EquipmentSlot.HEAD), before), "The helmet changed");
        helper.assertValueEqual(PlayerExperience.points(player), points, "points");
        helper.succeed();
    }

    private static void altarListsWornItemsFirst(GameTestHelper helper) {
        ServerPlayer player = richPlayer(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        curse(helper, sword, Enchantments.VANISHING_CURSE);
        player.getInventory().setItem(3, sword);
        player.setItemSlot(EquipmentSlot.OFFHAND, sword.copy());
        ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
        curse(helper, boots, Enchantments.BINDING_CURSE);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        List<Item> listed = open(helper, player).cursedSlots().stream().map(slot -> slot.getItem().getItem()).toList();
        helper.assertValueEqual(listed, List.of(Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD, Items.DIAMOND_SWORD), "cursed items");
        helper.succeed();
    }

    private static void altarCanBeCraftedAndMined(GameTestHelper helper) {
        Item altar = ModCleansing.ALTAR.get().asItem();
        Item c = Items.CRYING_OBSIDIAN;
        TableGameTests.crafts(helper, altar, c, null, c, Items.GOLD_BLOCK, Items.GOLDEN_APPLE, Items.GOLD_BLOCK, c, null, c);
        var state = ModCleansing.ALTAR.get().defaultBlockState();
        List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), BlockPos.ZERO, null, null, ItemStack.EMPTY);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(altar), "Drops " + drops);
        helper.assertTrue(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(state), "Cannot be mined with a pickaxe");
        helper.succeed();
    }

    private static CleansingMenu open(GameTestHelper helper, ServerPlayer player) {
        BlockPos pos = new BlockPos(0, 1, 0);
        helper.setBlock(pos, ModCleansing.ALTAR.get());
        return new CleansingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(pos)));
    }

    private static ServerPlayer richPlayer(GameTestHelper helper) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setExperienceLevels(200);
        player.getInventory().setItem(10, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.getInventory().setItem(11, new ItemStack(Items.TOTEM_OF_UNDYING));
        return player;
    }

    private static void curse(GameTestHelper helper, ItemStack item, ResourceKey<Enchantment> key) {
        item.enchant(enchantment(helper, key), 1);
    }

    private static int level(GameTestHelper helper, ItemStack item, ResourceKey<Enchantment> key) {
        return EnchantmentHelper.getEnchantmentsForCrafting(item).getLevel(enchantment(helper, key));
    }
}

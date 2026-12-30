package io.github.tesma.evenmoreenchanting.neoforge.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * Smelts the final drops of a block with the furnace recipes of the current world. Fortune and other mods have
 * already changed the drops by then, and recipes from other mods work without extra code.
 */
final class AutoSmeltHandler {
    private AutoSmeltHandler() {}

    static void onDrops(BlockDropsEvent event) {
        if (!EnchantmentHelper.has(event.getTool(), ModEnchantmentEffects.AUTO_SMELT.get())) {
            return;
        }
        ServerLevel level = event.getLevel();
        List<ItemEntity> extraStacks = new ArrayList<>();
        float experience = 0;
        for (ItemEntity drop : event.getDrops()) {
            ItemStack raw = drop.getItem();
            SingleRecipeInput input = new SingleRecipeInput(raw);
            Optional<RecipeHolder<SmeltingRecipe>> recipe = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level);
            ItemStack smelted = recipe.map(found -> found.value().assemble(input)).orElse(ItemStack.EMPTY);
            if (smelted.isEmpty()) {
                continue;
            }
            experience += raw.getCount() * recipe.get().value().experience();
            int remaining = raw.getCount() * smelted.getCount();
            drop.setItem(smelted.copyWithCount(Math.min(remaining, smelted.getMaxStackSize())));
            for (remaining -= drop.getItem().getCount(); remaining > 0; remaining -= smelted.getMaxStackSize()) {
                ItemEntity extra = new ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(),
                        smelted.copyWithCount(Math.min(remaining, smelted.getMaxStackSize())));
                extra.setDefaultPickUpDelay();
                extraStacks.add(extra);
            }
        }
        event.getDrops().addAll(extraStacks);
        event.setDroppedExperience(event.getDroppedExperience() + roundRandomly(level, experience));
    }

    /** Like a furnace: 0.7 points become 1 point in 70% of cases. */
    private static int roundRandomly(ServerLevel level, float experience) {
        int whole = Mth.floor(experience);
        return level.getRandom().nextFloat() < experience - whole ? whole + 1 : whole;
    }
}

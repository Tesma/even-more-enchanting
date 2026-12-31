package io.github.tesma.evenmoreenchanting.core.cleansing;

import static io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.refuse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.Budget;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * What it costs to remove a curse at the Cleansing Altar. Nothing of it is ever refunded.
 *
 * @param points experience points
 * @param items  items used up
 */
public record CurseRemoval(int points, List<ItemCost> items) {
    public static final Codec<CurseRemoval> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("cost").forGetter(CurseRemoval::points),
            ItemCost.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(CurseRemoval::items)
    ).apply(instance, CurseRemoval::new));

    /**
     * Decides whether the curse can be removed. Never changes anything.
     *
     * @param removal the price, or empty if the altar does not remove this enchantment
     */
    public static ActionResult check(ItemStack item, Holder<Enchantment> curse, Optional<CurseRemoval> removal, Budget budget) {
        Component name = curse.value().description();
        int level = EnchantmentHelper.getEnchantmentsForCrafting(item).getLevel(curse);
        if (level == 0) {
            return refuse(Reason.NOT_PRESENT, name);
        }
        if (removal.isEmpty() || item.is(Items.ENCHANTED_BOOK)) {
            return refuse(Reason.NOT_REMOVABLE, name);
        }
        if (item.getCount() != 1) {
            return refuse(Reason.STACKED);
        }
        Component purchase = Component.translatable(EvenMoreEnchanting.MOD_ID + ".cleansing", name);
        return budget.afford(new Allowed(level, removal.get().points(), removal.get().items()), purchase);
    }
}

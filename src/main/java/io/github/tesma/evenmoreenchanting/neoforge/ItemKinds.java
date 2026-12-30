package io.github.tesma.evenmoreenchanting.neoforge;

import java.util.List;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;

/** Groups items such as swords or helmets. Uses tags, so tools from other mods count too. */
public final class ItemKinds {
    private static final List<TagKey<Item>> KINDS = List.of(
            ItemTags.SWORDS, ItemTags.AXES, ItemTags.PICKAXES, ItemTags.SHOVELS, ItemTags.HOES, ItemTags.SPEARS,
            ItemTags.HEAD_ARMOR, ItemTags.CHEST_ARMOR, ItemTags.LEG_ARMOR, ItemTags.FOOT_ARMOR,
            Tags.Items.TOOLS_BOW, Tags.Items.TOOLS_CROSSBOW, Tags.Items.TOOLS_FISHING_ROD, Tags.Items.TOOLS_SHIELD,
            Tags.Items.TOOLS_TRIDENT, Tags.Items.TOOLS_MACE, Tags.Items.TOOLS_SHEAR, Tags.Items.TOOLS_BRUSH);

    private ItemKinds() {}

    /** Items outside every group only match the same item. */
    public static boolean same(ItemStack first, ItemStack second) {
        return first.is(second.getItem()) || KINDS.stream().anyMatch(kind -> first.is(kind) && second.is(kind));
    }
}

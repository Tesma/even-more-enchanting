package io.github.tesma.evenmoreenchanting.core.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Items used up as part of a price, such as one Nether Star. */
public record ItemCost(Item item, int count) {
    public static final Codec<ItemCost> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(ItemCost::item),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(ItemCost::count)
    ).apply(instance, ItemCost::new));

    /** For example "1x Nether Star". */
    public Component describe() {
        return Component.literal(count + "x ").append(new ItemStack(item).getHoverName());
    }
}

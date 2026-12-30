package io.github.tesma.evenmoreenchanting.core.upgrade;

import static io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.refuse;

import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/**
 * What a player can spend.
 *
 * @param points experience points
 * @param items  how many of an item the player carries
 */
public record Budget(long points, ToIntFunction<Item> items) {
    public static final Budget UNLIMITED = new Budget(Long.MAX_VALUE, item -> Integer.MAX_VALUE);

    /** Returns {@code price} if this budget can pay it, otherwise a refusal naming {@code purchase}. */
    public ActionResult afford(Allowed price, Component purchase) {
        if (price.points() > points) {
            return refuse(Reason.NOT_ENOUGH_EXPERIENCE, purchase, price.points(), points);
        }
        for (ItemCost cost : price.items()) {
            if (items.applyAsInt(cost.item()) < cost.count()) {
                return refuse(Reason.MISSING_ITEMS, purchase, cost.describe());
            }
        }
        return price;
    }
}

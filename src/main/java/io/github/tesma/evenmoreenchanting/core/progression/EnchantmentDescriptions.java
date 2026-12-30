package io.github.tesma.evenmoreenchanting.core.progression;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Finds the text that explains an enchantment. It is in the language files as {@code enchantment.<namespace>.<name>.desc},
 * the same place other mods use, so theirs are found as well.
 */
public final class EnchantmentDescriptions {
    private EnchantmentDescriptions() {}

    public static Optional<Component> of(Holder<Enchantment> enchantment) {
        return enchantment.unwrapKey()
                .map(key -> Util.makeDescriptionId("enchantment", key.identifier()) + ".desc")
                .filter(Language.getInstance()::has)
                .map(Component::translatable);
    }
}

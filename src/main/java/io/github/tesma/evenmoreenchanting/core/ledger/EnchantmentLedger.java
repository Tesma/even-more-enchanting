package io.github.tesma.evenmoreenchanting.core.ledger;

import com.google.common.math.LongMath;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * What was actually paid, in experience points, for the enchantments on one item. Immutable.
 *
 * <p>Enchantments are stored by key instead of by {@code Holder}, so an item still loads after the mod
 * that added one of its enchantments is removed.
 */
public record EnchantmentLedger(Map<ResourceKey<Enchantment>, List<Payment>> payments) {
    public static final EnchantmentLedger EMPTY = new EnchantmentLedger(Map.of());

    public static final Codec<EnchantmentLedger> CODEC = Codec
            .unboundedMap(ResourceKey.codec(Registries.ENCHANTMENT), Payment.CODEC.listOf())
            .xmap(EnchantmentLedger::new, EnchantmentLedger::payments);

    /** The points paid to raise an enchantment to {@code level}. */
    public record Payment(int level, long points) {
        public static final Codec<Payment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ExtraCodecs.intRange(1, Enchantment.MAX_LEVEL).fieldOf("level").forGetter(Payment::level),
                ExtraCodecs.NON_NEGATIVE_LONG.fieldOf("points").forGetter(Payment::points)
        ).apply(instance, Payment::new));

        public Payment {
            if (level < 1 || points < 0) {
                throw new IllegalArgumentException("Invalid payment: level " + level + ", points " + points);
            }
        }
    }

    public EnchantmentLedger {
        payments = Map.copyOf(payments);
    }

    /** Adds a payment. It replaces an older one for the same level, so no level can ever be refunded twice. */
    public EnchantmentLedger withPayment(ResourceKey<Enchantment> enchantment, int level, long points) {
        List<Payment> updated = new ArrayList<>(payments.getOrDefault(enchantment, List.of()));
        updated.removeIf(payment -> payment.level() == level);
        updated.add(new Payment(level, points));
        updated.sort(Comparator.comparingInt(Payment::level));

        Map<ResourceKey<Enchantment>, List<Payment>> result = new HashMap<>(payments);
        result.put(enchantment, List.copyOf(updated));
        return new EnchantmentLedger(result);
    }

    /**
     * Drops payments for levels the item no longer has.
     *
     * @param currentLevel the level of an enchantment on the item, or 0 if it is not there
     */
    public EnchantmentLedger matching(ToIntFunction<ResourceKey<Enchantment>> currentLevel) {
        Map<ResourceKey<Enchantment>, List<Payment>> result = new HashMap<>();
        payments.forEach((enchantment, paid) -> {
            int level = currentLevel.applyAsInt(enchantment);
            List<Payment> kept = paid.stream().filter(payment -> payment.level() <= level).toList();
            if (!kept.isEmpty()) {
                result.put(enchantment, kept);
            }
        });
        return new EnchantmentLedger(result);
    }

    /** Everything paid for one enchantment, or 0 if nothing was recorded. */
    public long totalPaid(ResourceKey<Enchantment> enchantment) {
        return payments.getOrDefault(enchantment, List.of()).stream()
                .mapToLong(Payment::points)
                .reduce(0, LongMath::saturatedAdd);
    }
}

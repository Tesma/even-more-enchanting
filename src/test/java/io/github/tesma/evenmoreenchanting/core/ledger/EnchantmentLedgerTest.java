package io.github.tesma.evenmoreenchanting.core.ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import org.junit.jupiter.api.Test;

class EnchantmentLedgerTest {
    private static final ResourceKey<Enchantment> SHARPNESS = key("minecraft:sharpness");
    private static final ResourceKey<Enchantment> MENDING = key("minecraft:mending");

    private static ResourceKey<Enchantment> key(String id) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(id));
    }

    @Test
    void addsUpWhatWasPaid() {
        EnchantmentLedger ledger = EnchantmentLedger.EMPTY
                .withPayment(SHARPNESS, 1, 50)
                .withPayment(SHARPNESS, 2, 100)
                .withPayment(MENDING, 1, 1000);
        assertEquals(150, ledger.totalPaid(SHARPNESS));
        assertEquals(1000, ledger.totalPaid(MENDING));
    }

    @Test
    void unpaidEnchantmentsAreWorthNothing() {
        assertEquals(0, EnchantmentLedger.EMPTY.totalPaid(SHARPNESS));
    }

    @Test
    void payingForTheSameLevelAgainReplacesTheOldPayment() {
        EnchantmentLedger ledger = EnchantmentLedger.EMPTY
                .withPayment(SHARPNESS, 1, 500)
                .withPayment(SHARPNESS, 1, 50);
        assertEquals(50, ledger.totalPaid(SHARPNESS));
    }

    @Test
    void lostLevelsAreForgotten() {
        EnchantmentLedger ledger = EnchantmentLedger.EMPTY
                .withPayment(SHARPNESS, 1, 50)
                .withPayment(SHARPNESS, 2, 100)
                .withPayment(MENDING, 1, 1000)
                .matching(enchantment -> enchantment.equals(SHARPNESS) ? 1 : 0);
        assertEquals(EnchantmentLedger.EMPTY.withPayment(SHARPNESS, 1, 50), ledger);
    }

    @Test
    void hugeTotalsDoNotOverflow() {
        EnchantmentLedger ledger = EnchantmentLedger.EMPTY
                .withPayment(SHARPNESS, 1, Long.MAX_VALUE)
                .withPayment(SHARPNESS, 2, Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE, ledger.totalPaid(SHARPNESS));
    }

    @Test
    void survivesSavingAndLoading() {
        EnchantmentLedger ledger = EnchantmentLedger.EMPTY
                .withPayment(SHARPNESS, 1, 50)
                .withPayment(key("removedmod:gone"), 3, 7);
        JsonElement saved = EnchantmentLedger.CODEC.encodeStart(JsonOps.INSTANCE, ledger).getOrThrow();
        assertEquals(ledger, EnchantmentLedger.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void invalidDataIsRejectedWithoutThrowing() {
        for (String payment : new String[] {"{'level':0,'points':5}", "{'level':1,'points':-5}", "{'level':256,'points':5}"}) {
            JsonElement json = JsonParser.parseString("{'minecraft:sharpness':[" + payment + "]}");
            assertTrue(EnchantmentLedger.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), payment);
        }
    }
}

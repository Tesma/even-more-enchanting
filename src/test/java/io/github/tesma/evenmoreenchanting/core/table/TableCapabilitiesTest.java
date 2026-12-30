package io.github.tesma.evenmoreenchanting.core.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TableCapabilitiesTest {
    private static TableCapabilities withCost(int percent) {
        return new TableCapabilities(1, 1, percent, false, false, Bookshelves.NOT_NEEDED, true, true);
    }

    @ParameterizedTest
    @CsvSource({"100, 100, 100", "100, 110, 110", "50, 150, 75", "1, 90, 1", "0, 150, 0", "100, 0, 0"})
    void pricesAreAdjustedAndRoundedUp(long points, int percent, long expected) {
        assertEquals(expected, withCost(percent).adjustCost(points));
    }

    @Test
    void hugePricesDoNotBecomeCheap() {
        assertEquals(Math.ceilDiv(Long.MAX_VALUE, 100L), withCost(200).adjustCost(Long.MAX_VALUE));
    }

    @Test
    void invalidTablesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new TableCapabilities(0, 1, 100, false, false, Bookshelves.NOT_NEEDED, true, true));
        assertThrows(IllegalArgumentException.class, () -> new TableCapabilities(1, 0, 100, false, false, Bookshelves.NOT_NEEDED, true, true));
        assertThrows(IllegalArgumentException.class, () -> withCost(-1));
    }
}

package io.github.tesma.evenmoreenchanting.core.table;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BookshelvesTest {
    @ParameterizedTest
    @CsvSource({"1, 5, 0", "2, 5, 4", "3, 5, 8", "4, 5, 12", "5, 5, 15", "1, 1, 0", "2, 2, 15", "2, 3, 8", "3, 3, 15"})
    void higherLevelsNeedAGrowingShare(int level, int maxLevel, int expected) {
        assertEquals(expected, new Bookshelves(0, 15).neededFor(level, maxLevel));
    }

    @Test
    void canBeTurnedOff() {
        assertEquals(0, Bookshelves.NOT_NEEDED.neededFor(5, 5));
    }
}

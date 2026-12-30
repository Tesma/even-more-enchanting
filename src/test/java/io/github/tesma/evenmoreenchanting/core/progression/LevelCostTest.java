package io.github.tesma.evenmoreenchanting.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class LevelCostTest {
    @Test
    void laterLevelsCostMore() {
        LevelCost cost = new LevelCost(50, 20);
        assertEquals(50, cost.pointsFor(1));
        assertEquals(90, cost.pointsFor(3));
    }

    @Test
    void levelsStartAtOne() {
        assertThrows(IllegalArgumentException.class, () -> new LevelCost(50, 20).pointsFor(0));
    }

    @Test
    void hugeCostsDoNotOverflow() {
        assertEquals(255L * Integer.MAX_VALUE, new LevelCost(Integer.MAX_VALUE, Integer.MAX_VALUE).pointsFor(255));
    }
}

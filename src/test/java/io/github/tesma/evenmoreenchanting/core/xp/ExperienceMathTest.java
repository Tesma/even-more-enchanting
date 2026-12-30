package io.github.tesma.evenmoreenchanting.core.xp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ExperienceMathTest {
    @ParameterizedTest
    @CsvSource({"0, 7", "14, 35", "15, 37", "29, 107", "30, 112", "31, 121"})
    void nextLevelCostMatchesVanilla(int level, long expected) {
        assertEquals(expected, ExperienceMath.pointsToNextLevel(level));
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "1, 7", "15, 315", "16, 352", "30, 1395", "31, 1507"})
    void totalPointsAtKnownLevels(int level, long expected) {
        assertEquals(expected, ExperienceMath.totalPointsAtLevel(level));
    }

    @Test
    void totalGrowsByTheCostOfEachLevel() {
        for (int level = 0; level < 200; level++) {
            long growth = ExperienceMath.totalPointsAtLevel(level + 1) - ExperienceMath.totalPointsAtLevel(level);
            assertEquals(ExperienceMath.pointsToNextLevel(level), growth, "at level " + level);
        }
    }

    @Test
    void negativeValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ExperienceMath.pointsToNextLevel(-1));
        assertThrows(IllegalArgumentException.class, () -> ExperienceMath.totalPointsAtLevel(-1));
        assertThrows(IllegalArgumentException.class, () -> ExperienceMath.levelAtTotalPoints(-1));
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "6, 0", "7, 1", "314, 14", "315, 15", "1394, 29", "1395, 30", "1506, 30", "1507, 31"})
    void levelAtKnownPoints(long points, int expected) {
        assertEquals(expected, ExperienceMath.levelAtTotalPoints(points));
    }

    @Test
    void levelConversionReversesTotalPoints() {
        for (int level = 0; level < 200; level++) {
            assertEquals(level, ExperienceMath.levelAtTotalPoints(ExperienceMath.totalPointsAtLevel(level)));
        }
    }

    @Test
    void extremeLevelsDoNotOverflow() {
        long highest = ExperienceMath.totalPointsAtLevel(ExperienceMath.MAX_LEVEL);
        assertTrue(highest > 0);
        assertEquals(highest, ExperienceMath.totalPointsAtLevel(Integer.MAX_VALUE));
        assertEquals(ExperienceMath.MAX_LEVEL, ExperienceMath.levelAtTotalPoints(Long.MAX_VALUE));
    }
}

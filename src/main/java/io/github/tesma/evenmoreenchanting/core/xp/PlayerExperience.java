package io.github.tesma.evenmoreenchanting.core.xp;

import com.google.common.math.LongMath;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Reads and changes a player's experience in points. */
public final class PlayerExperience {
    private PlayerExperience() {}

    /**
     * The points a player can spend. Calculated from the level and the progress bar, because
     * {@code Player#totalExperience} does not go down when levels are spent.
     */
    public static long points(Player player) {
        int level = Math.max(player.experienceLevel, 0);
        return ExperienceMath.totalPointsAtLevel(level)
                + Math.round((double) player.experienceProgress * ExperienceMath.pointsToNextLevel(level));
    }

    /** Takes exactly {@code points}. The caller must have checked that the player has enough. */
    public static void spend(ServerPlayer player, long points) {
        long remaining = points(player) - points;
        if (points < 0 || remaining < 0) {
            throw new IllegalArgumentException("Cannot spend " + points + " of " + points(player) + " points");
        }
        if (points == 0) {
            return;
        }
        set(player, remaining);
    }

    public static void give(ServerPlayer player, long points) {
        if (points < 0) {
            throw new IllegalArgumentException("Cannot give " + points + " points");
        }
        if (points > 0) {
            set(player, LongMath.saturatedAdd(points(player), points));
        }
    }

    private static void set(ServerPlayer player, long points) {
        int level = ExperienceMath.levelAtTotalPoints(points);
        // The level must be set first: the progress bar is relative to it.
        player.setExperienceLevels(level);
        player.setExperiencePoints((int) (points - ExperienceMath.totalPointsAtLevel(level)));
    }
}

package io.github.tesma.evenmoreenchanting.gametest;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.world.level.ChunkPos;

/**
 * Keeps chunks running for tests whose mobs or projectiles have to be updated by the game. Without this, such a test
 * depends on where it happens to be placed and on how fast the computer is.
 */
final class RunningChunks {
    /** Tests run next to each other, so one that ends must not stop a chunk that another one still needs. */
    private static final Map<ChunkPos, Integer> USERS = new HashMap<>();

    private RunningChunks() {}

    /** Starts a sequence that continues once these positions (absolute) are running. End it with {@link #release}. */
    static GameTestSequence start(GameTestHelper helper, BlockPos... positions) {
        for (BlockPos pos : positions) {
            ChunkPos chunk = ChunkPos.containing(pos);
            USERS.merge(chunk, 1, Integer::sum);
            helper.getLevel().setChunkForced(chunk.x(), chunk.z(), true);
            // A chunk only runs once those around it are loaded. The test server does not wait for that: it runs ticks
            // as fast as it can, so a test could time out before they are ready.
            ChunkPos.rangeClosed(chunk, 2).forEach(near -> helper.getLevel().getChunk(near.x(), near.z()));
        }
        return helper.startSequence().thenWaitUntil(() -> {
            for (BlockPos pos : positions) {
                helper.assertTrue(helper.getLevel().isPositionEntityTicking(pos), "The chunks are not running yet");
            }
        });
    }

    static void release(GameTestHelper helper, BlockPos... positions) {
        for (BlockPos pos : positions) {
            ChunkPos chunk = ChunkPos.containing(pos);
            if (USERS.merge(chunk, -1, Integer::sum) <= 0) {
                helper.getLevel().setChunkForced(chunk.x(), chunk.z(), false);
            }
        }
    }
}

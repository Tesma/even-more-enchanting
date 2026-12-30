package io.github.tesma.evenmoreenchanting.neoforge.table;

import io.github.tesma.evenmoreenchanting.core.table.TableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One block class for all four tables. Bookshelves are placed as for the vanilla enchanting table. */
public final class TieredEnchantingTableBlock extends Block {
    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 12.0);

    private final TableTier tier;

    public TieredEnchantingTableBlock(TableTier tier, BlockBehaviour.Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public TableTier tier() {
        return tier;
    }

    /** Total power of the bookshelves around a table, including bookshelves from other mods. */
    public static int bookshelfPower(Level level, BlockPos table) {
        float power = 0;
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            if (EnchantingTableBlock.isValidBookShelf(level, table, offset)) {
                BlockPos shelf = table.offset(offset);
                power += level.getBlockState(shelf).getEnchantPowerBonus(level, shelf);
            }
        }
        return (int) power;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            player.openMenu(state.getMenuProvider(level, pos));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider(
                (containerId, inventory, player) -> new TieredEnchantingMenu(containerId, inventory, ContainerLevelAccess.create(level, pos), this),
                getName());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            if (random.nextInt(16) == 0 && EnchantingTableBlock.isValidBookShelf(level, pos, offset)) {
                level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5,
                        offset.getX() + random.nextFloat() - 0.5,
                        offset.getY() - random.nextFloat() - 1.0,
                        offset.getZ() + random.nextFloat() - 0.5);
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}

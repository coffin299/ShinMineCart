package com.coffin299.shinminecart.item;

import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * レール上に ShinMineCart を設置するアイテム。
 */
public class ShinMineCartItem extends Item {
    // ディスペンサーからの設置処理
    public static final DispenseItemBehavior DISPENSE_BEHAVIOR = new DefaultDispenseItemBehavior() {
        @Override
        public ItemStack execute(BlockSource source, ItemStack stack) {
            Direction direction = source.state().getValue(net.minecraft.world.level.block.DispenserBlock.FACING);
            ServerLevel level = source.level();
            double x = source.pos().getX() + direction.getStepX() * 1.125D;
            double y = source.pos().getY() + direction.getStepY() * 1.125D;
            double z = source.pos().getZ() + direction.getStepZ() * 1.125D;
            BlockPos front = source.pos().relative(direction);
            BlockState frontState = level.getBlockState(front);
            double yOffset;
            if (frontState.is(BlockTags.RAILS)) {
                // 坂レールなら少し高く置く
                RailShape shape = frontState.getBlock() instanceof BaseRailBlock rail
                        ? rail.getRailDirection(frontState, level, front, null)
                        : RailShape.NORTH_SOUTH;
                yOffset = shape.isAscending() ? 0.6D : 0.1D;
            } else if (frontState.isAir() && level.getBlockState(front.below()).is(BlockTags.RAILS)) {
                BlockState below = level.getBlockState(front.below());
                RailShape shape = below.getBlock() instanceof BaseRailBlock rail
                        ? rail.getRailDirection(below, level, front.below(), null)
                        : RailShape.NORTH_SOUTH;
                yOffset = direction != Direction.DOWN && shape.isAscending() ? -0.4D : -0.9D;
            } else {
                // レールが無ければ通常ドロップへ戻す
                return super.execute(source, stack);
            }
            ShinMineCartEntity cart = createCart(level, x, y + yOffset, z);
            cart.resetForPlacement(new net.minecraft.world.phys.Vec3(direction.getStepX(), 0.0D, direction.getStepZ()));
            level.addFreshEntity(cart);
            stack.shrink(1);
            return stack;
        }
    };

    public ShinMineCartItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.RAILS)) {
            // レール以外には置けない
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        if (!level.isClientSide) {
            RailShape shape = state.getBlock() instanceof BaseRailBlock rail
                    ? rail.getRailDirection(state, level, pos, null)
                    : RailShape.NORTH_SOUTH;
            double yOffset = shape.isAscending() ? 0.5D : 0.0625D;
            ShinMineCartEntity cart = createCart(
                    (ServerLevel) level,
                    pos.getX() + 0.5D,
                    pos.getY() + yOffset,
                    pos.getZ() + 0.5D
            );
            if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
                cart.setCustomName(stack.getHoverName());
            }
            net.minecraft.world.phys.Vec3 look = context.getPlayer() != null
                    ? context.getPlayer().getLookAngle()
                    : new net.minecraft.world.phys.Vec3(0.0D, 0.0D, 1.0D);
            // 設置直後は停止し、視線に近いレール方向を正面にする
            cart.resetForPlacement(look);
            level.addFreshEntity(cart);
            level.gameEvent(GameEvent.ENTITY_PLACE, pos, GameEvent.Context.of(context.getPlayer(), state));
        }
        stack.shrink(1);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * 設置用 Entity を生成する。
     */
    public static ShinMineCartEntity createCart(ServerLevel level, double x, double y, double z) {
        ShinMineCartEntity cart = new ShinMineCartEntity(ModEntities.SHIN_MINECART.get(), level);
        cart.setPos(x, y, z);
        cart.xo = x;
        cart.yo = y;
        cart.zo = z;
        // 生成時もマスコン 0・手動で確定する
        cart.resetForPlacement(null);
        cart.setMasconNotch(0);
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.MANUAL);
        return cart;
    }
}

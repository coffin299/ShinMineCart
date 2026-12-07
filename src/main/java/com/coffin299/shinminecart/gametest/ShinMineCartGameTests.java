package com.coffin299.shinminecart.gametest;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.registry.ModEntities;
import com.coffin299.shinminecart.physics.RailPathAnalyzer;
import com.coffin299.shinminecart.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * サーバー側の登録・設置・加速の最低限検証。
 */
@GameTestHolder(ShinMineCart.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShinMineCartGameTests {
    private ShinMineCartGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void registersItemAndEntity(GameTestHelper helper) {
        helper.assertTrue(ModItems.SHIN_MINECART.get() != null, "item missing");
        helper.assertTrue(ModEntities.SHIN_MINECART.get() != null, "entity type missing");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void placesCartOnRail(GameTestHelper helper) {
        layStraightRails(helper, 6);
        BlockPos rail = helper.absolutePos(new BlockPos(1, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(
                helper.getLevel(),
                rail.getX() + 0.5D,
                rail.getY() + 0.1D,
                rail.getZ() + 0.5D
        );
        helper.getLevel().addFreshEntity(cart);
        helper.assertTrue(cart.isAlive(), "cart not alive");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void occupiedCartAccelerates(GameTestHelper helper) {
        layStraightRails(helper, 32);
        BlockPos rail = helper.absolutePos(new BlockPos(1, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(
                helper.getLevel(),
                rail.getX() + 0.5D,
                rail.getY() + 0.1D,
                rail.getZ() + 0.5D
        );
        helper.getLevel().addFreshEntity(cart);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(cart), "player could not ride");
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.AUTO);
        helper.runAfterDelay(2, () -> helper.assertTrue(
                RailPathAnalyzer.findRail(helper.getLevel(), cart.position()).isPresent(),
                "no rail at spawn pos=" + cart.position() + " block=" + helper.getLevel().getBlockState(cart.blockPosition())
        ));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(cart.isAlive(), "cart died");
            helper.assertTrue(cart.isVehicle(), "cart is empty");
            helper.assertTrue(cart.railConnected(), "rail disconnected pos=" + cart.position());
            helper.assertTrue(cart.driveSpeed() > 1.0D, "cart did not accelerate, speed=" + cart.driveSpeed()
                    + " pos=" + cart.position()
                    + " state=" + cart.driveState());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void manualModeDoesNotAutoAccelerate(GameTestHelper helper) {
        layStraightRails(helper, 32);
        BlockPos rail = helper.absolutePos(new BlockPos(1, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(
                helper.getLevel(),
                rail.getX() + 0.5D,
                rail.getY() + 0.1D,
                rail.getZ() + 0.5D
        );
        helper.getLevel().addFreshEntity(cart);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(cart), "player could not ride");
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.MANUAL);
        cart.setMasconNotch(0);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(cart.driveMode() == com.coffin299.shinminecart.physics.DriveMode.MANUAL, "mode reset");
            helper.assertTrue(cart.driveSpeed() < 0.2D, "manual cart auto accelerated, speed=" + cart.driveSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void manualMasconNotchAccelerates(GameTestHelper helper) {
        layStraightRails(helper, 32);
        BlockPos rail = helper.absolutePos(new BlockPos(1, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(
                helper.getLevel(),
                rail.getX() + 0.5D,
                rail.getY() + 0.1D,
                rail.getZ() + 0.5D
        );
        helper.getLevel().addFreshEntity(cart);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(cart), "player could not ride");
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.MANUAL);
        cart.setMasconNotch(2);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(cart.masconNotch() == 2, "notch changed");
            helper.assertTrue(cart.driveSpeed() > 1.0D, "mascon did not accelerate, speed=" + cart.driveSpeed());
            helper.assertTrue(cart.driveSpeed() <= 16.05D, "mascon exceeded notch target, speed=" + cart.driveSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void emergencyBrakeSlowsQuickly(GameTestHelper helper) {
        layStraightRails(helper, 48);
        BlockPos rail = helper.absolutePos(new BlockPos(1, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(
                helper.getLevel(),
                rail.getX() + 0.5D,
                rail.getY() + 0.1D,
                rail.getZ() + 0.5D
        );
        helper.getLevel().addFreshEntity(cart);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(cart), "player could not ride");
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.AUTO);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(cart.driveSpeed() > 4.0D, "cart did not reach brake start speed");
            cart.setEmergencyBrakeHeld(true);
        });
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(cart.emergencyBrake(), "emergency flag missing");
            helper.assertTrue(cart.driveSpeed() < 4.0D, "emergency brake too weak, speed=" + cart.driveSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void twoCartsCanExist(GameTestHelper helper) {
        layStraightRails(helper, 6);
        BlockPos a = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos b = helper.absolutePos(new BlockPos(1, 2, 3));
        ShinMineCartEntity cartA = ShinMineCartEntity.create(helper.getLevel(), a.getX() + 0.5D, a.getY() + 0.1D, a.getZ() + 0.5D);
        ShinMineCartEntity cartB = ShinMineCartEntity.create(helper.getLevel(), b.getX() + 0.5D, b.getY() + 0.1D, b.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(cartA);
        helper.getLevel().addFreshEntity(cartB);
        helper.assertTrue(cartA.getId() != cartB.getId(), "carts share id");
        helper.succeed();
    }

    private static void layStraightRails(GameTestHelper helper, int length) {
        for (int z = 0; z < length; z++) {
            helper.setBlock(new BlockPos(1, 1, z), Blocks.STONE);
            helper.setBlock(
                    new BlockPos(1, 2, z),
                    Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH)
            );
        }
    }
}

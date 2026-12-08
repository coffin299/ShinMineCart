package com.coffin299.shinminecart.gametest;

import com.coffin299.shinminecart.ShinMineCart;
import com.coffin299.shinminecart.block.CallService;
import com.coffin299.shinminecart.entity.ShinMineCartEntity;
import com.coffin299.shinminecart.physics.RailPathAnalyzer;
import com.coffin299.shinminecart.registry.ModBlocks;
import com.coffin299.shinminecart.registry.ModEntities;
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
        helper.assertTrue(ModBlocks.STABLING_RAIL.get() != null, "stabling rail missing");
        helper.assertTrue(ModBlocks.STATION_RAIL.get() != null, "station rail missing");
        helper.assertTrue(ModBlocks.CALL_BLOCK.get() != null, "call block missing");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void callBlockMovesCartFromStablingToStation(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 2, 1), ModBlocks.STABLING_RAIL.get());
        helper.setBlock(new BlockPos(4, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 2, 1), ModBlocks.STATION_RAIL.get());
        helper.setBlock(new BlockPos(3, 2, 1), ModBlocks.CALL_BLOCK.get());
        BlockPos stabling = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos station = helper.absolutePos(new BlockPos(4, 2, 1));
        BlockPos callPos = helper.absolutePos(new BlockPos(3, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(
                helper.getLevel(),
                stabling.getX() + 0.5D,
                stabling.getY() + 0.1D,
                stabling.getZ() + 0.5D
        );
        helper.getLevel().addFreshEntity(cart);
        CallService.CallResult result = CallService.callCartToStation(helper.getLevel(), callPos);
        helper.assertTrue(result.success(), "call failed");
        helper.assertTrue(
                cart.distanceToSqr(station.getX() + 0.5D, cart.getY(), station.getZ() + 0.5D) < 1.0D,
                "cart not on station, pos=" + cart.position()
        );
        helper.assertTrue(cart.masconNotch() == 0, "called cart notch not zero");
        helper.assertTrue(stabling.equals(cart.homeStablingPos()), "home stabling not recorded");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void callBlockMovesCoupledConsist(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 2, 1), ModBlocks.STABLING_RAIL.get());
        helper.setBlock(new BlockPos(1, 1, 2), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 2, 2), ModBlocks.STABLING_RAIL.get());
        helper.setBlock(new BlockPos(4, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 2, 1), ModBlocks.STATION_RAIL.get());
        helper.setBlock(new BlockPos(4, 1, 2), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 2, 2), ModBlocks.STATION_RAIL.get());
        helper.setBlock(new BlockPos(3, 2, 1), ModBlocks.CALL_BLOCK.get());
        BlockPos stablingA = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos stablingB = helper.absolutePos(new BlockPos(1, 2, 2));
        BlockPos stationA = helper.absolutePos(new BlockPos(4, 2, 1));
        BlockPos stationB = helper.absolutePos(new BlockPos(4, 2, 2));
        BlockPos callPos = helper.absolutePos(new BlockPos(3, 2, 1));
        ShinMineCartEntity lead = ShinMineCartEntity.create(
                helper.getLevel(),
                stablingA.getX() + 0.5D,
                stablingA.getY() + 0.1D,
                stablingA.getZ() + 0.5D
        );
        ShinMineCartEntity follow = ShinMineCartEntity.create(
                helper.getLevel(),
                stablingB.getX() + 0.5D,
                stablingB.getY() + 0.1D,
                stablingB.getZ() + 0.5D
        );
        helper.getLevel().addFreshEntity(lead);
        helper.getLevel().addFreshEntity(follow);
        helper.assertTrue(
                com.coffin299.shinminecart.physics.CartCoupling.toggleCouple(lead, follow),
                "couple failed before call"
        );
        helper.assertTrue(
                CallService.callCartToStation(helper.getLevel(), callPos).success(),
                "coupled call failed"
        );
        boolean leadOnStation =
                lead.distanceToSqr(stationA.getX() + 0.5D, lead.getY(), stationA.getZ() + 0.5D) < 1.0D
                        || lead.distanceToSqr(stationB.getX() + 0.5D, lead.getY(), stationB.getZ() + 0.5D) < 1.0D;
        boolean followOnStation =
                follow.distanceToSqr(stationA.getX() + 0.5D, follow.getY(), stationA.getZ() + 0.5D) < 1.0D
                        || follow.distanceToSqr(stationB.getX() + 0.5D, follow.getY(), stationB.getZ() + 0.5D) < 1.0D;
        helper.assertTrue(leadOnStation, "lead not on station, pos=" + lead.position());
        helper.assertTrue(followOnStation, "follow not on station, pos=" + follow.position());
        helper.assertTrue(
                com.coffin299.shinminecart.physics.CartCoupling.sameConsist(lead, follow),
                "consist uncoupled by call"
        );
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void returnCartGoesToHomeStabling(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 2, 1), ModBlocks.STABLING_RAIL.get());
        helper.setBlock(new BlockPos(4, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 2, 1), ModBlocks.STATION_RAIL.get());
        helper.setBlock(new BlockPos(3, 2, 1), ModBlocks.CALL_BLOCK.get());
        BlockPos stabling = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos station = helper.absolutePos(new BlockPos(4, 2, 1));
        BlockPos callPos = helper.absolutePos(new BlockPos(3, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(
                helper.getLevel(),
                stabling.getX() + 0.5D,
                stabling.getY() + 0.1D,
                stabling.getZ() + 0.5D
        );
        helper.getLevel().addFreshEntity(cart);
        helper.assertTrue(
                CallService.callCartToStation(helper.getLevel(), callPos).success(),
                "call failed before return"
        );
        helper.assertTrue(
                CallService.returnCartToStabling(helper.getLevel(), cart, stabling, callPos),
                "return failed"
        );
        helper.assertTrue(
                cart.distanceToSqr(stabling.getX() + 0.5D, cart.getY(), stabling.getZ() + 0.5D) < 1.0D,
                "cart not on home stabling, pos=" + cart.position()
        );
        helper.assertTrue(
                cart.distanceToSqr(station.getX() + 0.5D, cart.getY(), station.getZ() + 0.5D) > 1.0D,
                "cart still near station"
        );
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
        helper.assertTrue(cart.driveSpeed() < 0.01D, "placed cart is moving");
        helper.assertTrue(cart.masconNotch() == 0, "placed notch is not zero");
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
        // N4 = 16 b/s（0,2,4,8,16...）
        cart.setMasconNotch(4);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(cart.masconNotch() == 4, "notch changed");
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

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void slopeCanBeClimbed(GameTestHelper helper) {
        laySlopeRails(helper);
        BlockPos rail = helper.absolutePos(new BlockPos(1, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(helper.getLevel(), rail.getX() + 0.5D, rail.getY() + 0.1D, rail.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(cart);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(cart), "player could not ride");
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.MANUAL);
        cart.setMasconNotch(4);
        cart.setHeading(new net.minecraft.world.phys.Vec3(0.0D, 0.0D, 1.0D));
        double startY = cart.getY();
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(cart.getY() > startY + 0.6D, "cart did not climb slope, y=" + cart.getY());
            helper.assertTrue(cart.driveSpeed() > 0.5D, "cart stopped on slope, speed=" + cart.driveSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void slopeCanBeDescended(GameTestHelper helper) {
        laySlopeRails(helper);
        BlockPos rail = helper.absolutePos(new BlockPos(1, 3, 6));
        ShinMineCartEntity cart = ShinMineCartEntity.create(helper.getLevel(), rail.getX() + 0.5D, rail.getY() + 0.1D, rail.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(cart);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(cart), "player could not ride");
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.MANUAL);
        cart.setMasconNotch(4);
        cart.setHeading(new net.minecraft.world.phys.Vec3(0.0D, 0.0D, -1.0D));
        double startY = cart.getY();
        double startZ = cart.getZ();
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(cart.getY() < startY - 0.6D, "cart did not descend slope, y=" + cart.getY());
            helper.assertTrue(cart.getZ() < startZ - 0.5D, "cart did not move north, z=" + cart.getZ());
            helper.assertTrue(cart.driveSpeed() > 0.5D, "cart stopped while descending, speed=" + cart.driveSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void reverseMovesBackward(GameTestHelper helper) {
        layStraightRails(helper, 24);
        BlockPos rail = helper.absolutePos(new BlockPos(1, 2, 8));
        ShinMineCartEntity cart = ShinMineCartEntity.create(helper.getLevel(), rail.getX() + 0.5D, rail.getY() + 0.1D, rail.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(cart);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(cart), "player could not ride");
        cart.setHeading(new net.minecraft.world.phys.Vec3(0.0D, 0.0D, 1.0D));
        cart.setReverse(true);
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.MANUAL);
        cart.setMasconNotch(4);
        double startZ = cart.getZ();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(cart.getZ() < startZ - 0.5D, "reverse did not move backward, z=" + cart.getZ());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void stopMarkerFindsUnpoweredRail(GameTestHelper helper) {
        layStraightRails(helper, 24);
        helper.setBlock(
                new BlockPos(1, 2, 12),
                Blocks.POWERED_RAIL.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.PoweredRailBlock.SHAPE, RailShape.NORTH_SOUTH)
                        .setValue(net.minecraft.world.level.block.PoweredRailBlock.POWERED, false)
        );
        BlockPos rail = helper.absolutePos(new BlockPos(1, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(helper.getLevel(), rail.getX() + 0.5D, rail.getY() + 0.1D, rail.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(cart);
        cart.setHeading(new net.minecraft.world.phys.Vec3(0.0D, 0.0D, 1.0D));
        double distance = RailPathAnalyzer.lookAheadUnpoweredPoweredRail(
                helper.getLevel(),
                cart.position(),
                cart.travelHeading(),
                cart,
                128.0D
        );
        helper.assertTrue(distance > 8.0D && distance < 14.0D, "stop marker distance wrong: " + distance);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void boardingResetsMasconToZero(GameTestHelper helper) {
        layStraightRails(helper, 8);
        BlockPos rail = helper.absolutePos(new BlockPos(1, 2, 1));
        ShinMineCartEntity cart = ShinMineCartEntity.create(helper.getLevel(), rail.getX() + 0.5D, rail.getY() + 0.1D, rail.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(cart);
        cart.setMasconNotch(4);
        cart.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.AUTO);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(cart), "player could not ride");
        helper.assertTrue(cart.masconNotch() == 0, "boarding did not reset mascon");
        helper.assertTrue(cart.driveMode() == com.coffin299.shinminecart.physics.DriveMode.MANUAL, "boarding did not force manual");
        helper.assertTrue(cart.masconInputLocked(), "boarding lock missing");
        // 乗車直後の残留入力は無視して 0 のまま
        cart.adjustMasconNotch(1);
        helper.assertTrue(cart.masconNotch() == 0, "locked mascon accepted input");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void middleCartCannotAdjustMascon(GameTestHelper helper) {
        layStraightRails(helper, 16);
        BlockPos a = helper.absolutePos(new BlockPos(1, 2, 3));
        BlockPos b = helper.absolutePos(new BlockPos(1, 2, 4));
        BlockPos c = helper.absolutePos(new BlockPos(1, 2, 5));
        ShinMineCartEntity front = ShinMineCartEntity.create(helper.getLevel(), a.getX() + 0.5D, a.getY() + 0.1D, a.getZ() + 0.5D);
        ShinMineCartEntity middle = ShinMineCartEntity.create(helper.getLevel(), b.getX() + 0.5D, b.getY() + 0.1D, b.getZ() + 0.5D);
        ShinMineCartEntity rear = ShinMineCartEntity.create(helper.getLevel(), c.getX() + 0.5D, c.getY() + 0.1D, c.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(front);
        helper.getLevel().addFreshEntity(middle);
        helper.getLevel().addFreshEntity(rear);
        helper.assertTrue(com.coffin299.shinminecart.physics.CartCoupling.toggleCouple(front, middle), "front-middle couple failed");
        helper.assertTrue(com.coffin299.shinminecart.physics.CartCoupling.toggleCouple(middle, rear), "middle-rear couple failed");
        helper.assertTrue(middle.canOperateDrive() == false, "middle should not drive");
        helper.assertTrue(front.canOperateDrive(), "front should drive");
        helper.assertTrue(rear.canOperateDrive(), "rear should drive");
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(middle), "player could not ride middle");
        middle.adjustMasconNotch(1);
        middle.setEmergencyBrakeHeld(true);
        middle.toggleReverse();
        middle.toggleDriveMode();
        helper.assertTrue(middle.masconNotch() == 0, "middle mascon changed");
        helper.assertTrue(!middle.emergencyBrake(), "middle emergency allowed");
        helper.assertTrue(!middle.reverse(), "middle reverse allowed");
        helper.assertTrue(middle.driveMode() == com.coffin299.shinminecart.physics.DriveMode.MANUAL, "middle mode changed");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void coupledCartFollows(GameTestHelper helper) {
        layStraightRails(helper, 24);
        BlockPos a = helper.absolutePos(new BlockPos(1, 2, 4));
        BlockPos b = helper.absolutePos(new BlockPos(1, 2, 5));
        ShinMineCartEntity lead = ShinMineCartEntity.create(helper.getLevel(), a.getX() + 0.5D, a.getY() + 0.1D, a.getZ() + 0.5D);
        ShinMineCartEntity follow = ShinMineCartEntity.create(helper.getLevel(), b.getX() + 0.5D, b.getY() + 0.1D, b.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(lead);
        helper.getLevel().addFreshEntity(follow);
        lead.setHeading(new net.minecraft.world.phys.Vec3(0.0D, 0.0D, 1.0D));
        follow.setHeading(new net.minecraft.world.phys.Vec3(0.0D, 0.0D, 1.0D));
        helper.assertTrue(com.coffin299.shinminecart.physics.CartCoupling.toggleCouple(lead, follow), "couple failed");
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(player.startRiding(lead), "player could not ride");
        lead.setDriveMode(com.coffin299.shinminecart.physics.DriveMode.MANUAL);
        lead.setMasconNotch(4);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(lead.consistSize() == 2, "consist size " + lead.consistSize());
            helper.assertTrue(follow.getZ() > a.getZ() + 0.4D, "follower did not move, z=" + follow.getZ());
            helper.succeed();
        });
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

    private static void laySlopeRails(GameTestHelper helper) {
        for (int z = 0; z < 4; z++) {
            helper.setBlock(new BlockPos(1, 1, z), Blocks.STONE);
            helper.setBlock(new BlockPos(1, 2, z), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        }
        helper.setBlock(new BlockPos(1, 1, 4), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 2, 4), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.ASCENDING_SOUTH));
        helper.setBlock(new BlockPos(1, 2, 5), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 3, 5), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        helper.setBlock(new BlockPos(1, 2, 6), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 3, 6), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
    }
}

package dev.aeroscapes.season;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

public final class SanctuaryReturn {
  private SanctuaryReturn() {}

  public static boolean canCast(ServerPlayer player) {
    if (destination(player) != null) return true;
    failed(player);
    return false;
  }

  public static void finish(ServerPlayer player) {
    var destination = destination(player);
    if (destination == null) {
      failed(player);
      return;
    }
    player.stopRiding();
    player.changeDimension(
        new DimensionTransition(
            destination.newLevel(),
            destination.pos(),
            Vec3.ZERO,
            player.getYRot(),
            player.getXRot(),
            DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET)));
  }

  @Nullable
  private static DimensionTransition destination(ServerPlayer player) {
    if (!player.isAlive() || player.level().dimension() == Level.OVERWORLD) return null;
    var server = player.serverLevel().getServer();
    var spawn = player.getRespawnPosition();
    var savedLevel = server.getLevel(player.getRespawnDimension());
    if (spawn == null || savedLevel == null || !savedLevel.getWorldBorder().isWithinBounds(spawn)) {
      return null;
    }

    // Validate the recorded bed or anchor without consuming an anchor charge.
    var saved = player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
    if (saved.missingRespawnBlock() || saved.newLevel() != savedLevel) return null;
    var destination =
        savedLevel.dimension() == Level.OVERWORLD
            ? saved
            : new DimensionTransition(server.overworld(), player, DimensionTransition.DO_NOTHING);

    var level = destination.newLevel();
    var feet = BlockPos.containing(destination.pos());
    if (!level.isInWorldBounds(feet)
        || level.getBlockState(feet).is(BlockTags.INVALID_SPAWN_INSIDE)
        || level.getBlockState(feet.above()).is(BlockTags.INVALID_SPAWN_INSIDE)
        || DismountHelper.findSafeDismountLocation(player.getType(), level, feet, true) == null
        || !DismountHelper.canDismountTo(level, destination.pos(), player, Pose.STANDING)) {
      return null;
    }
    return destination;
  }

  private static void failed(ServerPlayer player) {
    player.displayClientMessage(Component.translatable("commands.teleport.invalidPosition"), false);
  }
}

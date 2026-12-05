package dev.aeroscapes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.maxhenkel.corpse.corelib.death.PlayerDeathEvent;
import de.maxhenkel.corpse.entities.CorpseEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.mixinterface.respawn_point.ServerPlayerRespawnExtension;
import dev.ryanhcode.sable.sublevel.tracking_points.SubLevelTrackingPointSavedData;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "de.maxhenkel.corpse.events.DeathEvents", remap = false)
public abstract class CorpseDeathPlacementMixin {
  @WrapOperation(
      method = "playerDeath",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$placeRecoverableBody(
      ServerLevel level, Entity entity, Operation<Boolean> spawn, PlayerDeathEvent event) {
    var player = event.getPlayer();
    if (event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)
        && entity instanceof CorpseEntity body
        && !body.isEmpty()) {
      var recovery = aeroscapes$resolveBodyRespawn(player);
      ServerLevel recoveryLevel = recovery.newLevel();
      if (recoveryLevel != level) {
        var moved = new CorpseEntity(recoveryLevel);
        moved.load(body.saveWithoutId(new CompoundTag()));
        body = moved;
      }
      body.setPos(recovery.pos());
      return spawn.call(recoveryLevel, body);
    }

    if (ModList.get().isLoaded("sable")) {
      var ship = Sable.HELPER.getTrackingOrVehicleSubLevel(player);
      if (ship != null && !ship.isRemoved()) {
        Vec3 feet = player.position();
        if (Sable.HELPER.getContaining(level, feet) != ship) {
          feet = ship.logicalPose().transformPositionInverse(feet);
        }
        entity.setPos(feet);
      }
    }
    return spawn.call(level, entity);
  }

  @Unique
  private static DimensionTransition aeroscapes$resolveBodyRespawn(ServerPlayer player) {
    if (ModList.get().isLoaded("sable")
        && player instanceof ServerPlayerRespawnExtension extension) {
      var pointId = extension.sable$getRespawnPoint();
      if (pointId != null) {
        var server = player.serverLevel().getServer();
        var respawnLevel = server.getLevel(player.getRespawnDimension());
        if (respawnLevel == null || player.getRespawnPosition() == null) {
          return new DimensionTransition(
              server.overworld(), player, DimensionTransition.DO_NOTHING);
        }
        var position = aeroscapes$trackedRespawnPosition(respawnLevel, player, pointId);
        if (position == null) {
          return DimensionTransition.missingRespawnBlock(
              server.overworld(), player, DimensionTransition.DO_NOTHING);
        }
        return new DimensionTransition(
            respawnLevel,
            position,
            Vec3.ZERO,
            player.getRespawnAngle(),
            0,
            DimensionTransition.DO_NOTHING);
      }
    }
    // A recovery lookup must not use a respawn-anchor charge.
    return player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
  }

  @Unique
  private static @Nullable Vec3 aeroscapes$trackedRespawnPosition(
      ServerLevel level, ServerPlayer player, UUID pointId) {
    var container = SubLevelContainer.getContainer(level);
    if (container == null) return null;
    // The native player transition would also queue a freeze or clear the saved point.
    var point = SubLevelTrackingPointSavedData.getOrLoad(level).take(pointId, false);
    if (point == null) return null;

    Vec3 anchor;
    if (point.subLevelId() != null) {
      var ship = container.getSubLevel(point.subLevelId());
      if (ship == null || ship.isRemoved() || point.localAnchor() == null) return null;
      anchor = JOMLConversion.toMojang(point.localAnchor());
    } else {
      anchor = JOMLConversion.toMojang(point.position());
    }
    return ServerPlayer.findRespawnAndUseSpawnBlock(
            level,
            BlockPos.containing(anchor),
            player.getRespawnAngle(),
            player.isRespawnForced(),
            true)
        .map(ServerPlayer.RespawnPosAngle::position)
        .orElse(null);
  }
}

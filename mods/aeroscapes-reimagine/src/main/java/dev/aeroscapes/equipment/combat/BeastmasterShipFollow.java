package dev.aeroscapes.equipment.combat;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

final class BeastmasterShipFollow {
  private static final int SHORE_RADIUS = 96;
  private static final int MAX_STEP = 48;
  private static final int DEPARTURE_TICKS = 20 * 60;
  private static final WeakHashMap<PathfinderMob, DeckDeparture> DEPARTURES = new WeakHashMap<>();

  private BeastmasterShipFollow() {}

  static void teleported(EntityTeleportEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) clear(player);
  }

  static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) clear(player);
  }

  static void clear(ServerPlayer player) {
    DEPARTURES.values().removeIf(departure -> departure.owner().equals(player.getUUID()));
  }

  static boolean follow(PathfinderMob mob, @Nullable ServerPlayer owner) {
    if (owner == null
        || !owner.isAlive()
        || !mob.isAlive()
        || owner.isSpectator()
        || mob.level() != owner.level()
        || mob.isPassenger()
        || mob.isVehicle()
        || mob.isLeashed()
        || mob instanceof Wolf wolf && wolf.isOrderedToSit()) {
      DEPARTURES.remove(mob);
      return false;
    }
    ServerLevel level = owner.serverLevel();
    var ship = Sable.HELPER.getTrackingSubLevel(mob);
    var ownerShip = Sable.HELPER.getTrackingOrVehicleSubLevel(owner);
    if (ship == null || ownerShip != null && ownerShip != ship) {
      DEPARTURES.remove(mob);
      return false;
    }
    Vec3 ownerPosition = Sable.HELPER.projectOutOfSubLevel(level, owner.position());
    long now = level.getGameTime();
    if (ownerShip == ship) {
      DEPARTURES.put(
          mob,
          new DeckDeparture(
              owner.getUUID(), ship.getUniqueId(), ownerPosition, now + DEPARTURE_TICKS));
      return false;
    }
    var departure = DEPARTURES.get(mob);
    if (departure == null) return false;
    if (!departure.owner().equals(owner.getUUID())
        || !departure.ship().equals(ship.getUniqueId())
        || departure.until() < now
        || departure.lastOwnerPosition().distanceToSqr(ownerPosition) > MAX_STEP * MAX_STEP
        || ownerPosition
                .subtract(Sable.HELPER.projectOutOfSubLevel(level, mob.position()))
                .horizontalDistanceSqr()
            > SHORE_RADIUS * SHORE_RADIUS) {
      DEPARTURES.remove(mob);
      return false;
    }
    DEPARTURES.put(
        mob,
        new DeckDeparture(departure.owner(), departure.ship(), ownerPosition, departure.until()));
    if (!owner.onGround()
        || owner.isInLiquid()
        || owner.isInFluidType()
        || owner.isPassenger()
        || Sable.HELPER.getContaining(owner) != null) return false;
    Vec3 destination = BeastmasterCompanions.shoreLandingNear(owner, mob);
    if (destination == null) return false;
    DEPARTURES.remove(mob);
    var movement = (EntityMovementExtension) mob;
    movement.sable$setTrackingSubLevel(null);
    movement.sable$setLastTrackingSubLevelID(null);
    mob.getNavigation().stop();
    mob.setTarget(null);
    mob.setDeltaMovement(Vec3.ZERO);
    mob.resetFallDistance();
    mob.teleportTo(destination.x, destination.y, destination.z);
    return true;
  }

  private record DeckDeparture(UUID owner, UUID ship, Vec3 lastOwnerPosition, long until) {}
}

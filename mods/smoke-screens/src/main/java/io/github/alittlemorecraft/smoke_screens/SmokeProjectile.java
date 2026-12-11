package io.github.alittlemorecraft.smoke_screens;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class SmokeProjectile extends ThrowableItemProjectile {
  private static final int FLIGHT_LIMIT = 100;
  private static final float ENTITY_HIT_MARGIN = 0.3F;

  SmokeProjectile(EntityType<? extends SmokeProjectile> type, Level level) {
    super(type, level);
  }

  SmokeProjectile(Level level, LivingEntity thrower, ItemStack stack) {
    super(SmokeItems.PROJECTILE.get(), thrower, level);
    setItem(stack.copyWithCount(1));
  }

  @Override
  protected Item getDefaultItem() {
    return SmokeItems.BOMB.get();
  }

  @Override
  public void tick() {
    if (level() instanceof ServerLevel server) {
      if (tickCount >= FLIGHT_LIMIT) {
        discard();
        return;
      }
      if (getItem().is(SmokeItems.DISPERSER.get())) {
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        Vec3 start = SmokeCoordinates.world(server, position());
        Vec3 end = SmokeCoordinates.world(server, collisionPoint(hit));
        if (SmokeArrows.thinOnEntry(server, start, end)) {
          discard();
          return;
        }
      }
    }
    super.tick();
  }

  @Override
  protected ProjectileDeflection hitTargetOrDeflectSelf(HitResult hit) {
    if (level() instanceof ServerLevel server) {
      ItemStack stack = getItem();
      if (!stack.is(SmokeItems.DISPERSER.get())) {
        var center =
            hit instanceof BlockHitResult block
                ? SmokeCoordinates.impact(server, block)
                : SmokeCoordinates.world(server, collisionPoint(hit));
        SmokeArrows.createCloud(server, center, SmokeItems.load(stack));
      }
      discard();
    }
    return ProjectileDeflection.NONE;
  }

  private Vec3 collisionPoint(HitResult hit) {
    if (!(hit instanceof EntityHitResult entity)) return hit.getLocation();
    // The vanilla entity result retains the target's origin, not the entry into its hitbox.
    return entity
        .getEntity()
        .getBoundingBox()
        .inflate(ENTITY_HIT_MARGIN)
        .clip(position(), position().add(getDeltaMovement()))
        .orElse(position());
  }
}

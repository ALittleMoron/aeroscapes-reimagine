package dev.aeroscapes.equipment.combat;

import dev.aeroscapes.equipment.combat.client.PoisonDartRenderer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class PoisonDartEntity extends ThrowableItemProjectile {
  public PoisonDartEntity(EntityType<? extends PoisonDartEntity> type, Level level) {
    super(type, level);
  }

  public PoisonDartEntity(Level level, LivingEntity owner) {
    super(Poisoner.DART_ENTITY.get(), owner, level);
  }

  @Override
  protected Item getDefaultItem() {
    return Poisoner.DART_ITEM.get();
  }

  @Override
  protected void onHit(HitResult hit) {
    super.onHit(hit);
    if (!level().isClientSide()) discard();
  }

  @Override
  protected void onHitEntity(EntityHitResult hit) {
    if (getOwner() instanceof ServerPlayer actor && hit.getEntity() instanceof LivingEntity target)
      Poisoner.apply(actor, target, 100, 0);
  }

  @Override
  public void tick() {
    super.tick();
    if (!level().isClientSide() && tickCount >= 60) discard();
  }

  @EventBusSubscriber(modid = Poisoner.NAMESPACE, value = Dist.CLIENT)
  public static final class ClientRenderer {
    private ClientRenderer() {}

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
      event.registerEntityRenderer(Poisoner.DART_ENTITY.get(), PoisonDartRenderer::new);
    }
  }
}

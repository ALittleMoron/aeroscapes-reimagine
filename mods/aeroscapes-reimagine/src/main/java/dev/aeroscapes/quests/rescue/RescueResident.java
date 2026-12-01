package dev.aeroscapes.quests.rescue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

public final class RescueResident extends PathfinderMob {
  private static final String NAMESPACE = "aeroscapes_reimagine";
  private static final String NAME = "rescue_resident";
  private static final DeferredRegister<EntityType<?>> TYPES =
      DeferredRegister.create(Registries.ENTITY_TYPE, NAMESPACE);
  public static final DeferredHolder<EntityType<?>, EntityType<RescueResident>> TYPE =
      TYPES.register(
          NAME,
          () ->
              EntityType.Builder.of(RescueResident::new, MobCategory.MISC)
                  .sized(0.6F, 1.9F)
                  .clientTrackingRange(8)
                  .build(NAMESPACE + ":" + NAME));
  private static final DustParticleOptions FLARE =
      new DustParticleOptions(new Vector3f(1.0F, 0.13F, 0.04F), 4.0F);

  private @Nullable BlockPos site;
  private @Nullable BlockPos signal;

  private RescueResident(EntityType<? extends RescueResident> type, Level level) {
    super(type, level);
  }

  static void register(IEventBus bus) {
    TYPES.register(bus);
    bus.addListener(RescueResident::attributes);
  }

  private static void attributes(EntityAttributeCreationEvent event) {
    event.put(TYPE.get(), createMobAttributes().build());
  }

  public static void spawn(
      WorldGenLevel level, BlockPos site, BlockPos position, BlockPos signal, Direction facing) {
    var resident = TYPE.get().create(level.getLevel());
    if (resident == null) return;
    resident.site = site.immutable();
    resident.signal = signal.immutable();
    resident.moveTo(position, facing.toYRot(), 0);
    resident.setPersistenceRequired();
    resident.setInvulnerable(true);
    resident.setNoAi(true);
    level.addFreshEntity(resident);
  }

  @Nullable
  BlockPos site() {
    return site;
  }

  boolean canTalk(ServerPlayer player) {
    return site != null
        && isAlive()
        && player.level() == level()
        && player.isAlive()
        && !player.isSpectator()
        && player.canInteractWithEntity(this, 0.5)
        && player.hasLineOfSight(this);
  }

  @Override
  protected InteractionResult mobInteract(Player player, InteractionHand hand) {
    if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
    if (player instanceof ServerPlayer serverPlayer && canTalk(serverPlayer)) {
      RescueNetwork.open(serverPlayer, this, null);
    }
    return InteractionResult.sidedSuccess(level().isClientSide());
  }

  @Override
  public boolean isPushable() {
    return false;
  }

  @Override
  public void tick() {
    super.tick();
    if (tickCount % 24 != 0 || signal == null || !(level() instanceof ServerLevel level)) return;
    var marker = level.getBlockState(signal);
    if (!marker.is(Blocks.RED_WALL_BANNER) && !marker.is(Blocks.RED_WOOL)) return;
    double x = signal.getX() + 0.5;
    double y = signal.getY() + 2.0;
    double z = signal.getZ() + 0.5;
    for (var player : level.players()) {
      level.sendParticles(player, FLARE, true, x, y, z, 14, 0.38, 1.05, 0.38, 0.045);
    }
  }

  @Override
  public void addAdditionalSaveData(CompoundTag tag) {
    super.addAdditionalSaveData(tag);
    if (site != null) tag.putLong("Camp", site.asLong());
    if (signal != null) tag.putLong("Signal", signal.asLong());
  }

  @Override
  public void readAdditionalSaveData(CompoundTag tag) {
    super.readAdditionalSaveData(tag);
    site = tag.contains("Camp", Tag.TAG_LONG) ? BlockPos.of(tag.getLong("Camp")) : null;
    signal = tag.contains("Signal", Tag.TAG_LONG) ? BlockPos.of(tag.getLong("Signal")) : null;
  }
}

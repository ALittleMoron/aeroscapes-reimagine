package io.github.alittlemorecraft.smoke_screens;

import io.github.alittlemorecraft.smoke_screens.client.SmokeCloudRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Server-owned sight obstruction. A mob can finish its last known path through smoke. */
public final class SmokeArrows {
  private static final String ARROW = "smoke_arrow";
  private static final String SMOKE = "aeroscapes_reimagine:" + ARROW;
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems("aeroscapes_reimagine");
  private static final DeferredItem<Ammo> ITEM = ITEMS.registerItem(ARROW, Ammo::new);
  private static final DeferredRegister<ParticleType<?>> PARTICLES =
      DeferredRegister.create(Registries.PARTICLE_TYPE, "aeroscapes_reimagine");
  public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SMOKE_SCREEN =
      PARTICLES.register("smoke_screen", () -> new SimpleParticleType(false));
  private static final DeferredRegister<CreativeModeTab> TABS =
      DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SmokeScreensMod.ID);
  private static Component tooltip =
      Component.translatable("item.smoke_screens.smoke_arrow.tooltip");
  private static boolean standaloneTab = true;

  static {
    TABS.register(
        "equipment",
        () ->
            CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.smoke_screens"))
                .icon(() -> new ItemStack(arrowItem()))
                .displayItems(
                    (parameters, output) -> {
                      if (standaloneTab) output.accept(arrowItem());
                    })
                .build());
  }

  private static final int DURATION_TICKS = 100;
  public static final double RADIUS = 2.5;
  private static final Map<ServerLevel, List<Cloud>> CLOUDS = new WeakHashMap<>();

  public record Cloud(ResourceLocation dimension, Vec3 center, long end, boolean active)
      implements CustomPacketPayload {
    private static final Type<Cloud> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "smoke_cloud"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Vec3> CENTER =
        StreamCodec.of(
            (buffer, position) ->
                buffer.writeDouble(position.x).writeDouble(position.y).writeDouble(position.z),
            buffer -> new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));
    private static final StreamCodec<RegistryFriendlyByteBuf, Cloud> CODEC =
        StreamCodec.composite(
            ResourceLocation.STREAM_CODEC,
            Cloud::dimension,
            CENTER,
            Cloud::center,
            ByteBufCodecs.VAR_LONG,
            Cloud::end,
            ByteBufCodecs.BOOL,
            Cloud::active,
            Cloud::new);

    @Override
    public Type<Cloud> type() {
      return TYPE;
    }
  }

  private SmokeArrows() {}

  static void registerContent(IEventBus modBus) {
    ITEMS.register(modBus);
    PARTICLES.register(modBus);
    TABS.register(modBus);
    modBus.addListener(SmokeArrows::registerCloudPayload);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SmokeArrows::impact);
    NeoForge.EVENT_BUS.addListener(SmokeArrows::tick);
  }

  private static void registerCloudPayload(RegisterPayloadHandlersEvent event) {
    event
        .registrar("1")
        .playToClient(
            Cloud.TYPE, Cloud.CODEC, (cloud, context) -> SmokeCloudRenderer.accept(cloud));
  }

  /** During mod construction, delegate tab placement and the usage tooltip to the integration. */
  public static void useExternalPresentation(Component usageTooltip) {
    tooltip = Objects.requireNonNull(usageTooltip);
    standaloneTab = false;
  }

  public static Item arrowItem() {
    return ITEM.get();
  }

  public static boolean isCraftedSmoke(ItemStack ammo) {
    return ammo.is(ITEM.get());
  }

  public static boolean isSmoke(ItemStack ammo) {
    return isCraftedSmoke(ammo)
        || ammo.is(Items.ARROW)
            && ammo.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(SMOKE);
  }

  public static void afterSpawn(Entity projectile, ItemStack weapon, ItemStack ammo) {
    if (!(projectile instanceof AbstractArrow arrow)
        || arrow.getType() != EntityType.ARROW
        || !(arrow.getOwner() instanceof ServerPlayer player)
        || !weapon.is(Items.BOW)
        || !isSmoke(ammo)) return;
    if (isCraftedSmoke(ammo) && player.hasInfiniteMaterials()
        || arrow.pickup == AbstractArrow.Pickup.ALLOWED
            && !ammo.has(DataComponents.INTANGIBLE_PROJECTILE)) {
      arrow.getPersistentData().putBoolean(SMOKE, true);
      arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
    }
  }

  private static void impact(ProjectileImpactEvent event) {
    if (!(event.getProjectile() instanceof AbstractArrow arrow)
        || !(arrow.level() instanceof ServerLevel level)
        || !(event.getRayTraceResult() instanceof BlockHitResult hit)
        || !arrow.getPersistentData().getBoolean(SMOKE)) return;
    arrow.getPersistentData().remove(SMOKE);
    createCloud(level, hit.getLocation().relative(hit.getDirection(), 0.25));
  }

  /** Creates the standard five-second cloud on the server thread and sends it to nearby clients. */
  public static void createCloud(ServerLevel level, Vec3 center) {
    var cloud =
        new Cloud(level.dimension().location(), center, level.getGameTime() + DURATION_TICKS, true);
    CLOUDS.computeIfAbsent(level, ignored -> new ArrayList<>()).add(cloud);
    show(level, cloud);
  }

  public static boolean obscures(Mob viewer, Entity target) {
    if (!(viewer instanceof Enemy)
        || !(target instanceof ServerPlayer)
        || !(viewer.level() instanceof ServerLevel level)
        || target.level() != level) return false;
    var clouds = CLOUDS.get(level);
    if (clouds == null) return false;
    Vec3 eye = viewer.getEyePosition();
    Vec3 destination = target.getEyePosition();
    long now = level.getGameTime();
    for (Cloud cloud : clouds) {
      if (cloud.end() > now && coversSightLine(cloud.center(), eye, destination)) return true;
    }
    return false;
  }

  public static boolean coversSightLine(Vec3 center, Vec3 eye, Vec3 target) {
    Vec3 ray = target.subtract(eye);
    Vec3 offset = center.subtract(eye);
    double length = ray.lengthSqr();
    if (length < 1.0E-6) return false;
    double nearest = Math.clamp(offset.dot(ray) / length, 0.0, 1.0);
    return ray.scale(nearest).distanceToSqr(offset) < RADIUS * RADIUS;
  }

  private static void tick(LevelTickEvent.Post event) {
    if (!(event.getLevel() instanceof ServerLevel level)) return;
    var clouds = CLOUDS.get(level);
    if (clouds == null) return;
    long now = level.getGameTime();
    clouds.removeIf(
        cloud -> {
          if (cloud.end() > now) return false;
          broadcast(level, new Cloud(cloud.dimension(), cloud.center(), cloud.end(), false));
          return true;
        });
    if (clouds.isEmpty()) CLOUDS.remove(level);
    if (now % 4 == 0) {
      for (Cloud cloud : clouds) show(level, cloud);
    }
  }

  private static final class Ammo extends ArrowItem {
    private Ammo(Item.Properties properties) {
      super(properties);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(SmokeArrows.tooltip);
    }
  }

  private static void show(ServerLevel level, Cloud cloud) {
    Vec3 center = cloud.center();
    broadcast(level, cloud);
    int count = Math.clamp(cloud.end() - level.getGameTime(), 1, 6);
    level.sendParticles(
        SMOKE_SCREEN.get(), center.x, center.y + 0.45, center.z, count, 1.35, 0.90, 1.35, 0.018);
  }

  private static void broadcast(ServerLevel level, Cloud cloud) {
    Vec3 center = cloud.center();
    double distance =
        Math.max(64.0, 16.0 * (level.getServer().getPlayerList().getViewDistance() + 1));
    PacketDistributor.sendToPlayersNear(level, null, center.x, center.y, center.z, distance, cloud);
  }
}

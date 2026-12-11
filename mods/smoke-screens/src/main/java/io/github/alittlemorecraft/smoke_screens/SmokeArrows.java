package io.github.alittlemorecraft.smoke_screens;

import io.github.alittlemorecraft.smoke_screens.client.SmokeCloudRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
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
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Server-owned sight obstruction. A mob can finish its last known path through smoke. */
public final class SmokeArrows {
  private static final String ARROW = "smoke_arrow";
  private static final String SMOKE = "aeroscapes_reimagine:" + ARROW;
  private static final String ARROW_LOAD = "smoke_screens:load";
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems("aeroscapes_reimagine");
  private static final DeferredItem<Ammo> ITEM = ITEMS.registerItem(ARROW, Ammo::new);
  private static final DeferredRegister<CreativeModeTab> TABS =
      DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SmokeScreensMod.ID);
  private static Component tooltip =
      Component.translatable("item.smoke_screens.smoke_arrow.tooltip");

  static {
    TABS.register(
        "equipment",
        () ->
            CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.smoke_screens"))
                .icon(() -> new ItemStack(arrowItem()))
                .displayItems((parameters, output) -> SmokeItems.creativeItems(output::accept))
                .build());
  }

  private static final int THIN_TICKS = 50;
  private static final int THIN_FADE_IN = 8;
  private static final int THIN_FADE_OUT = 12;
  private static final double DISPERSER_REACH = 1.5;
  public static final double RADIUS = 2.5;
  private static final Map<ServerLevel, List<Cloud>> CLOUDS = new WeakHashMap<>();
  private static long nextCloudId;

  public record Cloud(
      ResourceLocation dimension,
      long id,
      Vec3 center,
      float radius,
      long start,
      long end,
      long thinnedAt,
      long thinnedUntil,
      float thinningFrom,
      boolean active)
      implements CustomPacketPayload {
    private static final Type<Cloud> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "smoke_cloud"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Cloud> CODEC =
        StreamCodec.of(
            (buffer, cloud) -> {
              buffer.writeResourceLocation(cloud.dimension());
              buffer.writeVarLong(cloud.id());
              buffer.writeDouble(cloud.center().x);
              buffer.writeDouble(cloud.center().y);
              buffer.writeDouble(cloud.center().z);
              buffer.writeFloat(cloud.radius());
              buffer.writeVarLong(cloud.start());
              buffer.writeVarLong(cloud.end());
              buffer.writeVarLong(cloud.thinnedAt());
              buffer.writeVarLong(cloud.thinnedUntil());
              buffer.writeFloat(cloud.thinningFrom());
              buffer.writeBoolean(cloud.active());
            },
            buffer ->
                new Cloud(
                    buffer.readResourceLocation(),
                    buffer.readVarLong(),
                    new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
                    buffer.readFloat(),
                    buffer.readVarLong(),
                    buffer.readVarLong(),
                    buffer.readVarLong(),
                    buffer.readVarLong(),
                    buffer.readFloat(),
                    buffer.readBoolean()));

    @Override
    public Type<Cloud> type() {
      return TYPE;
    }

    public boolean isThinned(long now) {
      return thinnedUntil > now;
    }

    public float thinning(double time) {
      if (thinnedUntil == 0 || time < thinnedAt) return 0.0F;
      double fade = Math.clamp((time - thinnedAt) / THIN_FADE_IN, 0.0, 1.0);
      double progress = fade * fade * (3.0 - 2.0 * fade);
      double recovery = Math.clamp((time - thinnedUntil) / THIN_FADE_OUT, 0.0, 1.0);
      double remaining = 1.0 - recovery * recovery * (3.0 - 2.0 * recovery);
      return (float) ((thinningFrom + (1.0 - thinningFrom) * progress) * remaining);
    }

    private Cloud withThinning(long now, long until) {
      boolean refresh = isThinned(now);
      return new Cloud(
          dimension,
          id,
          center,
          radius,
          start,
          end,
          refresh ? thinnedAt : now,
          until,
          refresh ? thinningFrom : thinning(now),
          active);
    }

    private Cloud expired() {
      return new Cloud(
          dimension, id, center, radius, start, end, thinnedAt, thinnedUntil, thinningFrom, false);
    }
  }

  private SmokeArrows() {}

  static void registerContent(IEventBus modBus) {
    ITEMS.register(modBus);
    TABS.register(modBus);
    modBus.addListener(SmokeArrows::registerCloudPayload);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SmokeArrows::impact);
    NeoForge.EVENT_BUS.addListener(SmokeArrows::windBurst);
    NeoForge.EVENT_BUS.addListener(SmokeArrows::tick);
  }

  private static void registerCloudPayload(RegisterPayloadHandlersEvent event) {
    event
        .registrar("3")
        .playToClient(
            Cloud.TYPE, Cloud.CODEC, (cloud, context) -> SmokeCloudRenderer.accept(cloud));
  }

  /** Supplies the pack-specific usage tooltip during mod construction. */
  public static void useExternalArrowHint(Component usageTooltip) {
    tooltip = Objects.requireNonNull(usageTooltip);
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
      arrow.getPersistentData().putString(ARROW_LOAD, SmokeItems.load(ammo).getSerializedName());
      arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
    }
  }

  private static void impact(ProjectileImpactEvent event) {
    if (!(event.getProjectile() instanceof AbstractArrow arrow)
        || !(arrow.level() instanceof ServerLevel level)
        || !(event.getRayTraceResult() instanceof BlockHitResult hit)
        || !arrow.getPersistentData().getBoolean(SMOKE)) return;
    SmokeLoad load = SmokeLoad.saved(arrow.getPersistentData().getString(ARROW_LOAD));
    arrow.getPersistentData().remove(SMOKE);
    arrow.getPersistentData().remove(ARROW_LOAD);
    createCloud(level, SmokeCoordinates.impact(level, hit), load);
  }

  /** Creates the base cloud at a world-space position on the server thread. */
  public static void createCloud(ServerLevel level, Vec3 center) {
    createCloud(level, center, SmokeLoad.SMALL_SHORT);
  }

  static void createCloud(ServerLevel level, Vec3 center, SmokeLoad load) {
    long now = level.getGameTime();
    var cloud =
        new Cloud(
            level.dimension().location(),
            ++nextCloudId,
            center,
            load.radius(),
            now,
            now + load.seconds() * 20L,
            0L,
            0L,
            0.0F,
            true);
    CLOUDS.computeIfAbsent(level, ignored -> new ArrayList<>()).add(cloud);
    broadcast(level, cloud);
    level.playSound(
        null,
        center.x,
        center.y,
        center.z,
        SmokeItems.DEPLOY.get(),
        SoundSource.PLAYERS,
        0.8F,
        0.95F);
  }

  static boolean thinOnEntry(ServerLevel level, Vec3 from, Vec3 to) {
    var clouds = CLOUDS.get(level);
    if (clouds == null) return false;
    Vec3 ray = to.subtract(from);
    double length = ray.length();
    if (length < 1.0E-6) return false;
    Vec3 direction = ray.scale(1.0 / length);
    long now = level.getGameTime();
    double first = Double.POSITIVE_INFINITY;
    for (Cloud cloud : clouds) {
      if (cloud.end() <= now) continue;
      Vec3 offset = from.subtract(cloud.center());
      double outside = offset.lengthSqr() - cloud.radius() * cloud.radius();
      if (outside <= 0.0) {
        first = 0.0;
        break;
      }
      double along = offset.dot(direction);
      double discriminant = along * along - outside;
      if (along < 0.0 && discriminant >= 0.0) {
        first = Math.min(first, -along - Math.sqrt(discriminant));
      }
    }
    if (first > length) return false;
    thin(level, from.add(direction.scale(first)), DISPERSER_REACH);
    return true;
  }

  private static void windBurst(ExplosionEvent.Detonate event) {
    if (!(event.getLevel() instanceof ServerLevel level)
        || !(event.getExplosion().getDirectSourceEntity() instanceof WindCharge)) return;
    var explosion = event.getExplosion();
    thin(level, SmokeCoordinates.world(level, explosion.center()), explosion.radius() * 2.0);
  }

  private static void thin(ServerLevel level, Vec3 at, double reach) {
    var clouds = CLOUDS.get(level);
    if (clouds == null) return;
    long now = level.getGameTime();
    boolean changed = false;
    for (var cloudsAt = clouds.listIterator(); cloudsAt.hasNext(); ) {
      Cloud cloud = cloudsAt.next();
      if (cloud.end() <= now) continue;
      double distance = cloud.radius() + reach;
      if (cloud.center().distanceToSqr(at) > distance * distance) continue;
      long until = Math.min(now + THIN_TICKS, cloud.end());
      if (until <= cloud.thinnedUntil()) continue;
      Cloud thinned = cloud.withThinning(now, until);
      cloudsAt.set(thinned);
      broadcast(level, thinned);
      changed = true;
    }
    if (changed)
      level.playSound(
          null, at.x, at.y, at.z, SmokeItems.THIN.get(), SoundSource.PLAYERS, 0.8F, 1.15F);
  }

  public static boolean obscures(Mob viewer, Entity target) {
    if (!(viewer instanceof Enemy)
        || !(target instanceof ServerPlayer)
        || !(viewer.level() instanceof ServerLevel level)
        || target.level() != level) return false;
    var clouds = CLOUDS.get(level);
    if (clouds == null) return false;
    Vec3 eye = SmokeCoordinates.world(level, viewer.getEyePosition());
    Vec3 destination = SmokeCoordinates.world(level, target.getEyePosition());
    long now = level.getGameTime();
    for (Cloud cloud : clouds) {
      if (cloud.end() > now
          && !cloud.isThinned(now)
          && coversSightLine(cloud.center(), cloud.radius(), eye, destination)) return true;
    }
    return false;
  }

  public static boolean coversSightLine(Vec3 center, Vec3 eye, Vec3 target) {
    return coversSightLine(center, RADIUS, eye, target);
  }

  public static boolean coversSightLine(Vec3 center, double radius, Vec3 eye, Vec3 target) {
    Vec3 ray = target.subtract(eye);
    Vec3 offset = center.subtract(eye);
    double length = ray.lengthSqr();
    if (length < 1.0E-6) return false;
    double nearest = Math.clamp(offset.dot(ray) / length, 0.0, 1.0);
    return ray.scale(nearest).distanceToSqr(offset) < radius * radius;
  }

  private static void tick(LevelTickEvent.Post event) {
    if (!(event.getLevel() instanceof ServerLevel level)) return;
    var clouds = CLOUDS.get(level);
    if (clouds == null) return;
    long now = level.getGameTime();
    clouds.removeIf(
        cloud -> {
          if (cloud.end() > now) return false;
          broadcast(level, cloud.expired());
          return true;
        });
    if (clouds.isEmpty()) CLOUDS.remove(level);
    if (now % 4 == 0) {
      for (Cloud cloud : clouds) broadcast(level, cloud);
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
      SmokeItems.appendStats(stack, tooltip);
    }
  }

  private static void broadcast(ServerLevel level, Cloud cloud) {
    Vec3 center = cloud.center();
    double distance =
        Math.max(64.0, 16.0 * (level.getServer().getPlayerList().getViewDistance() + 1));
    for (ServerPlayer player : level.players()) {
      if (player.distanceToSqr(center) < distance * distance)
        PacketDistributor.sendToPlayer(player, cloud);
    }
  }
}

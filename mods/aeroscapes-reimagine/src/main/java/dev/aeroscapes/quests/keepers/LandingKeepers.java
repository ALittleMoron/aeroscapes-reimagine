package dev.aeroscapes.quests.keepers;

import dev.aeroscapes.quests.freight.FreightVillageAccess;
import dev.aeroscapes.quests.keepers.client.KeeperWaypoints;
import dev.otectus.mcaquests.compat.McaCompat;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class LandingKeepers {
  static final String SCENE = "aeroscapes_keeper_scene";
  static final String REPAIR = "repair_bay";
  private static final int VILLAGE_SEARCH = 2048;
  private static final String INITIALIZED = "aeroscapes_keeper_initialized";
  private static final ResourceLocation MALE =
      ResourceLocation.fromNamespaceAndPath("mca", "male_villager");
  private static final ResourceLocation FEMALE =
      ResourceLocation.fromNamespaceAndPath("mca", "female_villager");

  private LandingKeepers() {}

  public static boolean isKeeper(Entity resident) {
    return resident.getPersistentData().contains(SCENE);
  }

  public static void register(IEventBus bus) {
    bus.addListener(LandingKeepers::payloads);
    NeoForge.EVENT_BUS.addListener(LandingKeepers::join);
    NeoForge.EVENT_BUS.addListener(LandingKeepers::interact);
    NeoForge.EVENT_BUS.addListener(LandingKeepers::interactSpecific);
    if (ModList.get().isLoaded("mcaquests")) KeeperSupplies.register();
  }

  public static void place(WorldGenLevel level, BlockPos point, Direction facing, String scene) {
    if (scene.equals("abandoned_depot")
        || !level.getBlockState(point.below()).isFaceSturdy(level, point.below(), Direction.UP)
        || !level.getBlockState(point).isAir()
        || !level.getBlockState(point.above()).isAir()) return;
    var type = point.asLong() % 2 == 0 ? MALE : FEMALE;
    var entity = BuiltInRegistries.ENTITY_TYPE.getOptional(type).orElse(null);
    if (entity == null || !(entity.create(level.getLevel()) instanceof Villager keeper)) return;
    keeper.getPersistentData().putString(SCENE, scene);
    keeper.setNoAi(true);
    keeper.setPersistenceRequired();
    keeper.setInvulnerable(true);
    keeper.moveTo(point, facing.toYRot(), 0);
    level.addFreshEntity(keeper);
  }

  private static void join(EntityJoinLevelEvent event) {
    if (!(event.getLevel() instanceof ServerLevel level)
        || !(event.getEntity() instanceof Villager keeper)
        || !isKeeper(keeper)) return;
    keeper.setInvulnerable(true);
    var server = level.getServer();
    server.tell(new TickTask(server.getTickCount(), () -> initialize(level, keeper)));
  }

  private static void initialize(ServerLevel level, Villager keeper) {
    var data = keeper.getPersistentData();
    if (keeper.isRemoved() || keeper.level() != level) return;
    if (data.getBoolean(INITIALIZED)) {
      keeper.setNoAi(true);
      return;
    }
    keeper.finalizeSpawn(
        level, level.getCurrentDifficultyAt(keeper.blockPosition()), MobSpawnType.STRUCTURE, null);
    keeper.setNoAi(true);
    keeper.setAge(0);
    keeper.setCustomName(text("title"));
    keeper.setVillagerData(keeper.getVillagerData().setProfession(VillagerProfession.TOOLSMITH));
    keeper.setVillagerXp(1);
    keeper.setOffers(offers(data.getString(SCENE)));
    data.putBoolean(INITIALIZED, true);
  }

  private static MerchantOffers offers(String scene) {
    var offers = new MerchantOffers();
    if (scene.equals(REPAIR)) {
      offers.add(
          new MerchantOffer(
              new ItemCost(Items.EMERALD), new ItemStack(Items.SPRUCE_PLANKS, 4), 4, 0, 0));
    } else {
      var goods =
          switch (scene) {
            case "water_stop" -> new ItemStack(Items.WATER_BUCKET);
            case "field_kitchen", "bivouac", "rescue_cache" -> new ItemStack(Items.BREAD, 2);
            case "signal_point" -> new ItemStack(Items.TORCH, 4);
            case "cartography_shelter" -> new ItemStack(Items.PAPER, 4);
            case "pilot_shelter" -> new ItemStack(Items.COMPASS);
            case "freight_stage" -> new ItemStack(Items.CHAIN, 2);
            default -> new ItemStack(Items.COAL, 2);
          };
      offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), goods, 4, 0, 0));
    }
    offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.LEAD), 4, 0, 0));
    return offers;
  }

  private static void interact(PlayerInteractEvent.EntityInteract event) {
    if (show(event.getEntity(), event.getTarget(), event.getHand())) {
      event.setCancellationResult(InteractionResult.SUCCESS);
      event.setCanceled(true);
    }
  }

  private static void interactSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
    if (show(event.getEntity(), event.getTarget(), event.getHand())) {
      event.setCancellationResult(InteractionResult.SUCCESS);
      event.setCanceled(true);
    }
  }

  private static boolean show(Player player, Entity target, InteractionHand hand) {
    if (hand != InteractionHand.MAIN_HAND
        || !player.isShiftKeyDown()
        || player.isSpectator()
        || !(target instanceof Villager keeper)) return false;
    if (!(player instanceof ServerPlayer serverPlayer)) {
      var name = keeper.getCustomName();
      return name != null
          && name.getContents() instanceof TranslatableContents contents
          && contents.getKey().equals("aeroscapes_reimagine.keeper.title");
    }
    if (!isKeeper(keeper) || !serverPlayer.connection.hasChannel(Directions.TYPE)) return false;
    var site =
        ModList.get().isLoaded("mcaquests")
            ? village(serverPlayer.serverLevel(), keeper.blockPosition())
            : Optional.<Destination>empty();
    var line = text("role." + keeper.getPersistentData().getString(SCENE));
    PacketDistributor.sendToPlayer(serverPlayer, new Directions(keeper.getId(), line, site));
    return true;
  }

  private static void trade(ServerPlayer player, int entityId) {
    if (!player.isAlive()
        || player.isSpectator()
        || !(player.serverLevel().getEntity(entityId) instanceof Villager keeper)
        || !isKeeper(keeper)
        || !keeper.isAlive()
        || keeper.isTrading()
        || !player.canInteractWithEntity(keeper, 0)
        || !player.hasLineOfSight(keeper)
        || keeper.getOffers().isEmpty()) return;
    keeper.setTradingPlayer(player);
    keeper.openTradingScreen(player, text("title"), 1);
  }

  private static Optional<Destination> village(ServerLevel level, BlockPos origin) {
    var nearest = McaCompat.findNearestVillageId(level, origin, VILLAGE_SEARCH);
    if (nearest.isEmpty()) return Optional.empty();
    int id = nearest.getAsInt();
    var destination = village(level, origin, id);
    if (destination.isPresent()) return destination;
    var second = McaCompat.findNearestVillageIdExcluding(level, origin, VILLAGE_SEARCH, nearest);
    return second.isPresent() ? village(level, origin, second.getAsInt()) : Optional.empty();
  }

  private static Optional<Destination> village(ServerLevel level, BlockPos origin, int id) {
    var center = McaCompat.villageCenter(level, id);
    var name = McaCompat.villageName(level, id);
    var residents =
        McaCompat.loadedVillageResidents(level, id).stream()
            .filter(Entity::isAlive)
            .filter(entity -> !entity.getPersistentData().contains(SCENE))
            .map(Entity::blockPosition)
            .limit(12)
            .toList();
    if (center.isEmpty() || name.isEmpty() || residents.isEmpty()) return Optional.empty();
    BlockPos point = center.get();
    for (int x = -6; x <= 6; x += 3) {
      for (int z = -6; z <= 6; z += 3) {
        var column = point.offset(x, 0, z);
        if (!level.hasChunk(column.getX() >> 4, column.getZ() >> 4)) continue;
        var feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        if (Math.abs(feet.getY() - point.getY()) > 5
            || !McaCompat.isWithinVillage(level, id, feet)
            || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
            || !level.getBlockState(feet).isAir()
            || !level.getBlockState(feet.above()).isAir()
            || residents.stream()
                .noneMatch(member -> FreightVillageAccess.hasWalk(level, feet, member))) continue;
        String direction =
            Direction.getNearest(feet.getX() - origin.getX(), 0, feet.getZ() - origin.getZ())
                .getName()
                .toLowerCase(Locale.ROOT);
        String village =
            name.get()
                .codePoints()
                .limit(120)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
        return Optional.of(new Destination(village, feet, direction));
      }
    }
    return Optional.empty();
  }

  private static void payloads(RegisterPayloadHandlersEvent event) {
    var registrar = event.registrar("1").optional();
    registrar.playToClient(
        Directions.TYPE, Directions.CODEC, (message, context) -> KeeperWaypoints.open(message));
    registrar.playToServer(
        Trade.TYPE,
        Trade.CODEC,
        (message, context) -> {
          if (context.player() instanceof ServerPlayer player) trade(player, message.entityId());
        });
  }

  public static Component text(String key, Object... args) {
    return Component.translatable("aeroscapes_reimagine.keeper." + key, args);
  }

  public record Destination(String name, BlockPos feet, String direction) {}

  public record Directions(int keeperId, Component line, Optional<Destination> destination)
      implements CustomPacketPayload {
    static final Type<Directions> TYPE =
        new Type<>(
            ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "keeper_directions"));
    static final StreamCodec<RegistryFriendlyByteBuf, Directions> CODEC =
        StreamCodec.of(
            (buffer, message) -> {
              buffer.writeVarInt(message.keeperId());
              net.minecraft.network.chat.ComponentSerialization.STREAM_CODEC.encode(
                  buffer, message.line());
              buffer.writeOptional(
                  message.destination(),
                  (out, site) -> {
                    out.writeUtf(site.name(), 256);
                    out.writeBlockPos(site.feet());
                    out.writeUtf(site.direction(), 16);
                  });
            },
            buffer ->
                new Directions(
                    buffer.readVarInt(),
                    net.minecraft.network.chat.ComponentSerialization.STREAM_CODEC.decode(buffer),
                    buffer.readOptional(
                        in ->
                            new Destination(in.readUtf(256), in.readBlockPos(), in.readUtf(16)))));

    @Override
    public Type<Directions> type() {
      return TYPE;
    }
  }

  public record Trade(int entityId) implements CustomPacketPayload {
    static final Type<Trade> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "keeper_trade"));
    static final StreamCodec<RegistryFriendlyByteBuf, Trade> CODEC =
        StreamCodec.of(
            (buffer, message) -> buffer.writeVarInt(message.entityId()),
            buffer -> new Trade(buffer.readVarInt()));

    @Override
    public Type<Trade> type() {
      return TYPE;
    }
  }
}

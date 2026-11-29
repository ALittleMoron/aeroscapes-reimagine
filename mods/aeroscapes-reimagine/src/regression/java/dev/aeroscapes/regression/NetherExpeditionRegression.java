package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

final class NetherExpeditionRegression {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final String LUMINOUS = "luminous_nether:";
  private static final String LSO = "legendarysurvivaloverhaul:";
  private static final ResourceLocation CAMP =
      ResourceLocation.parse("nova_structures:piglin_camp");

  private final MinecraftServer server;
  private final ServerLevel nether;
  private final BlockPos campChest;
  private final BlockPos netherPortal;
  private final BlockPos overworldPortal;
  private final TestShipPlayerSession session;
  private int ticks;
  private boolean returning;
  private boolean finished;

  private NetherExpeditionRegression(MinecraftServer server) {
    this.server = server;
    nether = server.getLevel(Level.NETHER);
    var holder =
        nether
            .registryAccess()
            .registryOrThrow(Registries.STRUCTURE)
            .getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, CAMP));
    var located =
        nether
            .getChunkSource()
            .getGenerator()
            .findNearestMapStructure(nether, HolderSet.direct(holder), BlockPos.ZERO, 12, false);
    require(located != null, "Locate a naturally generated Nether camp");
    var chunk = new ChunkPos(located.getFirst());
    var start = nether.getChunk(chunk.x, chunk.z).getStartForStructure(holder.value());
    require(start != null && start.isValid(), "Located camp has natural pieces");
    var box = start.getBoundingBox();
    campChest =
        BlockPos.betweenClosedStream(
                box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())
            .filter(
                pos ->
                    nether.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest
                        && chest.getLootTable() != null
                        && chest.getLootTable().location().getPath().contains("piglin_camp"))
            .map(BlockPos::immutable)
            .findFirst()
            .orElseThrow();
    netherPortal =
        new BlockPos(chunk.getMiddleBlockX(), Math.min(112, box.maxY() + 6), box.maxZ() + 12);
    overworldPortal = new BlockPos(netherPortal.getX() * 8, 182, netherPortal.getZ() * 8);
    buildPortal(nether, netherPortal);
    buildPortal(server.overworld(), overworldPortal);
    session =
        TestShipPlayerSession.create(
            server.overworld(),
            UUID.randomUUID(),
            "NetherExpedition",
            Vec3.atBottomCenterOf(overworldPortal),
            null);
    var player = session.player;
    player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
    player.getInventory().setItem(1, new ItemStack(item(LSO + "purified_water_bottle"), 3));
    player.getInventory().setItem(2, new ItemStack(Items.BREAD, 3));
    require(!player.getAbilities().instabuild, "Expedition traveller is in survival mode");
  }

  static void start(MinecraftServer server) {
    var fixture = new NetherExpeditionRegression(server);
    NeoForge.EVENT_BUS.addListener(fixture::tick);
    NeoForge.EVENT_BUS.addListener(fixture::stop);
  }

  private void tick(ServerTickEvent.Post event) {
    if (finished || event.getServer() != server) return;
    require(++ticks <= 600, "Ordinary expedition portal traversal took too long");
    var player = session.player;
    session.tick();
    if (!returning && player.level() == server.overworld()) {
      usePortal(server.overworld(), overworldPortal);
    } else if (!returning) {
      require(player.level() == nether, "The player portal leads to the Nether");
      require(
          player.position().distanceToSqr(Vec3.atCenterOf(netherPortal)) <= 64,
          "Ordinary player portal used the prepared cavern exit");
      require(
          player.getInventory().getItem(1).getCount() == 3,
          "Purified water crossed with the player");
      recoverLootAndCast();
      player.connection.teleport(
          netherPortal.getX() + 0.5, netherPortal.getY(), netherPortal.getZ() + 0.5, 0, 0);
      session.acknowledgeTeleport();
      player.setPortalCooldown(0);
      returning = true;
    } else if (player.level() == nether) {
      usePortal(nether, netherPortal);
    } else {
      require(player.level() == server.overworld(), "The return portal leads home");
      require(
          player.getInventory().getItem(1).getCount() == 3, "Return preserved the water supplies");
      require(
          !player.getInventory().getItem(8).isEmpty(), "Return preserved natural Nether camp loot");
      LOGGER.info(
          "Nether expedition regression passed: seed={} camp={} return={}",
          nether.getSeed(),
          campChest,
          player.position());
      finished = true;
      session.close();
    }
  }

  private void usePortal(ServerLevel level, BlockPos position) {
    var state = level.getBlockState(position);
    require(state.is(Blocks.NETHER_PORTAL), "Portal remains lit");
    state.entityInside(level, position, session.player);
    session.player.baseTick();
  }

  private void recoverLootAndCast() {
    var player = session.player;
    var chest = (RandomizableContainerBlockEntity) nether.getBlockEntity(campChest);
    chest.unpackLootTable(player);
    ItemStack loot = ItemStack.EMPTY;
    for (int slot = 0; slot < chest.getContainerSize(); slot++) {
      if (chest.getItem(slot).isEmpty()) continue;
      loot = chest.removeItem(slot, 1);
      break;
    }
    require(!loot.isEmpty(), "Opening the naturally generated chest yields expedition loot");
    player.getInventory().setItem(8, loot);
    LOGGER.info("Nether expedition camp {} supplied {}", campChest, loot);

    var spiritType =
        BuiltInRegistries.ENTITY_TYPE
            .getOptional(ResourceLocation.parse(LUMINOUS + "spirit"))
            .orElseThrow();
    var spirit = spiritType.create(nether);
    require(spirit instanceof LivingEntity, "Luminous spirit supplies entity loot");
    var context =
        new LootParams.Builder(nether)
            .withParameter(LootContextParams.THIS_ENTITY, spirit)
            .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(campChest))
            .withParameter(
                LootContextParams.DAMAGE_SOURCE, player.damageSources().playerAttack(player))
            .withParameter(LootContextParams.ATTACKING_ENTITY, player)
            .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
            .create(LootContextParamSets.ENTITY);
    var essence = item(LUMINOUS + "ghostly_essence");
    var spiritLoot = server.reloadableRegistries().getLootTable(spiritType.getDefaultLootTable());
    int supply = 0;
    for (int sample = 1; sample <= 64 && supply < 16; sample++) {
      for (var drop : spiritLoot.getRandomItems(context, sample)) {
        if (drop.is(essence)) supply += drop.getCount();
      }
    }
    spirit.discard();
    require(supply >= 16, "Native Nether spirit loot supplies one ritual payment");
    castHealth(new ItemStack(essence, 16));
  }

  private void castHealth(ItemStack essence) {
    var player = session.player;
    var position = netherPortal.south(2);
    var pedestal = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(LUMINOUS + "pedestal"));
    var table = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(LUMINOUS + "ritual_table"));
    nether.setBlockAndUpdate(position.below(), pedestal.defaultBlockState());
    nether.setBlockAndUpdate(position, table.defaultBlockState());
    var inventory = (Container) nether.getBlockEntity(position);
    require(inventory != null, "The assembled native table has its payment slot");
    inventory.setItem(0, essence);
    player.connection.teleport(position.getX() + 0.5, position.getY(), position.getZ() + 1.5, 0, 0);
    session.acknowledgeTeleport();
    try {
      var variablesType =
          Class.forName(
              "net.mcreator.luminousnether.network.LuminousNetherModVariables$MapVariables");
      Object variables = variablesType.getMethod("get", LevelAccessor.class).invoke(null, nether);
      var active = variablesType.getField("ActiveRitual");
      var previous = active.get(variables);
      try {
        active.set(variables, "0");
        player.setHealth(8);
        nether
            .getBlockState(position)
            .useWithoutItem(
                nether,
                player,
                new BlockHitResult(Vec3.atCenterOf(position), Direction.UP, position, false));
        Class.forName("net.mcreator.luminousnether.network.RitualGUIButtonMessage")
            .getMethod(
                "handleButtonAction", Player.class, int.class, int.class, int.class, int.class)
            .invoke(null, player, 0, position.getX(), position.getY(), position.getZ());
        require(
            inventory.getItem(0).isEmpty() && player.getHealth() > 8,
            "The native Health ritual spends the expedition's essence and heals");
      } finally {
        active.set(variables, previous);
      }
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Could not use the loaded native Health ritual", failure);
    }
    player.closeContainer();
  }

  private static void buildPortal(ServerLevel level, BlockPos origin) {
    for (var pos : BlockPos.betweenClosed(origin.offset(-2, -1, -3), origin.offset(4, 4, 5))) {
      level.setBlockAndUpdate(
          pos,
          (pos.getY() == origin.getY() - 1 ? Blocks.NETHERRACK : Blocks.AIR).defaultBlockState());
    }
    for (int x = -1; x <= 2; x++) {
      for (int y = -1; y <= 3; y++) {
        if (x == -1 || x == 2 || y == -1 || y == 3) {
          level.setBlockAndUpdate(origin.offset(x, y, 0), Blocks.OBSIDIAN.defaultBlockState());
        }
      }
    }
    PortalShape.findEmptyPortalShape(level, origin, Direction.Axis.X)
        .orElseThrow()
        .createPortalBlocks();
    var chunk = new ChunkPos(origin);
    level.setChunkForced(chunk.x, chunk.z, true);
  }

  private static net.minecraft.world.item.Item item(String id) {
    return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow();
  }

  private void stop(ServerStoppingEvent event) {
    if (event.getServer() == server && !finished) {
      session.close();
      finished = true;
    }
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}

package dev.aeroscapes.clientregression;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aeroscapes.testship.TestAirshipBlueprint;
import dev.aeroscapes.testship.TestShips;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;

/** Reproduces Sable plot lighting at stock airship assembly with ScalableLux installed. */
final class SableLightingClientCase {
  private final ClientTest test;
  private UUID shipId;

  private SableLightingClientCase(ClientTest test) {
    this.test = test;
  }

  static void add(ClientTest test) {
    new SableLightingClientCase(test).schedule();
  }

  private void schedule() {
    ClientTest.require(
        ModList.get().isLoaded("scalablelux"), "The lighting regression requires ScalableLux");
    test.fixture("sable-lighting");
    test.await(
        "Prepare the stock airship test airfield",
        180,
        server(
            player -> {
              var level = player.serverLevel();
              for (int x = 0; x <= 2; x++) {
                for (int z = -1; z <= 1; z++) level.getChunk(x, z);
              }
              for (var pos : BlockPos.betweenClosed(13, 82, -13, 32, 116, 15)) {
                if (!level.isEmptyBlock(pos))
                  level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
              }
              player.stopRiding();
              player.setGameMode(GameType.SURVIVAL);
              for (int y = 63; y <= 66; y++) {
                var state = (y == 63 ? Blocks.STONE : Blocks.AIR).defaultBlockState();
                level.setBlockAndUpdate(new BlockPos(2, y, 2), state);
              }
              player.teleportTo(level, 2.5, 64, 2.5, -90, 0);
              return true;
            }));
    test.await(
        "Assemble the stock Sable airship through the native path",
        90,
        server(
            player -> {
              if (!player.onGround()) return false;
              for (int x = 0; x <= 2; x++) {
                for (int z = -1; z <= 1; z++) {
                  if (player.serverLevel().getChunkSource().getChunkNow(x, z) == null) return false;
                }
              }
              try {
                shipId = TestShips.spawn(player).getUniqueId();
                return true;
              } catch (CommandSyntaxException failure) {
                throw new IllegalStateException(failure);
              }
            }));
    test.await(
        "The client can render and board both ship plots",
        120,
        () -> {
          var container = SubLevelContainer.getContainer(test.game.level);
          var ship = container.getSubLevel(shipId);
          return ship != null
              && test.game.player.isPassenger()
              && test.game.level.getBlockEntity(
                      ship.getPlot().getCenterBlock().offset(TestAirshipBlueprint.DRIVE_LEVER))
                  != null;
        });
    test.step(
        "Lighting uses the real loaded plot chunk and rejects absent plot chunks",
        () -> {
          var level = test.game.level;
          var container = SubLevelContainer.getContainer(level);
          var center = new ChunkPos(container.getSubLevel(shipId).getPlot().getCenterBlock());
          ClientTest.require(
              container.getChunk(center) != null
                  && level.getChunkSource().getChunkForLighting(center.x, center.z)
                      == container.getChunk(center),
              "Lighting must keep the real plot chunk");
          for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
              var neighbor = new ChunkPos(center.x + dx, center.z + dz);
              if (container.inBounds(neighbor) && container.getChunk(neighbor) == null) {
                ClientTest.require(
                    level.getChunkSource().getChunkForLighting(neighbor.x, neighbor.z) == null,
                    "Lighting lookup returned a placeholder for absent plot chunk " + neighbor);
                return;
              }
            }
          }
          throw new IllegalStateException(
              "The fixture must have an absent plot chunk next to its airship");
        });
  }

  private BooleanSupplier server(Predicate<ServerPlayer> operation) {
    return new BooleanSupplier() {
      private CompletableFuture<Boolean> result;

      @Override
      public boolean getAsBoolean() {
        if (result != null && !result.isDone()) return false;
        if (result != null && result.join()) return true;
        var server = test.game.getSingleplayerServer();
        UUID playerId = test.game.player.getUUID();
        result =
            server.submit(
                () -> {
                  var player = server.getPlayerList().getPlayer(playerId);
                  return player != null && operation.test(player);
                });
        return false;
      }
    };
  }
}

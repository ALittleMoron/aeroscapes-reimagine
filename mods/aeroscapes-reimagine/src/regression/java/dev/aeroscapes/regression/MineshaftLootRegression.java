package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;

final class MineshaftLootRegression {
  private MineshaftLootRegression() {}

  static void verify(ServerLevel level) {
    var pos = Vec3.atCenterOf(level.getSharedSpawnPos().above(8));
    try (var session =
        TestShipPlayerSession.create(level, UUID.randomUUID(), "MineshaftProbe", pos, null)) {
      var player = session.player;
      for (int seed = 1; seed <= 12; seed++) {
        var cart = new MinecartChest(level, pos.x(), pos.y(), pos.z());
        cart.setLootTable(BuiltInLootTables.ABANDONED_MINESHAFT);
        cart.setLootTableSeed(seed);
        long began = System.nanoTime();
        cart.interact(player, InteractionHand.MAIN_HAND);
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - began);
        if (!(player.containerMenu instanceof ChestMenu)
            || cart.isEmpty()
            || cart.getLootTable() != null) {
          throw new IllegalStateException(
              "Mineshaft cart did not open with generated loot: " + seed);
        }
        LogUtils.getLogger().info("Mineshaft cart seed {} opened in {} ms", seed, elapsed);
        player.closeContainer();
      }
    }
  }
}

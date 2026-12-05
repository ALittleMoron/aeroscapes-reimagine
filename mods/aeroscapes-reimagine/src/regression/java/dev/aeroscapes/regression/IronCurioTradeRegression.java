package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import java.util.Arrays;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

final class IronCurioTradeRegression {
  private static final String LISTING =
      "io.redspace.ironsspellbooks.player.AdditionalWanderingTrades$RandomCurioTrade";
  private static final ResourceLocation CURIOS =
      ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "magic_items/basic_curios");

  private IronCurioTradeRegression() {}

  static void verify(ServerLevel level) {
    var listing =
        Arrays.stream(VillagerTrades.WANDERING_TRADER_TRADES.get(1))
            .filter(trade -> trade.getClass().getName().equals(LISTING))
            .findFirst()
            .orElseThrow();
    var trader = new WanderingTrader(EntityType.WANDERING_TRADER, level);
    var table =
        level
            .getServer()
            .reloadableRegistries()
            .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, CURIOS));
    var params = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
    var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
    boolean emptyRollChecked = false;
    boolean validRollChecked = false;
    for (long seed = 0; seed < 128 && !(emptyRollChecked && validRollChecked); seed++) {
      var items = table.getRandomItems(params, RandomSource.create(seed));
      if (items.isEmpty()) continue;
      ItemStack reward = items.getFirst();
      // The listing uses the disposable level's RNG, while the control roll uses its own.
      level.getRandom().setSeed(seed);
      var offer = listing.getOffer(trader, RandomSource.create(seed));
      if (reward.isEmpty()) {
        require(offer == null, "Random curio listing offered an empty stack at loot seed " + seed);
        emptyRollChecked = true;
      } else {
        require(
            offer != null && ItemStack.matches(reward, offer.getResult()),
            "Random curio listing changed a valid reward at loot seed " + seed);
        var saved = MerchantOffer.CODEC.encodeStart(ops, offer).getOrThrow();
        var loaded = MerchantOffer.CODEC.parse(ops, saved).getOrThrow();
        require(ItemStack.matches(reward, loaded.getResult()), "Valid curio lost during save/load");
        validRollChecked = true;
      }
    }
    require(
        emptyRollChecked && validRollChecked, "Missing empty and valid native curio loot rolls");
    LogUtils.getLogger().info("Iron curio trade regression passed");
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}

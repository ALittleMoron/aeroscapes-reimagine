package dev.aeroscapes.mixin.quests;

import com.ladderstar.adq.ADQConfig;
import com.ladderstar.adq.QuestBoardMenuHandler;
import com.ladderstar.adq.QuestGenerator;
import com.ladderstar.adq.QuestGenerator.CustomQuestTemplate;
import dev.aeroscapes.quests.freight.FreightText;
import dev.aeroscapes.quests.freight.IslandFreightRoutes;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = QuestGenerator.class, remap = false)
public abstract class FreightQuestManagerMixin {
  @Shadow @Final private static AtomicBoolean isGenerating;

  @Invoker("registerGeneratedQuest")
  static void aeroscapes$register(
      ServerLevel level,
      BlockPos pickup,
      BlockPos destination,
      boolean useCustom,
      CustomQuestTemplate selected,
      List<CustomQuestTemplate> templates,
      RandomSource random,
      @Nullable UUID requester,
      String routeType) {
    throw new AssertionError();
  }

  @Invoker("finishGeneration")
  static void aeroscapes$finish(ServerLevel level, @Nullable UUID requester) {
    throw new AssertionError();
  }

  @Inject(
      method = "generateNewQuestAsync(Lnet/minecraft/server/level/ServerLevel;Ljava/util/UUID;)V",
      at = @At("HEAD"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into generateNewQuestAsync.
  private static void aeroscapes$namedRoutes(
      ServerLevel requestedLevel, @Nullable UUID requester, CallbackInfo callback) {
    callback.cancel();
    var level = requestedLevel.getServer().overworld();
    level
        .getServer()
        .execute(
            () -> {
              if (QuestGenerator.getAvailableQuests().size() >= ADQConfig.MAX_ACTIVE_QUESTS.get()
                  || !isGenerating.compareAndSet(false, true)) return;
              QuestBoardMenuHandler.resyncToAllPlayers(level.getServer());
              IslandFreightRoutes.find(
                  level,
                  requester,
                  route -> {
                    var template =
                        new CustomQuestTemplate(
                            FreightText.CRATE,
                            FreightText.route(route),
                            "light_food_crate",
                            "Light",
                            1200,
                            List.of("minecraft:emerald:10", "minecraft:coal:12"));
                    aeroscapes$register(
                        level,
                        route.pickup().position(),
                        route.destination().position(),
                        true,
                        template,
                        List.of(template),
                        level.getRandom(),
                        requester,
                        "named island");
                  },
                  () -> {
                    if (requester != null) {
                      var player = level.getServer().getPlayerList().getPlayer(requester);
                      if (player != null) player.sendSystemMessage(FreightText.message("no_route"));
                    }
                    aeroscapes$finish(level, requester);
                  });
            });
  }
}

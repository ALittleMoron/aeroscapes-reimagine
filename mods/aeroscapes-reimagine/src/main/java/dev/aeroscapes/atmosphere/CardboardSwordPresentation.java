package dev.aeroscapes.atmosphere;

import net.bettercombat.client.animation.PlayerAttackAnimatable;
import net.bettercombat.logic.AnimatedHand;
import net.bettercombat.network.Packets.AttackAnimation;
import net.bettercombat.network.Packets.SwingParticles;
import net.bettercombat.network.ServerNetwork;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class CardboardSwordPresentation {
  private static final ResourceLocation CARDBOARD_SWORD =
      ResourceLocation.fromNamespaceAndPath("create", "cardboard_sword");
  private static final String CLIP = "bettercombat:one_handed_slash_horizontal_right";
  private static final float LENGTH = 6.0F;
  private static final float UPSWING = 0.25F;

  private CardboardSwordPresentation() {}

  private static boolean canPlay(Player player) {
    return ModList.get().isLoaded("bettercombat")
        && player.isAlive()
        && !player.isSpectator()
        && !player.isSleeping()
        && !player.isUsingItem()
        && BuiltInRegistries.ITEM
            .getKey(player.getMainHandItem().getItem())
            .equals(CARDBOARD_SWORD);
  }

  // Create cancels this event for an ordinary cardboard hit after applying its knockback.
  @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
  public static void remoteAttack(AttackEntityEvent event) {
    if (!(event.getEntity() instanceof ServerPlayer player) || !canPlay(player)) return;
    var server = player.serverLevel().getServer();
    if (server.getPlayerList().getPlayer(player.getUUID()) != player) return;
    var animation =
        new AttackAnimation(
            player.getId(),
            AnimatedHand.MAIN_HAND,
            CLIP,
            LENGTH,
            UPSWING,
            0.0F,
            0,
            SwingParticles.EMPTY);
    ServerNetwork.handleAttackAnimation(animation, server, player);
  }

  @EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
  public static final class Client {
    private Client() {}

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void localAttack(AttackEntityEvent event) {
      if (event.getEntity() instanceof LocalPlayer player
          && canPlay(player)
          && player instanceof PlayerAttackAnimatable animation) {
        animation.playAttackAnimation(CLIP, AnimatedHand.MAIN_HAND, LENGTH, UPSWING);
      }
    }
  }
}

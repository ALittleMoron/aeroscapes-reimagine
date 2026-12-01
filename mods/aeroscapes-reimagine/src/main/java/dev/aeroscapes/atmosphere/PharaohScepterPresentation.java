package dev.aeroscapes.atmosphere;

import dev.aeroscapes.magic.PharaohScepter;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import punchy.client.animation.PunchyAnimationManager;
import punchy.client.state.UseActionTracker;
import punchy.config.PunchyConfig;

public final class PharaohScepterPresentation {
  private static final String NAME = "pharaoh_scepter_cast";
  private static final ResourceLocation ANIMATION =
      ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", NAME);
  private static final int DURATION = 9;
  private static final Map<Player, Cast> ACTIVE = new WeakHashMap<>();

  private PharaohScepterPresentation() {}

  public static ResourceLocation started(Player player, String spell, int rank) {
    if (player == null || !PharaohScepter.SPELL.equals(spell) || rank != PharaohScepter.LEVEL)
      return null;
    var synced = ClientMagicData.getSyncedSpellData(player);
    var hand = PharaohScepter.hand(synced.getCastingEquipmentSlot());
    if (hand == null || !PharaohScepter.matches(player.getItemInHand(hand))) return null;
    var minecraft = Minecraft.getInstance();
    boolean punchy =
        player == minecraft.player
            && ModList.get().isLoaded("punchy")
            && PunchyCast.play(minecraft, hand);
    ACTIVE.put(player, new Cast(hand, player.tickCount + DURATION, punchy));
    return ANIMATION;
  }

  public static boolean punchyOwnsFirstPerson(Player player, ResourceLocation animation) {
    var cast = ACTIVE.get(player);
    return ANIMATION.equals(animation) && cast != null && cast.punchy();
  }

  public static HumanoidArm arm(Player player) {
    var cast = ACTIVE.get(player);
    if (cast == null) return null;
    if (player.tickCount >= cast.until()
        || !PharaohScepter.matches(player.getItemInHand(cast.hand()))) {
      ACTIVE.remove(player);
      return null;
    }
    return cast.hand() == InteractionHand.MAIN_HAND
        ? player.getMainArm()
        : player.getMainArm().getOpposite();
  }

  private record Cast(InteractionHand hand, int until, boolean punchy) {}

  private static final class PunchyCast {
    private PunchyCast() {}

    static boolean play(Minecraft minecraft, InteractionHand hand) {
      if (!PunchyConfig.isModEnabled() || PunchyAnimationManager.isHandBlacklisted(minecraft, hand))
        return false;
      var clip = PunchyAnimationManager.resolveHandedClip(NAME, minecraft, hand);
      if (clip == null) return false;
      UseActionTracker.discardForHand(hand);
      PunchyAnimationManager.setSourceHand(minecraft, hand);
      var pose = PunchyAnimationManager.POSE_HANDLER;
      pose.setActiveArm(PunchyAnimationManager.getUseArm(minecraft, hand));
      pose.setForcedSkipArmForNextPlay(null);
      pose.setLooping(false);
      pose.setBlendInDurationNext(0.05f);
      pose.playWithAdvancingBlendIn(clip, 1, false, false);
      return true;
    }
  }
}

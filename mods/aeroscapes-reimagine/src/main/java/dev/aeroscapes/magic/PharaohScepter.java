package dev.aeroscapes.magic;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class PharaohScepter {
  public static final String SPELL = "irons_spellbooks:firebolt";
  public static final int LEVEL = 1;
  private static final CastSource SOURCE = CastSource.SPELLBOOK;
  private static final ResourceLocation ITEM =
      ResourceLocation.fromNamespaceAndPath("minecolonies", "pharaoscepter");
  private static final ThreadLocal<ServerPlayer> STARTING = new ThreadLocal<>();

  private PharaohScepter() {}

  public static boolean matches(ItemStack stack) {
    return stack != null
        && !stack.isEmpty()
        && ITEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
  }

  public static boolean allows(
      Player player, ItemStack stack, String spell, int level, CastSource source) {
    return matches(stack)
        && SPELL.equals(spell)
        && source == SOURCE
        && level == LEVEL
        && (stack == player.getMainHandItem() || stack == player.getOffhandItem());
  }

  public static boolean isCasting(Player player, MagicData magic) {
    if (!magic.isCasting()
        || !allows(
            player,
            magic.getPlayerCastingItem(),
            magic.getCastingSpellId(),
            magic.getCastingSpellLevel(),
            magic.getCastSource())) return false;
    var hand = hand(magic.getCastingEquipmentSlot());
    return hand != null && player.getItemInHand(hand) == magic.getPlayerCastingItem();
  }

  public static InteractionHand hand(String slot) {
    if (SpellSelectionManager.MAINHAND.equals(slot)) return InteractionHand.MAIN_HAND;
    if (SpellSelectionManager.OFFHAND.equals(slot)) return InteractionHand.OFF_HAND;
    return null;
  }

  public static boolean start(ServerPlayer player, InteractionHand hand) {
    var magic = MagicData.getPlayerMagicData(player);
    if (magic.isCasting()) return false;
    String slot =
        hand == InteractionHand.MAIN_HAND
            ? SpellSelectionManager.MAINHAND
            : SpellSelectionManager.OFFHAND;
    var previous = STARTING.get();
    STARTING.set(player);
    try {
      return SpellRegistry.FIREBOLT_SPELL
          .get()
          .attemptInitiateCast(
              player.getItemInHand(hand), LEVEL, player.level(), player, SOURCE, true, slot);
    } finally {
      if (previous == null) STARTING.remove();
      else STARTING.set(previous);
    }
  }

  static boolean usesBaseMana(Player player, String spell, int level, CastSource source) {
    // The native affordability check runs before it records a casting item.
    return STARTING.get() == player && SPELL.equals(spell) && level == LEVEL && source == SOURCE;
  }
}

package dev.aeroscapes.equipment.combat;

import dev.aeroscapes.races.ClassProgression;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class PoisonDart extends Item {
  public PoisonDart(Properties properties) {
    super(properties);
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    var stack = player.getItemInHand(hand);
    if (player.isSpectator()
        || !level.isClientSide()
            && !player.hasInfiniteMaterials()
            && !ClassProgression.hasTalent(player, Poisoner.DART)) {
      if (!level.isClientSide())
        player.displayClientMessage(
            Component.translatable("aeroscapes_reimagine.poisoner.dart_required"), true);
      return InteractionResultHolder.fail(stack);
    }
    if (!level.isClientSide()) {
      var dart = new PoisonDartEntity(level, player);
      dart.setItem(stack);
      dart.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.35F, 0.5F);
      if (!level.addFreshEntity(dart)) return InteractionResultHolder.fail(stack);
      stack.consume(1, player);
      player.getCooldowns().addCooldown(this, 12);
      level.playSound(null, player, SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.45F, 1.25F);
    }
    return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
  }

  @Override
  public void appendHoverText(
      ItemStack item, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
    tooltip.add(Component.translatable("aeroscapes_reimagine.poisoner.dart_tip"));
  }
}

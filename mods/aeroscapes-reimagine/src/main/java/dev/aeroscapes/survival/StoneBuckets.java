package dev.aeroscapes.survival;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StoneBuckets extends Item {
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems("aeroscapes_reimagine");
  private static final DeferredItem<StoneBuckets> EMPTY =
      ITEMS.registerItem(
          "stone_bucket", properties -> new StoneBuckets(properties.stacksTo(16), false));
  private static final DeferredItem<StoneBuckets> FILLED =
      ITEMS.registerItem(
          "stone_water_bucket", properties -> new StoneBuckets(properties.stacksTo(1), true));

  private final boolean filled;

  private StoneBuckets(Properties properties, boolean filled) {
    super(properties);
    this.filled = filled;
  }

  public static void register(IEventBus bus) {
    ITEMS.register(bus);
    bus.addListener(StoneBuckets::creativeContents);
  }

  private static void creativeContents(BuildCreativeModeTabContentsEvent event) {
    if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
      event.accept(EMPTY);
      event.accept(FILLED);
    }
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    ItemStack stack = player.getItemInHand(hand);
    var hit =
        getPlayerPOVHitResult(
            level, player, filled ? ClipContext.Fluid.NONE : ClipContext.Fluid.SOURCE_ONLY);
    if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
    if (!level.mayInteract(player, hit.getBlockPos())) return InteractionResultHolder.fail(stack);

    return filled ? pour(level, player, stack, hit) : fill(level, player, stack, hit);
  }

  private static InteractionResultHolder<ItemStack> fill(
      Level level, Player player, ItemStack stack, BlockHitResult hit) {
    var pos = hit.getBlockPos();
    var state = level.getBlockState(pos);
    if (!(state.getBlock() instanceof LiquidBlock water)
        || !state.getFluidState().is(Fluids.WATER)
        || !state.getFluidState().isSource()
        || !player.mayUseItemAt(pos, hit.getDirection(), stack)) {
      return InteractionResultHolder.fail(stack);
    }
    if (level.isClientSide()) return InteractionResultHolder.success(stack);
    if (water.pickupBlock(player, level, pos, state).isEmpty()
        || level.getFluidState(pos).is(Fluids.WATER)) {
      return InteractionResultHolder.fail(stack);
    }

    water.getPickupSound(state).ifPresent(sound -> player.playSound(sound, 1.0F, 1.0F));
    level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
    player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
    ItemStack result = FILLED.toStack();
    if (player instanceof ServerPlayer serverPlayer) {
      CriteriaTriggers.FILLED_BUCKET.trigger(serverPlayer, result);
    }
    return InteractionResultHolder.consume(ItemUtils.createFilledResult(stack, player, result));
  }

  private static InteractionResultHolder<ItemStack> pour(
      Level level, Player player, ItemStack stack, BlockHitResult hit) {
    var hitPos = hit.getBlockPos();
    var hitState = level.getBlockState(hitPos);
    var pos =
        hitState.getBlock() instanceof LiquidBlockContainer container
                && container.canPlaceLiquid(player, level, hitPos, hitState, Fluids.WATER)
            ? hitPos
            : hitPos.relative(hit.getDirection());
    var state = level.getBlockState(pos);
    boolean waterlogs =
        state.getBlock() instanceof LiquidBlockContainer container
            && container.canPlaceLiquid(player, level, pos, state, Fluids.WATER);
    if (level.dimensionType().ultraWarm()
        || !level.mayInteract(player, pos)
        || !player.mayUseItemAt(pos, hit.getDirection(), stack)
        || state.getFluidState().isSource()
        || !(state.isAir() || state.canBeReplaced(Fluids.WATER) || waterlogs)) {
      return InteractionResultHolder.fail(stack);
    }
    if (level.isClientSide()) return InteractionResultHolder.success(stack);

    var waterBucket = (BucketItem) Items.WATER_BUCKET;
    if (!waterBucket.emptyContents(player, level, pos, null, stack)
        || !level.getFluidState(pos).is(Fluids.WATER)) {
      return InteractionResultHolder.fail(stack);
    }
    if (player instanceof ServerPlayer serverPlayer) {
      CriteriaTriggers.PLACED_BLOCK.trigger(serverPlayer, pos, stack);
    }
    player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
    stack.consume(1, player);
    return InteractionResultHolder.consume(stack);
  }

  @Override
  public void appendHoverText(
      ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flags) {
    lines.add(
        Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
  }
}

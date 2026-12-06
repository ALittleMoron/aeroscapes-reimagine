package dev.aeroscapes.survival;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sfiomn.legendarysurvivaloverhaul.common.items.drink.DrinkItem;

public final class StoneCups extends Item {
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems("aeroscapes_reimagine");
  public static final DeferredItem<StoneCups> EMPTY =
      ITEMS.registerItem("stone_cup", StoneCups::new, cupProperties());
  public static final DeferredItem<Item> DIRTY =
      ITEMS.registerItem("stone_cup_dirty_water", StoneCups::filled, cupProperties());
  public static final DeferredItem<Item> PURIFIED =
      ITEMS.registerItem("stone_cup_purified_water", StoneCups::filled, cupProperties());

  private StoneCups(Properties properties) {
    super(properties);
  }

  public static void register(IEventBus bus) {
    ITEMS.register(bus);
    bus.addListener(StoneCups::creativeContents);
  }

  private static void creativeContents(BuildCreativeModeTabContentsEvent event) {
    if (event.getTabKey().equals(CreativeModeTabs.FOOD_AND_DRINKS)) {
      event.accept(EMPTY);
      event.accept(DIRTY);
      event.accept(PURIFIED);
    }
  }

  private static Properties cupProperties() {
    return new Properties().stacksTo(3);
  }

  private static Item filled(Properties properties) {
    if (ModList.get().isLoaded("legendarysurvivaloverhaul")) return new DrinkItem(properties);
    return new Item(properties);
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    ItemStack empty = player.getItemInHand(hand);
    var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
    var position = hit.getBlockPos();
    if (hit.getType() != HitResult.Type.BLOCK || !level.mayInteract(player, position)) {
      return InteractionResultHolder.pass(empty);
    }
    var water = level.getFluidState(position);
    if (!water.isSource() || !water.is(FluidTags.WATER)) {
      return InteractionResultHolder.pass(empty);
    }
    if (level.isClientSide()) return InteractionResultHolder.success(empty);

    level.playSound(null, position, SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 0.8F);
    level.gameEvent(player, GameEvent.FLUID_PICKUP, position);
    player.awardStat(Stats.ITEM_USED.get(this));
    return InteractionResultHolder.consume(
        ItemUtils.createFilledResult(empty, player, DIRTY.toStack()));
  }
}

package dev.aeroscapes.equipment.workshop;

import com.herobrot.tieredneo.reforge.ReforgeMenu;
import fuzs.easyanvils.handler.BlockConversionHandler;
import fuzs.easyanvils.world.inventory.ModAnvilMenu;
import fuzs.easyanvils.world.level.block.entity.AnvilBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class UnifiedAnvil {
  public static final ResourceLocation IRON =
      ResourceLocation.parse("overgeared:iron_smithing_anvil");
  private static final ResourceLocation STONE =
      ResourceLocation.parse("overgeared:stone_smithing_anvil");
  private static final ResourceLocation CINCINNASITE =
      ResourceLocation.parse("betternether:cincinnasite_anvil");
  private static final ResourceLocation FORGED_CINCINNASITE =
      ResourceLocation.parse("betternether:cincinnasite_forged");

  public static final String REPAIR_TITLE = "aeroscapes_reimagine.anvil.repair";
  public static final String REFORGE_TITLE = "aeroscapes_reimagine.anvil.reforge";

  public static final int FORGE_TAB = 180;
  public static final int REPAIR_TAB = 181;
  public static final int REFORGE_TAB = 182;

  private UnifiedAnvil() {}

  public interface AttachedMenu {
    @Nullable
    BlockEntity aeroscapes$anvil();
  }

  public interface NativeForgingMenu extends AttachedMenu {}

  public static boolean isIronAnvil(BlockState state) {
    return hasBlockId(state, IRON);
  }

  public static boolean isForgingAnvil(BlockState state) {
    return isIronAnvil(state) || hasBlockId(state, STONE);
  }

  @Nullable
  static BlockEntity forgingAnchor(AbstractContainerMenu menu) {
    if (!(menu instanceof NativeForgingMenu attached)) return null;
    var anchor = attached.aeroscapes$anvil();
    return anchor != null && isForgingAnvil(anchor.getBlockState()) ? anchor : null;
  }

  private static boolean hasBlockId(BlockState state, ResourceLocation id) {
    return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
  }

  public static boolean workshopAvailable() {
    return BuiltInRegistries.BLOCK.containsKey(IRON)
        && ModList.get().isLoaded("easyanvils")
        && ModList.get().isLoaded("tieredneo");
  }

  public static boolean canUse(Player player, BlockEntity anchor) {
    BlockPos pos = anchor.getBlockPos();
    return !player.isSpectator()
        && player.level() == anchor.getLevel()
        && player.level().isLoaded(pos)
        && player.level().getBlockEntity(pos) == anchor
        && player.canInteractWithBlock(pos, 4.0);
  }

  @Nullable
  public static BlockPos position(AbstractContainerMenu menu, Player player) {
    if (menu instanceof AttachedMenu attached) {
      BlockEntity anchor = attached.aeroscapes$anvil();
      if (anchor != null && canUse(player, anchor)) return anchor.getBlockPos();
    }
    return null;
  }

  public static boolean openForging(ServerPlayer player, BlockPos pos) {
    Level level = player.level();
    if (!level.isLoaded(pos)) return false;
    BlockState state = level.getBlockState(pos);
    BlockEntity anchor = level.getBlockEntity(pos);
    if (!isForgingAnvil(state) || anchor == null || !canUse(player, anchor)) return false;
    AbstractContainerMenu previous = player.containerMenu;
    // The native click also enforces Overgeared's reservation while another smith works.
    state.useWithoutItem(
        level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    return player.containerMenu != previous && pos.equals(position(player.containerMenu, player));
  }

  public static boolean switchTab(ServerPlayer player, AbstractContainerMenu source, int tab) {
    if (player.containerMenu != source || !workshopAvailable()) return false;
    BlockPos pos = position(source, player);
    if (pos == null || !source.stillValid(player)) return false;
    Level level = player.level();
    if (tab == FORGE_TAB) {
      return !(source instanceof WorkshopRepairMenu || source instanceof ReforgeMenu)
          || openForging(player, pos);
    }
    if (!isIronAnvil(level.getBlockState(pos))) return false;
    if (tab == REPAIR_TAB) {
      BlockEntity anchor = level.getBlockEntity(pos);
      return source instanceof WorkshopRepairMenu
          || anchor != null
              && player
                  .openMenu(
                      new SimpleMenuProvider(
                          (id, inventory, actor) -> new WorkshopRepairMenu(id, inventory, anchor),
                          Component.translatable(REPAIR_TITLE)))
                  .isPresent();
    }
    if (tab == REFORGE_TAB) {
      return source instanceof ReforgeMenu
          || player
              .openMenu(
                  new SimpleMenuProvider(
                      (id, inventory, actor) ->
                          new ReforgeMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                      Component.translatable(REFORGE_TITLE)),
                  buffer -> buffer.writeBlockPos(pos))
              .isPresent();
    }
    return false;
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void useLegacyAnvil(PlayerInteractEvent.RightClickBlock event) {
    if (!workshopAvailable()) return;
    Level level = event.getLevel();
    BlockPos pos = event.getPos();
    BlockState state = level.getBlockState(pos);
    BlockState original = BlockConversionHandler.convertToVanillaBlock(state);
    boolean netherAnvil = hasBlockId(original, CINCINNASITE);
    if (!netherAnvil
        && !original.is(Blocks.ANVIL)
        && !original.is(Blocks.CHIPPED_ANVIL)
        && !original.is(Blocks.DAMAGED_ANVIL)) return;

    event.setCanceled(true);
    event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    if (!(event.getEntity() instanceof ServerPlayer player)
        || player.isSpectator()
        || !player.mayBuild()
        || !level.mayInteract(player, pos)) return;
    if (level.getBlockEntity(pos) instanceof BaseContainerBlockEntity old && !old.canOpen(player))
      return;
    if (netherAnvil) {
      if (!level.removeBlock(pos, false)) return;
      player
          .getInventory()
          .placeItemBackInInventory(
              new ItemStack(BuiltInRegistries.ITEM.get(FORGED_CINCINNASITE), 4));
      player.getInventory().placeItemBackInInventory(new ItemStack(Items.NETHER_BRICKS, 3));
    } else {
      BlockState replacement = BuiltInRegistries.BLOCK.get(IRON).withPropertiesOf(state);
      // Easy Anvils drops the stored input slots on removal; its output is only a preview.
      if (level.setBlockAndUpdate(pos, replacement)) openForging(player, pos);
    }
  }

  private static final class WorkshopRepairMenu extends ModAnvilMenu implements AttachedMenu {
    private final BlockEntity anchor;

    private WorkshopRepairMenu(int id, Inventory inventory, BlockEntity anchor) {
      super(
          id,
          inventory,
          new AnvilBlockEntity(
              anchor.getBlockPos(),
              BlockConversionHandler.convertFromVanillaBlock(Blocks.ANVIL.defaultBlockState())),
          ContainerLevelAccess.create(inventory.player.level(), anchor.getBlockPos()));
      this.anchor = anchor;
    }

    @Override
    public BlockEntity aeroscapes$anvil() {
      return anchor;
    }

    @Override
    public boolean stillValid(Player player) {
      return canUse(player, anchor) && isIronAnvil(anchor.getBlockState());
    }

    @Override
    public void removed(Player player) {
      super.removed(player);
      // No separate block inventory exists for a repair tab on the smithing anvil.
      clearContainer(player, inputSlots);
    }
  }
}

package dev.aeroscapes.equipment.workshop;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.betterx.bclib.recipes.AnvilRecipe;
import org.betterx.bclib.recipes.AnvilRecipeInput;

public final class EndForgeMenu extends ItemCombinerMenu {
  static final int PREVIOUS = 0;
  static final int NEXT = 1;
  static final int WORKSHOP = 2;
  private static final int MATERIAL = 0;
  private static final int HAMMER = 1;
  private static final int TOOLING = 2;
  private static final int RESULT = 3;
  @Nullable private final BlockEntity anchor;
  private final DataSlot selection = DataSlot.standalone();
  private final DataSlot alternatives = DataSlot.standalone();
  private List<RecipeHolder<AnvilRecipe>> matches = List.of();

  public EndForgeMenu(int id, Inventory inventory) {
    this(id, inventory, ContainerLevelAccess.NULL);
  }

  public EndForgeMenu(int id, Inventory inventory, ContainerLevelAccess access) {
    super(EndForge.MENU.get(), id, inventory, access);
    anchor = access.evaluate((level, pos) -> level.getBlockEntity(pos), null);
    addDataSlot(selection);
    addDataSlot(alternatives);
  }

  @Override
  protected ItemCombinerMenuSlotDefinition createInputSlotDefinitions() {
    return ItemCombinerMenuSlotDefinition.create()
        .withSlot(
            MATERIAL,
            26,
            45,
            stack -> !AnvilRecipe.isHammer(stack.getItem()) && EndForge.toolingLevel(stack) == 0)
        .withSlot(HAMMER, 53, 45, stack -> AnvilRecipe.isHammer(stack.getItem()))
        .withSlot(TOOLING, 80, 45, stack -> EndForge.toolingLevel(stack) > 0)
        .withResultSlot(RESULT, 134, 45)
        .build();
  }

  @Override
  public boolean stillValid(Player actor) {
    if (actor.level().isClientSide()) return super.stillValid(actor);
    return anchor != null && UnifiedAnvil.canUse(actor, anchor) && super.stillValid(actor);
  }

  @Override
  protected boolean isValidBlock(BlockState state) {
    return UnifiedAnvil.isForgingAnvil(state);
  }

  @Override
  public int getSlotToQuickMoveTo(ItemStack stack) {
    if (EndForge.toolingLevel(stack) > 0) return TOOLING;
    return AnvilRecipe.isHammer(stack.getItem()) ? HAMMER : MATERIAL;
  }

  @Override
  public void createResult() {
    if (player.level().isClientSide()) return;
    RecipeHolder<AnvilRecipe> previous = selected();
    int level = EndForge.toolingLevel(inputSlots.getItem(TOOLING));
    AnvilRecipeInput input = input(null);
    matches =
        player
            .level()
            .getRecipeManager()
            .getRecipesFor(AnvilRecipe.TYPE, input, player.level())
            .stream()
            .filter(holder -> holder.value().getAnvilLevel() <= level)
            .filter(
                holder ->
                    WorkshopManufacture.allowed(
                        player, holder.value().getResultItem(player.registryAccess()), true))
            .toList();
    selection.set(0);
    if (previous != null) {
      for (int index = 0; index < matches.size(); index++) {
        if (matches.get(index).id().equals(previous.id())) {
          selection.set(index);
          break;
        }
      }
    }
    alternatives.set(matches.size());
    updateResult();
  }

  private AnvilRecipeInput input(TagKey<Item> hammerTag) {
    return new AnvilRecipeInput(
        inputSlots.getItem(MATERIAL), inputSlots.getItem(HAMMER), hammerTag);
  }

  private RecipeHolder<AnvilRecipe> selected() {
    return selection.get() < matches.size() ? matches.get(selection.get()) : null;
  }

  private void updateResult() {
    RecipeHolder<AnvilRecipe> selected = selected();
    ItemStack output = ItemStack.EMPTY;
    if (selected != null) {
      var recipe = selected.value();
      output = recipe.assemble(input(recipe.getAllowedTools()), player.registryAccess()).copy();
    }
    resultSlots.setItem(0, output);
    broadcastChanges();
  }

  @Override
  protected boolean mayPickup(Player actor, boolean hasResult) {
    if (!hasResult || !stillValid(actor)) return false;
    if (actor.level().isClientSide()) return true;
    RecipeHolder<AnvilRecipe> selected = selected();
    if (selected == null) return false;
    var recipe = selected.value();
    AnvilRecipeInput input = input(recipe.getAllowedTools());
    return EndForge.toolingLevel(inputSlots.getItem(TOOLING)) >= recipe.getAnvilLevel()
        && recipe.matches(input)
        && recipe.checkHammerDurability(input, actor)
        && WorkshopManufacture.allowed(actor, recipe.getResultItem(actor.registryAccess()), true);
  }

  @Override
  protected void onTake(Player actor, ItemStack stack) {
    if (!(actor instanceof ServerPlayer serverPlayer)) return;
    RecipeHolder<AnvilRecipe> selected = selected();
    if (selected == null || !mayPickup(actor, true)) return;
    var recipe = selected.value();
    AnvilRecipeInput input = input(recipe.getAllowedTools());
    recipe.craft(input, actor);
    input.getIngredient().shrink(recipe.getInputCount());
    if (!actor.isCreative() && actor.getRandom().nextDouble() < 0.1) {
      inputSlots.getItem(TOOLING).hurtAndBreak(1, serverPlayer, EquipmentSlot.OFFHAND);
    }
    access.execute((level, pos) -> level.levelEvent(1030, pos, 0));
    inputSlots.setChanged();
  }

  @Override
  public ItemStack quickMoveStack(Player actor, int index) {
    if (index == RESULT) {
      ItemStack output = getSlot(RESULT).getItem();
      if (!mayPickup(actor, !output.isEmpty()) || !canFit(output)) return ItemStack.EMPTY;
    }
    return super.quickMoveStack(actor, index);
  }

  private boolean canFit(ItemStack output) {
    int remaining = output.getCount();
    for (int slot = RESULT + 1; slot < slots.size(); slot++) {
      var destination = getSlot(slot);
      ItemStack current = destination.getItem();
      if (current.isEmpty() || ItemStack.isSameItemSameComponents(current, output)) {
        remaining -= destination.getMaxStackSize(output) - current.getCount();
        if (remaining <= 0) return true;
      }
    }
    return false;
  }

  @Override
  public boolean clickMenuButton(Player actor, int button) {
    if (!(actor instanceof ServerPlayer serverPlayer) || !stillValid(actor)) return false;
    if (button == WORKSHOP) {
      return access.evaluate((level, pos) -> UnifiedAnvil.openForging(serverPlayer, pos), false);
    }
    if (matches.size() < 2 || (button != PREVIOUS && button != NEXT)) return false;
    selection.set(Math.floorMod(selection.get() + (button == NEXT ? 1 : -1), matches.size()));
    updateResult();
    return true;
  }

  int selection() {
    return selection.get();
  }

  int alternatives() {
    return alternatives.get();
  }
}

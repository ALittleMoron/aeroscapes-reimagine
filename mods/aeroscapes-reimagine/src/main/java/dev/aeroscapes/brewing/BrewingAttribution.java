package dev.aeroscapes.brewing;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

public final class BrewingAttribution {
  public static final int INGREDIENT = 3;
  private static final int INPUTS = INGREDIENT + 1;
  private static final int MAX_CLAIM_STACKS = 11;
  private static final String DATA = "aeroscapes_brewing_batch";

  @Nullable private UUID player;
  private List<ItemStack> inputs = List.of();

  public static List<ItemStack> snapshot(Container stand) {
    var stacks = new ArrayList<ItemStack>(INPUTS);
    for (int slot = 0; slot < INPUTS; slot++) stacks.add(stand.getItem(slot).copy());
    return stacks;
  }

  public boolean record(ServerPlayer actor, Container stand, List<ItemStack> before) {
    if (actor instanceof FakePlayer || actor.isSpectator()) return false;
    var after = snapshot(stand);
    boolean changed = false;
    boolean added = false;
    for (int slot = 0; slot < INPUTS; slot++) {
      var old = before.get(slot);
      var current = after.get(slot);
      changed |= !ItemStack.matches(old, current);
      added |=
          !current.isEmpty()
              && (current.getCount() > old.getCount()
                  || !ItemStack.isSameItemSameComponents(old, current));
    }
    if (!changed) return false;
    clear();
    if (added) claim(actor, after);
    stand.setChanged();
    return added;
  }

  public void claim(ServerPlayer actor, List<ItemStack> addedInputs) {
    if (actor instanceof FakePlayer || actor.isSpectator()) return;
    player = actor.getUUID();
    inputs = addedInputs.stream().map(ItemStack::copy).toList();
  }

  @Nullable
  public ServerPlayer actor(ServerLevel level, List<ItemStack> inventory) {
    if (player == null) return null;
    if (inventory.size() < inputs.size()) {
      clear();
      return null;
    }
    for (int slot = 0; slot < inputs.size(); slot++) {
      if (!ItemStack.matches(inputs.get(slot), inventory.get(slot))) {
        clear();
        return null;
      }
    }
    var online = level.getServer().getPlayerList().getPlayer(player);
    return online == null || online.isSpectator() ? null : online;
  }

  public void clear() {
    player = null;
    inputs = List.of();
  }

  public void save(CompoundTag tag, HolderLookup.Provider registries) {
    if (player == null) return;
    var claim = new CompoundTag();
    claim.putUUID("actor", player);
    claim.putInt("size", inputs.size());
    var stacks = NonNullList.withSize(inputs.size(), ItemStack.EMPTY);
    for (int slot = 0; slot < inputs.size(); slot++) stacks.set(slot, inputs.get(slot));
    ContainerHelper.saveAllItems(claim, stacks, registries);
    tag.put(DATA, claim);
  }

  public void load(CompoundTag tag, HolderLookup.Provider registries) {
    clear();
    var claim = tag.getCompound(DATA);
    if (!claim.hasUUID("actor")) return;
    int size = claim.contains("size") ? claim.getInt("size") : INPUTS;
    if (size < 1 || size > MAX_CLAIM_STACKS) return;
    var stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    ContainerHelper.loadAllItems(claim, stacks, registries);
    player = claim.getUUID("actor");
    inputs = stacks;
  }

  public interface Stand {
    BrewingAttribution aeroscapes$brewAttribution();
  }

  public interface ToilCauldron {
    void aeroscapes$recordBrewActor(ServerPlayer player);
  }

  public interface AspectCauldron {
    void aeroscapes$recordExperiment(ServerPlayer player);

    void aeroscapes$creditExperiment(ServerLevel level);
  }
}

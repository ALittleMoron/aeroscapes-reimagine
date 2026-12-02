package dev.aeroscapes.equipment.tailoring;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public record TailoringOrder(
    UUID owner, ResourceLocation pattern, boolean manual, int practice, List<ItemStack> outputs) {
  public TailoringOrder {
    outputs = List.copyOf(outputs);
  }

  public CompoundTag save(HolderLookup.Provider registries) {
    var state = new CompoundTag();
    state.putUUID("owner", owner);
    state.putString("pattern", pattern.toString());
    state.putBoolean("manual", manual);
    state.putInt("practice", practice);
    var items = new ListTag();
    for (var output : outputs) items.add(output.save(registries));
    state.put("outputs", items);
    return state;
  }

  public static TailoringOrder load(CompoundTag state, HolderLookup.Provider registries) {
    if (!state.hasUUID("owner")) return null;
    var pattern = ResourceLocation.tryParse(state.getString("pattern"));
    if (pattern == null) return null;
    var outputs = new ArrayList<ItemStack>();
    for (Tag item : state.getList("outputs", Tag.TAG_COMPOUND)) {
      ItemStack.parse(registries, item).ifPresent(outputs::add);
    }
    if (outputs.isEmpty()) return null;
    return new TailoringOrder(
        state.getUUID("owner"),
        pattern,
        state.getBoolean("manual"),
        state.getInt("practice"),
        outputs);
  }

  public interface Storage {
    Tailoring.Session aeroscapes$session();

    void aeroscapes$session(Tailoring.Session session);

    TailoringOrder aeroscapes$order();

    void aeroscapes$order(TailoringOrder order);
  }
}

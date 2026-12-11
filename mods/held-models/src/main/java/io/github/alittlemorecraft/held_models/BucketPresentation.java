package io.github.alittlemorecraft.held_models;

import java.util.Objects;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.SolidBucketItem;

/** Physical vessels, including provider vessels registered by the pack. */
public final class BucketPresentation {
  private static Adapter adapter = new Adapter() {};

  private BucketPresentation() {}

  public static void register(Adapter provider) {
    adapter = Objects.requireNonNull(provider);
  }

  public static boolean physical(Item item) {
    boolean vanilla =
        item instanceof BucketItem
            || item instanceof MilkBucketItem
            || item instanceof SolidBucketItem;
    return adapter.physical(item, vanilla);
  }

  public static boolean physical(ItemStack stack, RegistryAccess registries) {
    return adapter.physical(stack, registries, physical(stack.getItem()));
  }

  public interface Adapter {
    default boolean physical(Item item, boolean vanilla) {
      return vanilla;
    }

    default boolean physical(ItemStack stack, RegistryAccess registries, boolean physical) {
      return physical;
    }
  }
}

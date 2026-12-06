package dev.aeroscapes.mixin.atmosphere;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "snownee.jade.addon.harvest.HarvestToolProvider", remap = false)
abstract class JadeHarvestToolsMixin {
  @ModifyArg(
      method = "<clinit>",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lsnownee/jade/addon/harvest/SimpleToolHandler;create(Lnet/minecraft/resources/ResourceLocation;Ljava/util/List;)Lsnownee/jade/addon/harvest/SimpleToolHandler;",
              ordinal = 0),
      index = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static List<Item> aeroscapes$packPickaxes(List<Item> vanilla) {
    var pickaxes = new ArrayList<>(vanilla);
    pickaxes.add(pickaxes.indexOf(Items.IRON_PICKAXE), pickaxe("copper_pickaxe"));
    pickaxes.add(pickaxes.indexOf(Items.DIAMOND_PICKAXE), pickaxe("steel_pickaxe"));
    return List.copyOf(pickaxes);
  }

  private static Item pickaxe(String name) {
    return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("overgeared", name));
  }
}

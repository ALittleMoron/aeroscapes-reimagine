package dev.aeroscapes.aquatic.client;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class ConchModelProperties {
  private ConchModelProperties() {}

  @SubscribeEvent
  public static void setup(FMLClientSetupEvent event) {
    event.enqueueWork(
        () ->
            BuiltInRegistries.ITEM
                .getOptional(
                    ResourceLocation.fromNamespaceAndPath("hybrid_aquatic", "ominous_conch"))
                .ifPresent(
                    conch ->
                        ItemProperties.register(
                            conch,
                            ResourceLocation.withDefaultNamespace("tooting"),
                            (stack, level, user, seed) ->
                                user != null && user.isUsingItem() && user.getUseItem() == stack
                                    ? 1
                                    : 0)));
  }
}

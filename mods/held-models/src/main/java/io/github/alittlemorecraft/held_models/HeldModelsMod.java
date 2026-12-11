package io.github.alittlemorecraft.held_models;

import io.github.alittlemorecraft.held_models.HeldModelsConfig.Category;
import io.github.alittlemorecraft.held_models.client.HeldModelsConfigScreen;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.AddPackFindersEvent;

@Mod(value = HeldModelsMod.ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = HeldModelsMod.ID, value = Dist.CLIENT)
public final class HeldModelsMod {
  public static final String ID = "held_models";
  static final ResourceLocation MODEL_PACK = ResourceLocation.fromNamespaceAndPath(ID, "models");
  private static Function<List<PackResources>, Map<ResourceLocation, Category>> packItems =
      packs -> Map.of();
  private static BooleanSupplier masterEnabled = () -> true;

  public HeldModelsMod(ModContainer container) {
    HeldModelsConfig.register(container);
    HeldModelsConfigScreen.register(container, HeldModelsMod::masterEnabled);
  }

  public static void registerPackItems(
      Function<List<PackResources>, Map<ResourceLocation, Category>> items,
      BooleanSupplier master) {
    packItems = Objects.requireNonNull(items);
    masterEnabled = Objects.requireNonNull(master);
  }

  public static boolean isEnabled(ResourceLocation id) {
    return ItemModelResources.active(id);
  }

  static boolean masterEnabled() {
    return masterEnabled.getAsBoolean();
  }

  static void refreshCatalogue(List<PackResources> packs) {
    var supported = new LinkedHashMap<>(VanillaHeldModels.supportedItems());
    packItems.apply(packs).forEach(supported::putIfAbsent);
    HeldModelsConfig.setSupportedItems(supported);
  }

  @SubscribeEvent
  public static void registerModels(AddPackFindersEvent event) {
    event.addPackFinders(
        MODEL_PACK,
        PackType.CLIENT_RESOURCES,
        Component.translatable("resourcePack.held_models.name"),
        PackSource.BUILT_IN,
        true,
        Pack.Position.TOP);
  }
}

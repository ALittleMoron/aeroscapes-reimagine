package io.github.alittlemorecraft.held_models;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.AddPackFindersEvent;

@Mod(value = HeldModelsMod.ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = HeldModelsMod.ID, value = Dist.CLIENT)
public final class HeldModelsMod {
  public static final String ID = "held_models";

  static boolean loaded(String id) {
    var mods = ModList.get();
    return mods != null && mods.isLoaded(id);
  }

  @SubscribeEvent
  public static void registerModels(AddPackFindersEvent event) {
    if (ItemModelResources.usesExternalPacks()) return;
    event.addPackFinders(
        ResourceLocation.fromNamespaceAndPath(ID, "models"),
        PackType.CLIENT_RESOURCES,
        Component.translatable("resourcePack.held_models.name"),
        PackSource.BUILT_IN,
        true,
        Pack.Position.TOP);
  }
}

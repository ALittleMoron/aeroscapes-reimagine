package dev.aeroscapes.sky;

import dev.dacite.skywhales.entity.SkyWhale;
import io.github.alittlemorecraft.sky_fauna.FaunaEncounters;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;

public final class IslandFauna implements FaunaEncounters.Environment {
  private static final ResourceKey<Biome> VOID =
      ResourceKey.create(Registries.BIOME, ResourceLocation.parse("aeroscapes_reimagine:void"));

  private IslandFauna() {}

  public static void register() {
    FaunaEncounters.useEnvironment(new IslandFauna());
  }

  @Override
  public boolean openBelowSurface(Holder<Biome> biome) {
    return biome.is(VOID);
  }

  @Override
  public boolean excludesEncounter(ServerLevel level, AABB bounds) {
    return !level.getEntitiesOfClass(SkyWhale.class, bounds.inflate(24)).isEmpty();
  }
}

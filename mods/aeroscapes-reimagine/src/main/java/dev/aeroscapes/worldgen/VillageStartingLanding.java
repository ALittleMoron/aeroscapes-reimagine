package dev.aeroscapes.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

public final class VillageStartingLanding extends SavedData {
  private static final String DATA_ID = "aeroscapes_village_start";
  private static final String POSITION = "position";
  private static final Factory<VillageStartingLanding> FACTORY =
      new Factory<>(VillageStartingLanding::new, VillageStartingLanding::load);

  private @Nullable BlockPos position;

  static void record(ServerLevel level, BlockPos position) {
    var data = level.getDataStorage().computeIfAbsent(FACTORY, DATA_ID);
    data.position = position.immutable();
    data.setDirty();
  }

  public static boolean matchesSafeLanding(
      ServerLevel level, BlockPos spawn, EntityDimensions dimensions) {
    if (level.dimension() != Level.OVERWORLD) return false;
    var data = level.getDataStorage().get(FACTORY, DATA_ID);
    return data != null
        && spawn.equals(data.position)
        && VillageStartingSpawn.safeStanding(level, spawn, dimensions);
  }

  private static VillageStartingLanding load(CompoundTag tag, HolderLookup.Provider registries) {
    var data = new VillageStartingLanding();
    if (tag.contains(POSITION, Tag.TAG_LONG)) data.position = BlockPos.of(tag.getLong(POSITION));
    return data;
  }

  @Override
  public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
    if (position != null) tag.putLong(POSITION, position.asLong());
    return tag;
  }
}

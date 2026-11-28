package dev.aeroscapes.worldgen;

import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

final class StarterShipData extends SavedData {
  private static final String KEY = "aeroscapes_starter_ship";
  private static final Factory<StarterShipData> FACTORY =
      new Factory<>(StarterShipData::new, StarterShipData::load);
  private UUID ship;
  private UUID trackingPoint;
  @Nullable private ChunkPos holdingChunk;

  static StarterShipData get(ServerLevel level) {
    return level.getDataStorage().get(FACTORY, KEY);
  }

  UUID ship() {
    return ship;
  }

  UUID trackingPoint() {
    return trackingPoint;
  }

  @Nullable
  ChunkPos holdingChunk() {
    return holdingChunk;
  }

  void rememberHoldingChunk(ChunkPos chunk) {
    if (!chunk.equals(holdingChunk)) {
      holdingChunk = chunk;
      setDirty();
    }
  }

  static void remember(ServerLevel level, UUID ship, UUID trackingPoint) {
    StarterShipData data = level.getDataStorage().computeIfAbsent(FACTORY, KEY);
    data.ship = ship;
    data.trackingPoint = trackingPoint;
    data.holdingChunk = null;
    data.setDirty();
  }

  private static StarterShipData load(CompoundTag tag, HolderLookup.Provider registries) {
    StarterShipData data = new StarterShipData();
    if (tag.hasUUID("ship")) data.ship = tag.getUUID("ship");
    if (tag.hasUUID("trackingPoint")) data.trackingPoint = tag.getUUID("trackingPoint");
    if (tag.contains("holdingChunk")) data.holdingChunk = new ChunkPos(tag.getLong("holdingChunk"));
    return data;
  }

  @Override
  public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
    if (ship != null) tag.putUUID("ship", ship);
    if (trackingPoint != null) tag.putUUID("trackingPoint", trackingPoint);
    if (holdingChunk != null) tag.putLong("holdingChunk", holdingChunk.toLong());
    return tag;
  }
}

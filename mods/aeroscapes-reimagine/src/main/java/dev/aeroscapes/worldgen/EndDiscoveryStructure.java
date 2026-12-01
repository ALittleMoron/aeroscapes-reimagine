package dev.aeroscapes.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class EndDiscoveryStructure extends Structure {
  private static final int RADIUS = 6;
  private static final MapCodec<EndDiscoveryStructure> CODEC =
      RecordCodecBuilder.mapCodec(
          instance ->
              instance
                  .group(
                      settingsCodec(instance),
                      ResourceLocation.CODEC
                          .fieldOf("template")
                          .forGetter(structure -> structure.templateId))
                  .apply(instance, EndDiscoveryStructure::new));
  private static final DeferredRegister<StructureType<?>> TYPES =
      DeferredRegister.create(Registries.STRUCTURE_TYPE, "aeroscapes_reimagine");
  private static final DeferredRegister<StructurePieceType> PIECES =
      DeferredRegister.create(Registries.STRUCTURE_PIECE, "aeroscapes_reimagine");
  private static final DeferredHolder<StructureType<?>, StructureType<EndDiscoveryStructure>> TYPE =
      TYPES.register("end_discovery", () -> () -> CODEC);
  private static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
      PIECES.register("end_discovery", () -> Piece::new);

  private final ResourceLocation templateId;

  private EndDiscoveryStructure(StructureSettings settings, ResourceLocation templateId) {
    super(settings);
    this.templateId = templateId;
  }

  static void register(IEventBus bus) {
    TYPES.register(bus);
    PIECES.register(bus);
  }

  @Override
  protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
    var generator = context.chunkGenerator();
    var center = context.chunkPos().getMiddleBlockPosition(0);
    var heights = context.heightAccessor();
    int low = heights.getMaxBuildHeight();
    int high = heights.getMinBuildHeight();
    for (int dx = -RADIUS; dx <= RADIUS; dx += 3) {
      for (int dz = -RADIUS; dz <= RADIUS; dz += 3) {
        int surface =
            generator.getFirstOccupiedHeight(
                center.getX() + dx,
                center.getZ() + dz,
                Heightmap.Types.WORLD_SURFACE_WG,
                heights,
                context.randomState());
        if (surface < 48) return Optional.empty();
        low = Math.min(low, surface);
        high = Math.max(high, surface);
        if (high - low > 2) return Optional.empty();
      }
    }
    var origin = center.offset(-RADIUS, high - 2, -RADIUS);
    var rotation = Rotation.getRandom(context.random());
    return Optional.of(
        new GenerationStub(
            center.atY(high + 1),
            builder ->
                builder.addPiece(
                    new Piece(context.structureTemplateManager(), templateId, origin, rotation))));
  }

  @Override
  public StructureType<?> type() {
    return TYPE.get();
  }

  private static final class Piece extends TemplateStructurePiece {
    private Piece(
        StructureTemplateManager manager,
        ResourceLocation templateId,
        BlockPos origin,
        Rotation rotation) {
      super(
          PIECE.get(), 0, manager, templateId, templateId.toString(), placement(rotation), origin);
    }

    private Piece(StructurePieceSerializationContext context, CompoundTag tag) {
      super(
          PIECE.get(),
          tag,
          context.structureTemplateManager(),
          id -> placement(Rotation.valueOf(tag.getString("Rotation"))));
    }

    private static StructurePlaceSettings placement(Rotation rotation) {
      return new StructurePlaceSettings()
          .setRotation(rotation)
          .setRotationPivot(new BlockPos(RADIUS, 0, RADIUS));
    }

    @Override
    protected void addAdditionalSaveData(
        StructurePieceSerializationContext context, CompoundTag tag) {
      super.addAdditionalSaveData(context, tag);
      tag.putString("Rotation", getRotation().name());
    }

    @Override
    protected void handleDataMarker(
        String marker,
        BlockPos position,
        ServerLevelAccessor level,
        RandomSource random,
        BoundingBox bounds) {
      // The templates contain ordinary chest block entities with loot table references.
    }
  }
}

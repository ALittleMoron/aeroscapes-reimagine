package dev.aeroscapes.end.client;

import com.github.razorplay01.sway.api.SwayAPI;
import com.github.razorplay01.sway.api.behavior.BehaviorKey;
import com.github.razorplay01.sway.api.behavior.SwayBehavior;
import com.github.razorplay01.sway.api.behavior.contributors.DeformationContributor;
import com.github.razorplay01.sway.api.behavior.contributors.MultiBlockContributor;
import com.github.razorplay01.sway.client.SwayData;
import com.github.razorplay01.sway.client.SwayEngine;
import com.github.razorplay01.sway.client.behavior.BuiltinBehaviors;
import com.github.razorplay01.sway.client.render.VertexMutator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

final class SwayPlantPairs {
  private SwayPlantPairs() {}

  static void registerTallMoss(Block block) {
    var definition = block.getStateDefinition();
    if (!(definition.getProperty("top") instanceof BooleanProperty top)
        || !(definition.getProperty("rotation") instanceof IntegerProperty rotation)) {
      throw new IllegalArgumentException("Unexpected tall moss block properties: " + block);
    }
    register(new TallMoss(block, top, rotation), block);
  }

  static void registerAquaticPair(Block stem, Block tip) {
    var column =
        new AquaticColumn(
            state -> {
              if (state.is(stem)) return Section.STEM;
              return state.is(tip) ? Section.TIP : Section.OUTSIDE;
            });
    register(column, stem, tip);
  }

  static void registerEndLily(Block block) {
    var shape = Objects.requireNonNull(block.getStateDefinition().getProperty("shape"));
    register(new AquaticColumn(lilySections(block, shape)), block);
  }

  private static <T extends Comparable<T>> Function<BlockState, Section> lilySections(
      Block block, Property<T> shape) {
    T bottom = shape.getValue("bottom").orElseThrow();
    T middle = shape.getValue("middle").orElseThrow();
    T top = shape.getValue("top").orElseThrow();
    return state -> {
      if (!state.is(block)) return Section.OUTSIDE;
      var section = state.getValue(shape);
      if (section.equals(bottom)) return Section.ROOT;
      if (section.equals(middle)) return Section.STEM;
      return section.equals(top) ? Section.TIP : Section.OUTSIDE;
    };
  }

  private static void register(SwayBehavior behavior, Block anchorBlock, Block... otherBlocks) {
    if (SwayAPI.isInteractive(anchorBlock)) return;
    for (Block block : otherBlocks) {
      if (SwayAPI.isInteractive(block)) return;
    }
    var id = BuiltInRegistries.BLOCK.getKey(anchorBlock);
    var shape =
        BehaviorKey.create(
            "aeroscapes_reimagine", "foliage/" + id.getNamespace() + "/" + id.getPath());
    SwayAPI.registerBehavior(shape, behavior);
    var pipeline =
        List.of(
            BuiltinBehaviors.ENTITY_COLLISION_KEY,
            BuiltinBehaviors.PROXIMITY_FORCE_KEY,
            shape,
            BuiltinBehaviors.multiplierKey(1.0F));
    SwayAPI.setBlockPipeline(anchorBlock, pipeline);
    for (Block block : otherBlocks) {
      SwayAPI.setBlockPipeline(block, pipeline);
    }
  }

  private static float rootedWeight(float progress) {
    var clamped = Math.min(progress, 1.0F);
    return clamped > 0.05F ? clamped * clamped : 0.0F;
  }

  private static ClientLevel currentLevel() {
    var client = Minecraft.getInstance();
    return client == null ? null : client.level;
  }

  private interface RootedPlant extends MultiBlockContributor, DeformationContributor {
    BlockPos anchor(BlockPos pos, BlockState state, BlockGetter level);

    @Override
    default BlockPos getAnchorPosition(BlockPos pos, BlockState state) {
      var level = currentLevel();
      return level == null ? pos : anchor(pos, state, level);
    }

    @Override
    default void transformQuad(
        VertexMutator vertex, SwayData data, BlockState state, BlockPos pos) {
      if (pos != null) {
        var root = getAnchorPosition(pos, state);
        if (!root.equals(pos)) {
          // The CPU model samples its own position. Render all sections with the root's force.
          var rootForce = SwayEngine.get(root);
          if (rootForce == null || rootForce.intensity < 0.01F) return;
          data = rootForce.getInterpolated(SwayEngine.getSmoothness());
        }
      }
      DeformationContributor.super.transformQuad(vertex, data, state, pos);
    }
  }

  record TallMoss(Block block, BooleanProperty top, IntegerProperty rotation)
      implements RootedPlant {
    @Override
    public boolean appliesTo(BlockState state) {
      return state.is(block);
    }

    @Override
    public BlockPos anchor(BlockPos pos, BlockState state, BlockGetter level) {
      if (!state.getValue(top)) return pos;
      var below = pos.below();
      return matches(state, level.getBlockState(below), false) ? below : pos;
    }

    @Override
    public Collection<BlockPos> getLinkedBlocks(
        BlockPos root, BlockState state, ClientLevel level) {
      return level == null ? List.of() : linked(root, state, level);
    }

    List<BlockPos> linked(BlockPos root, BlockState state, BlockGetter level) {
      // SWAY already propagates contact on the upper half to its anchor.
      if (state.getValue(top)) return List.of();
      var above = root.above();
      return matches(state, level.getBlockState(above), true) ? List.of(above) : List.of();
    }

    private boolean matches(BlockState state, BlockState other, boolean upper) {
      return other.is(block)
          && other.getValue(top) == upper
          && other.getValue(rotation).equals(state.getValue(rotation));
    }

    @Override
    public float getVertexWeight(float y, BlockState state, BlockPos pos) {
      return rootedWeight((y + (state.getValue(top) ? 1 : 0)) / 2);
    }
  }

  enum Section {
    OUTSIDE,
    ROOT,
    STEM,
    TIP
  }

  record AquaticColumn(Function<BlockState, Section> section) implements RootedPlant {
    private static final int CONTACT_FLEX_HEIGHT = 4;

    @Override
    public boolean appliesTo(BlockState state) {
      return section.apply(state) != Section.OUTSIDE;
    }

    @Override
    public BlockPos anchor(BlockPos pos, BlockState state, BlockGetter level) {
      return findRoot(pos, state, level, level.getMinBuildHeight());
    }

    private BlockPos findRoot(BlockPos pos, BlockState state, BlockGetter level, int minY) {
      var current = section.apply(state);
      if (current == Section.OUTSIDE || current == Section.ROOT) return pos;
      while (pos.getY() > minY) {
        var below = pos.below();
        var part = section.apply(level.getBlockState(below));
        if (part == Section.ROOT) return below;
        if (part != Section.STEM) break;
        pos = below;
      }
      return pos;
    }

    BlockPos tip(BlockPos root, BlockGetter level) {
      return findTip(root, level, level.getMaxBuildHeight() - 1);
    }

    private BlockPos findTip(BlockPos root, BlockGetter level, int maxY) {
      var current = section.apply(level.getBlockState(root));
      if (current == Section.OUTSIDE || current == Section.TIP) return root;
      while (root.getY() < maxY) {
        var above = root.above();
        var part = section.apply(level.getBlockState(above));
        if (part == Section.TIP) return above;
        if (part != Section.STEM) break;
        root = above;
      }
      return root;
    }

    @Override
    public Collection<BlockPos> getLinkedBlocks(
        BlockPos root, BlockState state, ClientLevel level) {
      if (level == null) return List.of();
      var top = tip(root, level);
      List<BlockPos> linked = new ArrayList<>(top.getY() - root.getY());
      for (var pos = root.above(); pos.getY() <= top.getY(); pos = pos.above()) {
        linked.add(pos);
      }
      return linked;
    }

    @Override
    public float getVertexWeight(float y, BlockState state, BlockPos pos) {
      var level = currentLevel();
      return level == null || pos == null ? rootedWeight(y) : vertexWeight(y, state, pos, level);
    }

    float vertexWeight(float y, BlockState state, BlockPos pos, BlockGetter level) {
      // Above the flexible section, the column moves with its stem. Bound the per-vertex scan.
      int minY = Math.max(level.getMinBuildHeight(), pos.getY() - CONTACT_FLEX_HEIGHT);
      var root = findRoot(pos, state, level, minY);
      int height = pos.getY() - root.getY();
      if (height >= CONTACT_FLEX_HEIGHT) return 1.0F;
      int maxY = Math.min(level.getMaxBuildHeight() - 1, root.getY() + CONTACT_FLEX_HEIGHT - 1);
      int length = findTip(root, level, maxY).getY() - root.getY() + 1;
      return rootedWeight((height + y) / length);
    }
  }
}

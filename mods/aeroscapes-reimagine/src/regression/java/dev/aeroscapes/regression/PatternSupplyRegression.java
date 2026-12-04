package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity.State;
import com.simibubi.create.foundation.utility.CreatePaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class PatternSupplyRegression implements Consumer<ServerTickEvent.Post> {
  private static final String MOD = "create_pattern_schematics:";
  private static final String PANEL = "createdeco:copper_sheet_metal";
  private static final String FILE = "two-panel-pier-section.nbt";
  private static final int FIRST_WAVE = 4;
  private static final int TOTAL_TARGETS = 6;

  private final ServerLevel level;
  private final ChunkPos chunk;
  private final boolean addedTicket;
  private final BlockPos source;
  private final BlockPos target;
  private final BlockPos cannonPos;
  private final BlockPos materialsPos;
  private final Consumer<ServerStoppingEvent> stopListener = this::stop;
  private final Block panel;
  private Path upload;
  private int ticks;
  private boolean started;
  private boolean refilled;

  private PatternSupplyRegression(ServerLevel level) {
    this.level = level;
    chunk = new ChunkPos(level.getSharedSpawnPos().offset(128, 0, 80));
    source =
        new BlockPos(
            chunk.getMinBlockX() + 3, level.getMaxBuildHeight() - 14, chunk.getMinBlockZ() + 2);
    target = source.offset(0, 0, 4);
    cannonPos = target.south(4);
    materialsPos = cannonPos.south();
    panel = block(PANEL);
    addedTicket = level.setChunkForced(chunk.x, chunk.z, true);
  }

  static void start(ServerLevel level) {
    var fixture = new PatternSupplyRegression(level);
    NeoForge.EVENT_BUS.addListener(fixture);
    NeoForge.EVENT_BUS.addListener(fixture.stopListener);
  }

  @Override
  public void accept(ServerTickEvent.Post event) {
    if (event.getServer() != level.getServer()) return;
    try {
      verifyTick();
    } catch (IOException | RuntimeException failure) {
      release();
      throw new IllegalStateException("Pattern supply fixture failed at tick " + ticks, failure);
    }
  }

  private void verifyTick() throws IOException {
    if (++ticks == 1) {
      prepare();
      return;
    }
    var cannon = cannon();
    require(
        ticks < 800, "Schematicannon did not finish three two-panel sections: " + cannon.statusMsg);
    if (!started) {
      if (cannon.state == State.PAUSED && cannon.printer.isLoaded()) {
        pressStart(cannon);
        started = true;
      }
      return;
    }
    if (!refilled
        && cannon.state == State.PAUSED
        && cannon.statusMsg.equals("missingBlock")
        && cannon.flyingBlocks.isEmpty()) {
      require(
          cannon.missingItem != null && cannon.missingItem.is(panel.asItem()),
          "Incorrect shortage item");
      require(materials().getItem(0).isEmpty(), "First batch was not consumed");
      for (int x = 0; x < TOTAL_TARGETS; x++) {
        var placed = level.getBlockState(target.east(x));
        require(
            x < FIRST_WAVE ? placed.is(panel) : placed.isAir(),
            "Pattern exceeded the supplied four panels");
      }
      LogUtils.getLogger()
          .info("Pattern supply placed four panels and paused for missing {}", PANEL);
      materials().setItem(0, craftPanels());
      refilled = true;
      return;
    }
    if (refilled && cannon.state == State.STOPPED && cannon.flyingBlocks.isEmpty()) {
      for (int x = 0; x < TOTAL_TARGETS; x++) {
        require(
            level.getBlockState(target.east(x)).is(panel),
            "Missing repeated pier panel at offset " + x);
      }
      require(
          level.isEmptyBlock(target.west()) && level.isEmptyBlock(target.east(TOTAL_TARGETS)),
          "Pattern printed past the three requested sections");
      var remainder = materials().getItem(0);
      require(
          remainder.is(panel.asItem()) && remainder.getCount() == 2,
          "Expected two of eight crafted panels left");
      release();
      LogUtils.getLogger()
          .info("Pattern supply regression passed: three sections, six panels spent, two left");
    }
  }

  private void prepare() throws IOException {
    place(source, panel);
    place(source.east(), panel);
    place(cannonPos, block("create:schematicannon"));
    place(materialsPos, Blocks.BARREL);
    materials().setItem(0, craftPanels());

    var template = new StructureTemplate();
    template.fillFromWorld(level, source, new Vec3i(2, 1, 1), false, Blocks.STRUCTURE_VOID);
    Files.createDirectories(CreatePaths.UPLOADED_SCHEMATICS_DIR);
    upload = Files.createTempDirectory(CreatePaths.UPLOADED_SCHEMATICS_DIR, "aeroscapes-pattern-");
    NbtIo.writeCompressed(template.save(new CompoundTag()), upload.resolve(FILE));
    var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(MOD + "pattern_schematic"));
    require(item instanceof SchematicItem, "Pattern schematic item is missing");
    var schematic = new ItemStack(item);
    schematic.set(AllDataComponents.SCHEMATIC_OWNER, upload.getFileName().toString());
    schematic.set(AllDataComponents.SCHEMATIC_FILE, FILE);
    schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
    schematic.set(AllDataComponents.SCHEMATIC_ROTATION, Rotation.NONE);
    schematic.set(AllDataComponents.SCHEMATIC_MIRROR, Mirror.NONE);
    schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, target);
    schematic.set(vector("schematic_clone_scale_min"), Vec3i.ZERO);
    schematic.set(vector("schematic_clone_scale_max"), new Vec3i(2, 0, 0));
    schematic.set(vector("schematic_clone_offset"), Vec3i.ZERO);
    SchematicItem.writeSize(level, schematic);
    var cannon = cannon();
    require(
        cannon.inventory.insertItem(0, schematic, false).isEmpty(),
        "Cannon rejected a Pattern Schematic");
    require(
        cannon.inventory.insertItem(4, new ItemStack(Items.GUNPOWDER), false).isEmpty(),
        "Cannon rejected ordinary gunpowder fuel");
    pressStart(cannon);
  }

  private static void pressStart(SchematicannonBlockEntity cannon) {
    cannon.state = State.RUNNING;
    cannon.statusMsg = "running";
  }

  private ItemStack craftPanels() {
    var sheet =
        new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:copper_sheet")));
    require(!sheet.isEmpty(), "Create copper sheet disappeared");
    var empty = ItemStack.EMPTY;
    var input =
        CraftingInput.of(
            3,
            3,
            List.of(
                sheet.copy(),
                empty,
                sheet.copy(),
                empty,
                empty,
                empty,
                sheet.copy(),
                empty,
                sheet.copy()));
    var alternatives = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
    require(
        alternatives.size() == 1
            && alternatives.getFirst().id().equals(ResourceLocation.parse(PANEL)),
        "Expected one noncolliding recipe for pier panels, got " + alternatives);
    var output = alternatives.getFirst().value().assemble(input, level.registryAccess());
    require(output.is(panel.asItem()) && output.getCount() == 4, "Expected four pier panels");
    return output;
  }

  @SuppressWarnings("unchecked")
  private static DataComponentType<Vec3i> vector(String name) {
    var component = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse(MOD + name));
    require(component != null, "Missing Pattern Schematic component " + name);
    return (DataComponentType<Vec3i>) component;
  }

  private void stop(ServerStoppingEvent event) {
    if (event.getServer() == level.getServer()) release();
  }

  private void release() {
    NeoForge.EVENT_BUS.unregister(this);
    NeoForge.EVENT_BUS.unregister(stopListener);
    if (addedTicket) level.setChunkForced(chunk.x, chunk.z, false);
    if (upload == null) return;
    try {
      Files.deleteIfExists(upload.resolve(FILE));
      Files.deleteIfExists(upload);
    } catch (IOException failure) {
      LogUtils.getLogger().warn("Could not clean up disposable pattern upload {}", upload, failure);
    }
  }

  private SchematicannonBlockEntity cannon() {
    if (level.getBlockEntity(cannonPos) instanceof SchematicannonBlockEntity result) return result;
    throw new IllegalStateException("Missing Create Schematicannon at " + cannonPos);
  }

  private Container materials() {
    if (level.getBlockEntity(materialsPos) instanceof Container result) return result;
    throw new IllegalStateException("Missing materials barrel at " + materialsPos);
  }

  private void place(BlockPos pos, Block block) {
    require(
        level.isEmptyBlock(pos) && level.setBlockAndUpdate(pos, block.defaultBlockState()),
        "Cannot place " + block + " at " + pos);
  }

  private static Block block(String id) {
    var result = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    require(result != Blocks.AIR, "Missing registered block " + id);
    return result;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}

package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingInput;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

final class GroundVehicleRecipesRegression {
  private static final String WHEELS = "offroadstepup:";
  private static final String TRACKS = "bits_n_tracks:";
  private static final String WALKER = "let_it_walk:crafting/";
  private static final String KLAXIUM_PLATE = "let_it_walk:klaxium_sheet";
  private static final String KLAXIUM_INGOT = "let_it_walk:klaxium_ingot";

  private GroundVehicleRecipesRegression() {}

  static void verify(ServerLevel level) {
    verifyWheels(level);
    verifyTracks(level);
    verifyWalker(level);
    LogUtils.getLogger()
        .info("Ground vehicle loaded recipes and Dashpanels module regression passed");
  }

  private static void verifyWheels(ServerLevel level) {
    checkCraft(
        level,
        WHEELS + "tiny_tire",
        2,
        items("create:shaft", "create:shaft", "minecraft:dried_kelp"));
    checkCraft(
        level, WHEELS + "compact_wheel_mount", 2, items("offroad:wheel_mount", "simulated:spring"));
    checkCraft(
        level,
        WHEELS + "lateral_wheel_mount",
        1,
        items("create:shaft", WHEELS + "compact_wheel_mount"));
    checkCraft(
        level,
        WHEELS + "centered_wheel_mount",
        1,
        grid(
            Map.of(
                'c', "create:andesite_casing", 'p', "create:iron_sheet", 's', "simulated:spring"),
            " c ",
            "s s",
            " p "));
  }

  private static void verifyTracks(ServerLevel level) {
    checkCraft(
        level,
        "bits_n_bobs:crafting/small_bevel_cogwheel",
        "bits_n_bobs:small_flanged_cogwheel",
        1,
        items("create:cogwheel", "minecraft:iron_nugget"));
    checkCraft(
        level,
        TRACKS + "industrial_belt",
        2,
        grid(
            Map.of('b', "create:belt_connector", 'n', "minecraft:iron_nugget"),
            " b ",
            "nnn",
            " b "));
    checkCraft(
        level,
        TRACKS + "flanged_cogwheel",
        2,
        items("create:cogwheel", "create:cogwheel", TRACKS + "industrial_belt"));
    checkCraft(
        level,
        TRACKS + "suspension_piece",
        1,
        grid(
            Map.of(
                'p',
                "create:sturdy_sheet",
                's',
                "simulated:spring",
                'r',
                "create:shaft",
                'n',
                "create:zinc_nugget"),
            "ps ",
            "sr ",
            "  n"));
    checkCraft(
        level,
        TRACKS + "cog_alignment_lever",
        1,
        grid(
            Map.of(
                'i', "create:iron_sheet", 'b', TRACKS + "industrial_belt", 's', "minecraft:stick"),
            "ii",
            "ib",
            " s"));
    var tread = recipe(level, TRACKS + "tank_tread");
    require(tread instanceof MechanicalCraftingRecipe, "Tank Tread must use mechanical crafting");
    var mechanicallyCrafted = (MechanicalCraftingRecipe) tread;
    var input =
        grid(
            Map.of(
                'b',
                TRACKS + "industrial_belt",
                'i',
                "create:iron_sheet",
                'n',
                "minecraft:iron_nugget"),
            "bib",
            "n n",
            "bib",
            "n n",
            "bib");
    require(!mechanicallyCrafted.matches(input, level), "Tank Tread must reject a normal grid");
    var cells = new ListTag();
    for (int y = 0; y < input.height(); y++) {
      for (int x = 0; x < input.width(); x++) {
        var item = input.getItem(x, y);
        if (item.isEmpty()) continue;
        var cell = new CompoundTag();
        cell.putInt("x", x);
        cell.putInt("y", input.height() - y - 1);
        cell.put("item", item.save(level.registryAccess()));
        cells.add(cell);
      }
    }
    var serialized = new CompoundTag();
    serialized.put("Grid", cells);
    var connectedCraftingGrid =
        RecipeGridHandler.GroupedItems.read(serialized, level.registryAccess());
    connectedCraftingGrid.calcStats();
    require(
        mechanicallyCrafted.matches(MechanicalCraftingInput.of(connectedCraftingGrid), level),
        "Mechanical Tank Tread inputs do not match");
    expectResult(
        RecipeGridHandler.tryToApplyRecipe(level, connectedCraftingGrid), TRACKS + "tank_tread", 6);
  }

  private static void verifyWalker(ServerLevel level) {
    checkKlaxiumRoutes(level);
    checkWalkerPart(
        level,
        "walker_core",
        1,
        grid(
            Map.of(
                's',
                "create:shaft",
                'k',
                KLAXIUM_INGOT,
                'm',
                "let_it_walk:stabilization_module",
                'c',
                "let_it_walk:klaxium_casing"),
            " s ",
            "kmk",
            "kck"));
    checkWalkerPart(
        level,
        "leg_hinge",
        2,
        grid(Map.of('p', KLAXIUM_PLATE, 'a', "let_it_walk:articulation_unit"), "p", "a", "p"));
    checkWalkerPart(
        level,
        "leg_swivel",
        2,
        grid(
            Map.of('p', KLAXIUM_PLATE, 'a', "let_it_walk:articulation_unit", 's', "create:shaft"),
            "p",
            "a",
            "s"));
    checkWalkerPart(
        level, "leg_foot", 1, grid(Map.of('k', KLAXIUM_INGOT, 'p', KLAXIUM_PLATE), " k ", "ppp"));
    checkWalkerPart(
        level,
        "leg_positioner",
        1,
        grid(
            Map.of('p', KLAXIUM_PLATE, 'n', "let_it_walk:klaxium_nugget", 's', "create:shaft"),
            " p",
            "ns",
            "s "));
    checkWalkerPart(
        level,
        "remote_pilot_controller",
        1,
        grid(
            Map.of('l', "create:analog_lever", 't', "create:transmitter", 's', KLAXIUM_PLATE),
            "ltl",
            " s "));
    checkWalkerPart(
        level,
        "control_desk",
        1,
        grid(
            Map.of(
                'i',
                "minecraft:iron_ingot",
                'r',
                "let_it_walk:redstone_plunger",
                'p',
                "minecraft:oak_planks",
                'c',
                "minecraft:copper_ingot",
                'e',
                "minecraft:redstone"),
            "i  ",
            "rpp",
            "cec"));
    checkCraft(
        level,
        "dashpanels:control_panel",
        1,
        grid(
            Map.of(
                'i',
                "minecraft:iron_ingot",
                'p',
                "minecraft:oak_planks",
                'r',
                "minecraft:redstone"),
            "i  ",
            "ipp",
            "iri"));
    checkCraft(
        level,
        "dashpanels:wrench",
        1,
        grid(Map.of('i', "minecraft:iron_ingot", 'h', "minecraft:leather"), "i", "h", "i"));
    var joystick = recipe(level, "dashpanels:joystick");
    require(joystick instanceof StonecutterRecipe, "Dashpanels joystick must use the stonecutter");
    var stonecutting = (StonecutterRecipe) joystick;
    var block = new SingleRecipeInput(stack("minecraft:iron_ingot"));
    require(stonecutting.matches(block, level), "The joystick does not accept an iron ingot");
    expectResult(stonecutting.assemble(block, level.registryAccess()), "dashpanels:joystick", 2);
    var modules = BuiltInRegistries.REGISTRY.get(id("dashpanels:panel_modules"));
    require(
        modules != null && modules.containsKey(id("let_it_walk:remote_pilot_controller")),
        "Let It Walk remote must register as a Dashpanels module on the server");
    checkCord(level);
  }

  private static void checkKlaxiumRoutes(ServerLevel level) {
    var loaded = recipe(level, "let_it_walk:mixing/klaxium_ingot");
    require(loaded instanceof MixingRecipe, "Klaxium ingot route must use the mixer");
    var mixing = (MixingRecipe) loaded;
    var fluids = mixing.getFluidIngredients();
    require(
        fluids.size() == 1
            && fluids.getFirst().amount() == 100
            && fluids.getFirst().test(new FluidStack(Fluids.LAVA, 100)),
        "The loaded klaxium mixer requires 100 mB of lava");
    expectResult(mixing.getResultItem(level.registryAccess()), KLAXIUM_INGOT, 1);
    var articulation = checkAssembly(level, "articulation_unit", KLAXIUM_PLATE);
    require(articulation.getSequence().size() == 3, "Articulation unit has three powered steps");
    var stabilization = checkAssembly(level, "stabilization_module", "create:precision_mechanism");
    require(stabilization.getSequence().size() == 4, "Stabilization module has four powered steps");
  }

  private static SequencedAssemblyRecipe checkAssembly(
      ServerLevel level, String part, String input) {
    var loaded = recipe(level, "let_it_walk:sequenced_assembly/" + part);
    require(loaded instanceof SequencedAssemblyRecipe, "Missing powered assembly for " + part);
    var assembly = (SequencedAssemblyRecipe) loaded;
    require(assembly.getIngredient().test(stack(input)), "Powered assembly rejects " + input);
    expectResult(assembly.getResultItem(level.registryAccess()), "let_it_walk:" + part, 1);
    return assembly;
  }

  private static void checkCord(ServerLevel level) {
    var tailoring = grid(Map.of('l', "minecraft:leather", 's', "minecraft:string"), "ll", "ss");
    checkCraft(
        level,
        "aeroscapes_reimagine:cut_pieces/legendarysurvivaloverhaul/desert_boots",
        "aeroscapes_reimagine:cut_leather",
        1,
        tailoring);
    var cord = grid(Map.of('l', "minecraft:leather", 's', "minecraft:string"), "lls", "ss ");
    checkWalkerPart(level, "cord", 1, cord);
  }

  private static void checkWalkerPart(
      ServerLevel level, String part, int count, CraftingInput input) {
    checkCraft(level, WALKER + part, "let_it_walk:" + part, count, input);
  }

  private static void checkCraft(ServerLevel level, String recipe, int count, CraftingInput input) {
    checkCraft(level, recipe, recipe, count, input);
  }

  private static void checkCraft(
      ServerLevel level, String recipe, String output, int count, CraftingInput input) {
    var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
    require(
        matches.size() == 1 && matches.getFirst().id().equals(id(recipe)),
        "Expected one loaded recipe "
            + recipe
            + ", got "
            + matches.stream().map(match -> match.id().toString()).toList());
    var loaded = matches.getFirst().value();
    expectResult(loaded.assemble(input, level.registryAccess()), output, count);
    require(
        loaded.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty),
        "Unexpected crafting remainder for " + recipe);
  }

  private static void expectResult(ItemStack stack, String output, int count) {
    require(
        ItemStack.isSameItem(stack, stack(output)) && stack.getCount() == count,
        "Expected " + count + " " + output + ", got " + stack);
  }

  private static Recipe<?> recipe(ServerLevel level, String name) {
    return level
        .getRecipeManager()
        .byKey(id(name))
        .orElseThrow(() -> new IllegalStateException("Missing recipe " + name))
        .value();
  }

  private static CraftingInput items(String... ingredients) {
    List<ItemStack> stacks =
        Arrays.stream(ingredients).map(GroundVehicleRecipesRegression::stack).toList();
    return CraftingInput.of(stacks.size(), 1, stacks);
  }

  private static CraftingInput grid(Map<Character, String> ingredients, String... rows) {
    var slots = new ArrayList<ItemStack>();
    for (String row : rows)
      for (char key : row.toCharArray())
        slots.add(key == ' ' ? ItemStack.EMPTY : stack(ingredients.get(key)));
    return CraftingInput.of(rows[0].length(), rows.length, slots);
  }

  private static ItemStack stack(String name) {
    return new ItemStack(
        BuiltInRegistries.ITEM
            .getOptional(id(name))
            .orElseThrow(() -> new IllegalStateException("Missing item " + name)));
  }

  private static ResourceLocation id(String name) {
    return ResourceLocation.parse(name);
  }

  private static void require(boolean condition, String failure) {
    if (!condition) throw new IllegalStateException(failure);
  }
}

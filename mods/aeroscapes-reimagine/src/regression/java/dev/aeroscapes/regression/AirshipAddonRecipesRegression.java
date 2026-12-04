package dev.aeroscapes.regression;

import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

final class AirshipAddonRecipesRegression {
  private static final String LINKAGE = "aeronautics_utility_objects:";

  private AirshipAddonRecipesRegression() {}

  static void verify(ServerLevel level) {
    require(
        recipe(level, "aeroworks:joystick") instanceof MechanicalCraftingRecipe,
        "The modular joystick uses mechanical crafting");
    require(
        recipe(level, "aerocompact:joystick") instanceof ShapedRecipe,
        "The compact joystick uses the workbench");

    ItemStack shaft = stack("create:shaft");
    ItemStack iron = stack("minecraft:iron_block");
    checkCraft(
        level,
        CraftingInput.of(
            3,
            3,
            List.of(
                ItemStack.EMPTY,
                stack("minecraft:lever"),
                ItemStack.EMPTY,
                shaft,
                stack("create:propeller"),
                shaft,
                iron,
                stack("simulated:red_portable_engine"),
                iron)),
        "aerocompact:small_airplane_engine",
        "aerocompact:small_airplane_engine");
    checkCraft(
        level,
        CraftingInput.of(1, 1, List.of(stack("create_connected:copycat_vertical_step"))),
        "create_connected:crafting/palettes/copycat_vertical_step_compat",
        "copycats:copycat_vertical_step");
    checkCraft(
        level,
        CraftingInput.of(1, 1, List.of(stack("copycats:copycat_vertical_step"))),
        "copycats:crafting/copycat_step_from_conversion",
        "create:copycat_step");

    verifyArticulationRecipes(level);

    var generalGlass = washing(level, "create:splashing/stained_glass");
    var generalPanes = washing(level, "create:splashing/stained_glass_pane");
    require(generalGlass.test(stack("minecraft:blue_stained_glass")), "Vanilla glass still washes");
    require(
        generalPanes.test(stack("minecraft:blue_stained_glass_pane")), "Vanilla panes still wash");
    require(generalGlass.test(stack("quark:dirty_glass")), "Other installed glass still washes");
    checkFramedWashing(level, generalGlass, "stained_framed_glass", "framed_glass");
    checkFramedWashing(
        level, generalGlass, "horizontal_stained_framed_glass", "horizontal_framed_glass");
    checkFramedWashing(
        level, generalGlass, "vertical_stained_framed_glass", "vertical_framed_glass");
    checkFramedWashing(level, generalGlass, "stained_tiled_glass", "tiled_glass");
    checkFramedWashing(level, generalPanes, "stained_framed_glass_panes", "framed_glass_pane");
    checkFramedWashing(level, generalPanes, "stained_tiled_glass_panes", "tiled_glass_pane");
  }

  private static void verifyArticulationRecipes(ServerLevel level) {
    checkArticulationRecipe(
        level,
        "absolute_kinematics:hinge",
        Map.of(
            'w', "minecraft:oak_slab", 'g', "create:gearbox", 'i', "create:industrial_iron_block"),
        "w ",
        "gi");
    checkArticulationRecipe(
        level,
        "offroad:borehead_bearing",
        Map.of(
            'w', "minecraft:oak_slab", 'g', "create:gearbox", 'i', "create:industrial_iron_block"),
        "w",
        "g",
        "i");
    checkArticulationRecipe(
        level,
        "absolute_kinematics:ball_joint",
        Map.of(
            'w',
            "minecraft:spruce_slab",
            'b',
            "create:brass_ingot",
            'i',
            "create:industrial_iron_block"),
        "w",
        "b",
        "i");
    checkArticulationRecipe(
        level,
        LINKAGE + "hydraulic_connection_head",
        Map.of(
            'c',
            "create:chute",
            'i',
            "create:iron_sheet",
            'p',
            "create:precision_mechanism",
            'b',
            "create:brass_casing"),
        " c ",
        "ipi",
        " b ");
    checkArticulationRecipe(
        level,
        LINKAGE + "hydraulic_hinge_head",
        Map.of(
            's',
            "create:shaft",
            'i',
            "create:iron_sheet",
            'a',
            "create:andesite_alloy",
            'b',
            "create:brass_casing"),
        " s ",
        "iai",
        " b ");
    checkArticulationRecipe(
        level,
        LINKAGE + "hydraulic_rod",
        Map.of(
            's',
            "create:shaft",
            'b',
            "create:brass_sheet",
            'p',
            "create:fluid_pipe",
            't',
            "create:fluid_tank"),
        " s ",
        "bpb",
        " t ");
    checkArticulationRecipe(
        level,
        LINKAGE + "hydraulic_regulator",
        Map.of(
            'b',
            "create:brass_casing",
            'c',
            "create:chute",
            'e',
            "create:electron_tube",
            'p',
            "create:precision_mechanism",
            'f',
            "create:encased_fan"),
        "bcb",
        "epe",
        "bfb");
  }

  private static void checkArticulationRecipe(
      ServerLevel level, String recipe, Map<Character, String> materials, String... rows) {
    List<ItemStack> slots = new ArrayList<>();
    for (String row : rows) {
      for (char slot : row.toCharArray()) {
        slots.add(slot == ' ' ? ItemStack.EMPTY : stack(materials.get(slot)));
      }
    }
    checkCraft(level, CraftingInput.of(rows[0].length(), rows.length, slots), recipe, recipe);
  }

  private static Ingredient washing(ServerLevel level, String name) {
    return ((ProcessingRecipe<?, ?>) recipe(level, name)).getIngredients().getFirst();
  }

  private static void checkFramedWashing(
      ServerLevel level, Ingredient general, String family, String shape) {
    var tag = TagKey.create(Registries.ITEM, id("createframed:" + family));
    var items = BuiltInRegistries.ITEM.getTag(tag).orElseThrow();
    require(items.size() > 0, "Framed washing input " + family);
    var name = "createframed:washing/" + shape + "_from_dyed_" + shape;
    var framed = (ProcessingRecipe<?, ?>) recipe(level, name);
    var specific = framed.getIngredients().getFirst();
    for (var item : items) {
      var input = new ItemStack(item.value());
      require(
          !general.test(input) && specific.test(input),
          "Only the shape-preserving recipe accepts " + item.getRegisteredName());
    }
    var results = framed.getRollableResults();
    require(
        results.size() == 1
            && ItemStack.isSameItem(results.getFirst().getStack(), stack("create:" + shape)),
        "Framed washing returns clear " + shape);
  }

  private static void checkCraft(
      ServerLevel level, CraftingInput input, String recipe, String output) {
    var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
    require(
        matches.size() == 1 && matches.getFirst().id().equals(id(recipe)),
        "Exactly one workbench recipe applies: " + recipe);
    var result = matches.getFirst().value().assemble(input, level.registryAccess());
    require(
        ItemStack.isSameItem(result, stack(output)) && result.getCount() == 1, "Crafts " + output);
    require(
        matches.getFirst().value().getRemainingItems(input).stream().allMatch(ItemStack::isEmpty),
        "Crafting returns no material for " + output);
  }

  private static Recipe<?> recipe(ServerLevel level, String name) {
    return level.getRecipeManager().byKey(id(name)).orElseThrow().value();
  }

  private static ItemStack stack(String name) {
    var item = BuiltInRegistries.ITEM.getOptional(id(name)).orElseThrow();
    return new ItemStack(item);
  }

  private static ResourceLocation id(String value) {
    return ResourceLocation.parse(value);
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}

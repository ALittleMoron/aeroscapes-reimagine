package dev.aeroscapes.regression;

import com.forsteri.createliquidfuel.core.LiquidFuels;
import com.mrh0.createaddition.blocks.alternator.AlternatorBlockEntity;
import com.mrh0.createaddition.blocks.electric_motor.ElectricMotorBlockEntity;
import com.mrh0.createaddition.blocks.liquid_blaze_burner.LiquidBlazeBurnerBlockEntity;
import com.negodya1.vintageimprovements.VintageImprovements;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.teammoeg.steampowered.content.alternator.DynamoBlockEntity;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Checks the loaded recipe and fuel boundaries before running a moving circuit. */
final class WiredWorkshopDataRegression {
  private static final TagKey<Fluid> IGNITABLE = TagKey.create(Registries.FLUID, id("c:ignites"));

  private WiredWorkshopDataRegression() {}

  static void verify(ServerLevel level, BlockPos burnerPosition) {
    require(!VintageImprovements.useEnergy, "Vintage laser can run by shaft without FE");
    verifyRecipeRoutes(level);
    verifyNetheriteRolling(level);
    verifyFuel(level, burnerPosition);
    require(ElectricMotorBlockEntity.getEnergyConsumptionRate(256) == 480, "Native motor draw");
    require(AlternatorBlockEntity.getEnergyProductionRate(256) == 360, "Native alternator output");
    require(DynamoBlockEntity.IMPACT == 16, "Dynamo stress per RPM");
    require(DynamoBlockEntity.getEnergyProductionRate(256) == 102, "Dynamo output at full speed");
  }

  private static void verifyRecipeRoutes(ServerLevel level) {
    for (String name : List.of("alternator", "electric_motor", "electric_pump")) {
      require(
          recipe(level, "createaddition:mechanical_crafting/" + name)
              instanceof MechanicalCraftingRecipe,
          "Brass workshop mechanical crafting for " + name);
    }
    for (String name : List.of("connector", "copper_spool", "rolling_mill", "servo_motor")) {
      recipe(level, "createaddition:crafting/" + name);
    }
    for (String metal : List.of("steel", "zinc", "netherite", "bronze")) {
      recipe(level, "aeroscapes_reimagine:crafting/" + metal + "_wire");
    }
    var zinc = recipe(level, "vintageimprovements:pressing/zinc_ingot");
    require(
        zinc.getResultItem(level.registryAccess())
            .is(stack("vintageimprovements:zinc_sheet").getItem()),
        "Retain Vintage zinc sheet output");
    assertAbsent(level, "createaddition:pressing/zinc_ingot");
    for (String name : List.of("ochrum", "ochrum_recycling")) {
      var crush = processing(level, "create:crushing/" + name);
      require(crush.getRollableResults().size() == 2, "Preserve native Ochrum yield " + name);
    }
    for (String name :
        List.of("compacting/seed_oil", "compacting/biomass_pellet", "mixing/bioethanol")) {
      assertAbsent(level, "createaddition:" + name);
    }
  }

  private static void verifyNetheriteRolling(ServerLevel level) {
    var rolling = processing(level, "vintageimprovements:rolling/netherite_rod");
    require(
        rolling.getIngredients().getFirst().test(stack("vintageimprovements:netherite_rod")),
        "Rolling accepts one foundry rod");
    var wires = rolling.getResultItem(level.registryAccess());
    require(
        wires.is(stack("vintageimprovements:netherite_wire").getItem()) && wires.getCount() == 1,
        "One rolled netherite wire per rod");
    var casting = recipe(level, "createmetallurgy:casting_in_table/netherite/rod");
    require(
        rolling.getIngredients().getFirst().test(casting.getResultItem(level.registryAccess())),
        "Actual foundry casting yields a rollable rod");
    var melting = processing(level, "createmetallurgy:melting/netherite/wire");
    require(melting.getIngredients().getFirst().test(wires), "Actual foundry melting accepts wire");
    require(melting.getFluidResults().getFirst().getAmount() == 45, "One wire returns 45 mB");
  }

  private static void verifyFuel(ServerLevel level, BlockPos pos) {
    var block = BuiltInRegistries.BLOCK.get(id("createaddition:liquid_blaze_burner"));
    var previousState = level.getBlockState(pos);
    require(previousState.isAir(), "Fuel probe must use its empty fixture block");
    try {
      level.setBlockAndUpdate(
          pos,
          block
              .defaultBlockState()
              .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
      var burner = (LiquidBlazeBurnerBlockEntity) level.getBlockEntity(pos);
      require(burner != null, "Spawned native Crafts & Additions burner");
      var handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
      require(handler != null, "Liquid burner exposes its native tank");
      for (String name :
          List.of(
              "createaddition:seed_oil",
              "createaddition:bioethanol",
              "createdieselgenerators:crude_oil")) {
        var fluid = fluid(name);
        require(!LiquidFuels.isFuel(fluid), "Reject fuel in ordinary burner " + name);
        require(
            burner.find(new FluidStack(fluid, 1000), level).isEmpty(),
            "Reject fuel in straw burner " + name);
      }
      var rates =
          Map.of(
              "createdieselgenerators:plant_oil",
              10,
              "createdieselgenerators:ethanol",
              12,
              "createdieselgenerators:biodiesel",
              20,
              "createdieselgenerators:diesel",
              30,
              "createdieselgenerators:gasoline",
              24,
              "minecraft:lava",
              20);
      for (var entry : rates.entrySet()) {
        var fluid = fluid(entry.getKey());
        require(
            !fluid.defaultFluidState().is(IGNITABLE),
            "Retain ignition behavior for " + entry.getKey());
        var baseline = LiquidFuels.get(fluid);
        require(
            baseline != null
                && !baseline.superHeat()
                && baseline.burnTime() == entry.getValue()
                && baseline.amountConsumedPerTick() == 1,
            "Preserve existing ordinary heating for " + entry.getKey());
        var holder = burner.find(new FluidStack(fluid, 1000), level).orElseThrow();
        require(
            !holder.value().isSuperheated()
                && holder.value().getBurnTime() == 1000 * entry.getValue(),
            "Match straw burner to ordinary heat per bucket " + entry.getKey());
      }
      require(
          handler.fill(new FluidStack(Fluids.LAVA, 100), IFluidHandler.FluidAction.EXECUTE) == 100,
          "Straw burner accepts one lava quantum");
      burner.burningTick();
      require(
          handler.getFluidInTank(0).isEmpty()
              && burner.getRemainingBurnTime() == 2000
              && burner.getHeatLevelFromBlock() == BlazeBurnerBlock.HeatLevel.KINDLED,
          "Pay 100 mB for 2000 ordinary heat ticks");
    } finally {
      level.setBlockAndUpdate(pos, previousState);
    }
  }

  private static ProcessingRecipe<?, ?> processing(ServerLevel level, String name) {
    if (!(recipe(level, name) instanceof ProcessingRecipe<?, ?> recipe)) {
      throw new IllegalStateException("Expected processing recipe " + name);
    }
    return recipe;
  }

  private static Recipe<?> recipe(ServerLevel level, String name) {
    return level
        .getRecipeManager()
        .byKey(id(name))
        .orElseThrow(() -> new IllegalStateException("Missing loaded recipe " + name))
        .value();
  }

  private static void assertAbsent(ServerLevel level, String name) {
    require(level.getRecipeManager().byKey(id(name)).isEmpty(), "Disabled recipe " + name);
  }

  private static Fluid fluid(String name) {
    require(BuiltInRegistries.FLUID.containsKey(id(name)), "Missing fluid " + name);
    return BuiltInRegistries.FLUID.get(id(name));
  }

  private static ItemStack stack(String name) {
    require(BuiltInRegistries.ITEM.containsKey(id(name)), "Missing item " + name);
    return new ItemStack(BuiltInRegistries.ITEM.get(id(name)));
  }

  private static ResourceLocation id(String name) {
    return ResourceLocation.parse(name);
  }

  private static void require(boolean condition, String message) {
    if (!condition) {
      throw new IllegalStateException(message);
    }
  }
}

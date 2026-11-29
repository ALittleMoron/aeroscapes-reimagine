package dev.aeroscapes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.worldgen.RuntimeTemplateRepairs;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "org.betterx.bclib.api.v2.levelgen.structures.StructureNBT", remap = false)
abstract class BetterNetherTemplateRepairMixin {
  @WrapOperation(
      method = "_readStructureFromJar",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lorg/betterx/bclib/api/v2/levelgen/structures/StructureNBT;readStructureFromStream(Ljava/io/InputStream;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;"),
      require = 1,
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // BCLib loads city templates directly from its jars.
  private static StructureTemplate aeroscapes$repairCityTemplate(
      InputStream stream,
      Operation<StructureTemplate> original,
      @Local(argsOnly = true) ResourceLocation id)
      throws IOException {
    if (!RuntimeTemplateRepairs.repairsBetterNetherCity(id)) return original.call(stream);
    var data = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
    RuntimeTemplateRepairs.apply(id, data);
    var template = new StructureTemplate();
    template.load(BuiltInRegistries.BLOCK.asLookup(), data);
    return template;
  }
}

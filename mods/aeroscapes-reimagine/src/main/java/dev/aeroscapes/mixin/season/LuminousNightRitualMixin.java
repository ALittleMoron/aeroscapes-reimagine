package dev.aeroscapes.mixin.season;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.season.SeasonWorldData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(
    targets = "net.mcreator.luminousnether.procedures.RitualofNightbuttonProcedure",
    remap = false)
abstract class LuminousNightRitualMixin {
  @WrapOperation(
      method =
          "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/commands/Commands;performPrefixedCommand(Lnet/minecraft/commands/CommandSourceStack;Ljava/lang/String;)V"),
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$bringOnNight(
      Commands commands, CommandSourceStack source, String command, Operation<Void> original) {
    if ("time set 13000".equals(command)) SeasonWorldData.bringOnNight(source.getServer());
    else original.call(commands, source, command);
  }
}

package dev.aeroscapes.mixin;

import dev.aeroscapes.worldgen.RuntimeTemplateRepairs;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructureTemplate.class)
abstract class TemplateEntityAttachmentMixin {
  @Inject(method = "createEntityIgnoreException", at = @At("HEAD"), require = 1, allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Pos is already transformed on this placement copy.
  private static void aeroscapes$attachRepairedFrame(
      ServerLevelAccessor level,
      CompoundTag entity,
      CallbackInfoReturnable<Optional<Entity>> callback) {
    RuntimeTemplateRepairs.repairPlacedEntityAttachment(entity);
  }
}

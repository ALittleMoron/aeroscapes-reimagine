package dev.aeroscapes.mixin;

import dev.aeroscapes.movement.ParagliderSaveMigration;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class ParagliderPlayerMigrationMixin {
  @Inject(method = "load", at = @At("HEAD"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin runs before attachment and attribute decoding.
  private void aeroscapes$readLegacyReserve(CompoundTag data, CallbackInfo callback) {
    if ((Object) this instanceof ServerPlayer) ParagliderSaveMigration.migratePlayer(data);
  }
}

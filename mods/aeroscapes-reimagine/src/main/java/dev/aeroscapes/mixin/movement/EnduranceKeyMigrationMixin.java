package dev.aeroscapes.mixin.movement;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.aeroscapes.movement.HookControlsMigration;
import net.minecraft.client.Options;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Options.class)
abstract class EnduranceKeyMigrationMixin {
  @ModifyExpressionValue(
      method = "load(Z)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/Options;dataFix(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // NeoForge processes persisted mod key modifiers.
  private CompoundTag aeroscapes$migrateHookBindings(CompoundTag options) {
    String climb = options.getString("key_key.yo_hooks.climb");
    String descend = options.getString("key_key.yo_hooks.climb_down");
    if (HookControlsMigration.shouldMigrate(
        options.getInt(HookControlsMigration.OPTIONS_KEY), climb, descend, true)) {
      climb = "key.keyboard.left.shift";
      descend = "key.keyboard.left.control";
    }
    copyIfUnspecified(options, "reel_in", climb);
    copyIfUnspecified(options, "reel_out", descend);
    copyIfUnspecified(options, "hook_jump", options.getString("key_key.yo_hooks.jump"));
    copyIfUnspecified(
        options, "prevent_item_use", options.getString("key_key.yo_hooks.prevent_use"));
    return options;
  }

  private static void copyIfUnspecified(CompoundTag options, String name, String binding) {
    String key = "key_key.endurance." + name;
    if (!binding.isEmpty() && !options.contains(key)) options.putString(key, binding);
  }
}

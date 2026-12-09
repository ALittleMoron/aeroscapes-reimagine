package dev.aeroscapes.mixin.reforge.endurance;

import dev.aeroscapes.movement.EnduranceHookReforge;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "io.github.alittlemorecraft.endurance.hook.Hooks$Deployment", remap = false)
abstract class EnduranceHookDeploymentMixin implements EnduranceHookReforge.Deployment {
  @Shadow @Final private ItemStack stack;
  @Shadow private List<Vec3> travelPoints;
  @Shadow private double length;
  @Unique private boolean aeroscapes$usedCatch;

  @Override
  public ItemStack aeroscapes$stack() {
    return stack;
  }

  @Override
  public List<Vec3> aeroscapes$travelPoints() {
    return travelPoints;
  }

  @Override
  public double aeroscapes$length() {
    return length;
  }

  @Override
  public boolean aeroscapes$takeFirstCatch() {
    if (aeroscapes$usedCatch) return false;
    aeroscapes$usedCatch = true;
    return true;
  }
}

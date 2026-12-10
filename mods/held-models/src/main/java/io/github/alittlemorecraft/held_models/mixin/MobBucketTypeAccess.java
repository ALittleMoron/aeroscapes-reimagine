package io.github.alittlemorecraft.held_models.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.MobBucketItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MobBucketItem.class)
public interface MobBucketTypeAccess {
  @Accessor("type")
  EntityType<?> aeroscapes$bucketEntityType();
}

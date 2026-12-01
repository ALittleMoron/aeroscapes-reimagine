package dev.aeroscapes.mixin.quests;

import com.ladderstar.adq.CargoAssembler;
import com.ladderstar.adq.QuestModel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.aeroscapes.quests.freight.FreightCargoLifecycle;
import dev.aeroscapes.quests.freight.IslandFreightRoutes;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CargoAssembler.class, remap = false)
public abstract class FreightCargoAssemblerMixin {
  @ModifyVariable(method = "removeCargo", at = @At("HEAD"), argsOnly = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into removeCargo.
  private static ServerLevel aeroscapes$cargoLevel(ServerLevel level) {
    return level.getServer().overworld();
  }

  // Sable moves the placed template into a physics plot. The pickup pad has no owned cargo to
  // erase.
  @Inject(
      method = "removeCargo",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerLevel;getServer()Lnet/minecraft/server/MinecraftServer;"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into removeCargo.
  private static void aeroscapes$preservePickup(
      ServerLevel level, QuestModel quest, CallbackInfo callback) {
    callback.cancel();
  }

  @WrapOperation(
      method = "spawnAndAssembleCargo",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/ladderstar/adq/CargoAssembler;findClearSpawningSpot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;III)Lnet/minecraft/core/BlockPos;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into spawnAndAssembleCargo.
  private static BlockPos aeroscapes$verifiedPad(
      ServerLevel level,
      BlockPos pad,
      BlockPos player,
      int width,
      int height,
      int depth,
      Operation<BlockPos> original) {
    return FreightCargoLifecycle.hasClearSpawnVolume(level, pad, width, height, depth)
            && IslandFreightRoutes.clearPad(level, level.getChunkAt(pad), pad, width, height, depth)
        ? pad
        : null;
  }

  @WrapOperation(
      method = "spawnAndAssembleCargo",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeInWorld(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into spawnAndAssembleCargo.
  private static boolean aeroscapes$trackPlacement(
      StructureTemplate template,
      ServerLevelAccessor level,
      BlockPos origin,
      BlockPos pivot,
      StructurePlaceSettings settings,
      RandomSource random,
      int flags,
      Operation<Boolean> original,
      @Share("freightPlacement") LocalRef<BoundingBox> placement) {
    var size = template.getSize();
    placement.set(
        BoundingBox.fromCorners(
            origin, origin.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1)));
    if (!original.call(
        template, level, origin, pivot, settings.setIgnoreEntities(true), random, flags))
      throw new IllegalStateException("Freight template could not be placed");
    return true;
  }

  @Inject(method = "spawnAndAssembleCargo", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into spawnAndAssembleCargo.
  private static void aeroscapes$finishCargoSpawn(
      ServerPlayer player,
      QuestModel quest,
      CallbackInfoReturnable<Boolean> callback,
      @Share("freightPlacement") LocalRef<BoundingBox> placement) {
    var box = placement.get();
    if (box == null) return;
    var level = player.serverLevel();
    if (callback.getReturnValueZ()) {
      var container = ServerSubLevelContainer.getContainer(level);
      if (container.getSubLevel(quest.getCargoEntityId()) instanceof ServerSubLevel body) {
        body.updateBoundingBox();
        body.forceUpdateGlobalBounds();
        FreightCargoLifecycle.identifyRoot(
            body, quest, box.getXSpan(), box.getYSpan(), box.getZSpan());
      }
      return;
    }
    for (var position :
        BlockPos.betweenClosed(
            box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
      if (!level.isEmptyBlock(position))
        level.setBlockAndUpdate(position, Blocks.AIR.defaultBlockState());
    }
    quest.setOriginalBlockCount(0);
  }

  @WrapOperation(
      method = "removeRopesAttachedToSublevels",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Ldev/simulated_team/simulated/content/blocks/rope/strand/server/ServerLevelRopeManager;removeStrand(Ljava/util/UUID;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin replaces the provider's map-only removal.
  private static void aeroscapes$detachRecalledCargo(
      ServerLevelRopeManager manager,
      UUID id,
      Operation<Void> original,
      @Local(index = 3) ServerLevel level) {
    var strand = manager.getStrand(id);
    if (strand == null) {
      original.call(manager, id);
      return;
    }
    var start = aeroscapes$loadedEndpoint(level, strand.getAttachment(RopeAttachmentPoint.START));
    if (start != null) {
      var owner = start.getBehaviour(RopeStrandHolderBehavior.TYPE);
      if (owner != null && owner.getOwnedStrand() == strand && owner.ownsRope()) {
        owner.destroyRope(null, null, false);
        if (manager.getStrand(id) != strand) return;
      }
    }
    // A non-owner endpoint can remain loaded independently when its rope owner is absent.
    for (var attachment : strand.getAttachments()) {
      var endpoint = aeroscapes$loadedEndpoint(level, attachment);
      if (endpoint == null) continue;
      var behavior = endpoint.getBehaviour(RopeStrandHolderBehavior.TYPE);
      if (behavior != null && behavior.getAttachedStrand() == strand) {
        behavior.detachRope();
        endpoint.notifyUpdate();
      }
    }
    var container = ServerSubLevelContainer.getContainer(level);
    if (container != null) container.physicsSystem().removeObject(strand);
    original.call(manager, id);
  }

  @Unique
  private static @Nullable SmartBlockEntity aeroscapes$loadedEndpoint(
      ServerLevel level, @Nullable RopeAttachment attachment) {
    if (attachment == null) return null;
    var position = attachment.blockAttachment();
    var subLevel = attachment.subLevelID();
    if (subLevel == null) {
      var chunk = new ChunkPos(position);
      if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null) return null;
    } else {
      var container = ServerSubLevelContainer.getContainer(level);
      if (container == null || container.getSubLevel(subLevel) == null) return null;
    }
    return level.getBlockEntity(position) instanceof SmartBlockEntity endpoint ? endpoint : null;
  }

  @Inject(method = "isDescendantOf", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // The provider queries Sable's transient lineage.
  private static void aeroscapes$ownedFragment(
      ServerSubLevel body, UUID root, ServerLevel level, CallbackInfoReturnable<Boolean> callback) {
    if (FreightCargoLifecycle.isFragmentOf(body, root)) callback.setReturnValue(true);
  }

  @Inject(method = "dropPlayerPlacedBlocks", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // A split plot does not retain the root's coordinate system.
  private static void aeroscapes$fragmentDoesNotYieldSalvage(
      ServerLevel level, ServerSubLevel body, QuestModel quest, CallbackInfo callback) {
    if (FreightCargoLifecycle.isFragmentOf(body, quest.getCargoEntityId())) callback.cancel();
  }
}

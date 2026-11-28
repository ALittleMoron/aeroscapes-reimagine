package dev.aeroscapes.mixin.season;

import java.util.Map;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = AttachmentHolder.class, remap = false)
public interface ChunkAttachmentsAccessor {
  @Accessor("attachments")
  Map<AttachmentType<?>, Object> aeroscapes$getAttachments();

  @Accessor("attachments")
  void aeroscapes$setAttachments(Map<AttachmentType<?>, Object> attachments);
}

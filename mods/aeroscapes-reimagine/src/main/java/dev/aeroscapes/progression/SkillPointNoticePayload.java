package dev.aeroscapes.progression;

import dev.aeroscapes.progression.client.SkillPointNoticeHud;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public record SkillPointNoticePayload(String skill, long level, int amount)
    implements CustomPacketPayload {
  public static final Type<SkillPointNoticePayload> TYPE =
      new Type<>(
          ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "skill_point_notice"));
  private static final StreamCodec<RegistryFriendlyByteBuf, SkillPointNoticePayload> CODEC =
      StreamCodec.composite(
          ByteBufCodecs.stringUtf8(32),
          SkillPointNoticePayload::skill,
          ByteBufCodecs.VAR_LONG,
          SkillPointNoticePayload::level,
          ByteBufCodecs.VAR_INT,
          SkillPointNoticePayload::amount,
          SkillPointNoticePayload::new);

  @SubscribeEvent
  public static void register(RegisterPayloadHandlersEvent event) {
    event
        .registrar("1")
        .playToClient(TYPE, CODEC, (notice, context) -> SkillPointNoticeHud.accept(notice));
  }

  @Override
  public Type<SkillPointNoticePayload> type() {
    return TYPE;
  }
}

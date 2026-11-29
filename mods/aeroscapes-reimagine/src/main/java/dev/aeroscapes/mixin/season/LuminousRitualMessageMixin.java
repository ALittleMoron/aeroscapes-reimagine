package dev.aeroscapes.mixin.season;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(
    targets = {
      "net.mcreator.luminousnether.procedures.RitualOfMendingButtonProcedure",
      "net.mcreator.luminousnether.procedures.RitualOfPerceptionButtonProcedure",
      "net.mcreator.luminousnether.procedures.RitualTomeRightclickedOnBlockProcedure",
      "net.mcreator.luminousnether.procedures.RitualofChanceButtonProcedure",
      "net.mcreator.luminousnether.procedures.RitualofCleansingbuttonProcedure",
      "net.mcreator.luminousnether.procedures.RitualofHealthButtonProcedure",
      "net.mcreator.luminousnether.procedures.RitualofLuckButtonProcedure",
      "net.mcreator.luminousnether.procedures.RitualofNightbuttonProcedure",
      "net.mcreator.luminousnether.procedures.RitualofSanctuaryButtonProcedure",
      "net.mcreator.luminousnether.procedures.RitualofSaturationbuttonProcedure",
      "net.mcreator.luminousnether.procedures.RitualofXpbuttonProcedure",
    },
    remap = false)
abstract class LuminousRitualMessageMixin {
  @Redirect(
      method = "execute",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // The native casting procedures invoke this handler.
  private static MutableComponent aeroscapes$localizeRitualFeedback(String source) {
    String feedback =
        switch (source) {
          case "§bIt's §byour §blucky §bday..." -> "chance_success";
          case "§cLuck §cisn't §con §cyour§c side..." -> "chance_failure";
          case "§cYour §cailments §cbegin §cto §cfade..." -> "cleansing_success";
          case "§7You §7do §7not §7need §7to §7be §7cleansed" -> "cleansing_failure";
          case "§cYour §cheart §cstarts §cto §cbeat §cfaster..." -> "health_success";
          case "§7You §7cannot §7be §7healed" -> "health_failure";
          case "§2You're §2feeling §2lucky..." -> "luck";
          case "§eThe §ecracks §ein §eyour §earmor §eand §etools §ebegin §eto §emend..." ->
              "mending";
          case "§eThe §emoon §erises..." -> "night_success";
          case "§7The §7moon §7is §7already §7out" -> "night_already";
          case "§7There §7is §7no §7moon §7in §7this §7dimension" -> "night_unavailable";
          case "§9You §9feel §9a §9sixth §9sense §9for §9danger.." -> "perception";
          case "§3It's §3time §3to §3go §3home..." -> "sanctuary_success";
          case "§7You §7do §7not §7have §7a §7home §7set!" -> "sanctuary_failure";
          case "§6You §6feel §6well §6fed..." -> "saturation";
          case "§aYour §afeel §amore §aexperienced.." -> "experience";
          case "§bThe §britual §btable §bshakes..." -> "tome";
          default -> null;
        };
    return feedback == null
        ? Component.literal(source)
        : Component.translatableWithFallback(
            "aeroscapes_reimagine.luminous.feedback." + feedback, source);
  }
}

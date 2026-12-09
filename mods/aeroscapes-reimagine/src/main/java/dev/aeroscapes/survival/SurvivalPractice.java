package dev.aeroscapes.survival;

import dev.aeroscapes.progression.PracticeActions;
import dev.aeroscapes.progression.SurvivalProgression;
import io.github.alittlemorecraft.endurance.compat.ShipTravel;
import io.github.alittlemorecraft.endurance.hook.Hooks;
import javax.annotation.Nullable;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class SurvivalPractice {
  private static final String CARRY = "aeroscapes_reimagine_survival_fractional_xp";
  private static final int UNITS_PER_XP = 1_000;
  private static final int DAMAGE_XP = 8;
  private static final int HEAL_XP = 5;
  private static final int HUNGER_XP = 10;
  private static final int HOOK_TICK_UNITS = UNITS_PER_XP / 10;
  private static final int SPRINT_CENTIMETER_UNITS = 1;
  private static final int JUMP_UNITS = UNITS_PER_XP / 5;

  private SurvivalPractice() {}

  public static void register() {
    NeoForge.EVENT_BUS.addListener(SurvivalPractice::beforeTick);
    NeoForge.EVENT_BUS.addListener(SurvivalPractice::tick);
    NeoForge.EVENT_BUS.addListener(SurvivalPractice::clonePlayer);
  }

  public static void damage(ServerPlayer player, float received) {
    credit(player, Math.round(received * DAMAGE_XP * UNITS_PER_XP));
  }

  public static void healing(ServerPlayer player, float restored) {
    credit(player, Math.round(restored * HEAL_XP * UNITS_PER_XP));
  }

  public static void hunger(ServerPlayer player, int restored) {
    credit(player, restored * HUNGER_XP * UNITS_PER_XP);
  }

  public static void movement(ServerPlayer player, Stat<?> stat, int amount) {
    if (amount <= 0 || stat.getType() != Stats.CUSTOM || player.getAbilities().flying) return;
    long units = 0;
    if (Stats.SPRINT_ONE_CM.equals(stat.getValue())) {
      units = (long) amount * SPRINT_CENTIMETER_UNITS;
    } else if (Stats.JUMP.equals(stat.getValue())) {
      units = (long) amount * JUMP_UNITS;
    }
    if (units > 0) credit(player, units);
  }

  private static void beforeTick(PlayerTickEvent.Pre event) {
    if (event.getEntity() instanceof ServerPlayer player && player.isAlive()) {
      SurvivalTalents.refreshStamina(player);
    }
  }

  private static void tick(PlayerTickEvent.Post event) {
    if (!(event.getEntity() instanceof ServerPlayer player)) return;
    SurvivalTalents.refreshHealth(player);
    if (player.isAlive()
        && Hooks.loadBearing(player)
        && !ShipTravel.onZipline(player)
        && !ShipTravel.onHandle(player)
        && !ShipTravel.onConveyor(player)) {
      credit(player, HOOK_TICK_UNITS);
    }
  }

  private static void credit(ServerPlayer player, long units) {
    if (units <= 0 || !PracticeActions.personal(player)) return;
    var data = player.getPersistentData();
    long total = units + data.getInt(CARRY);
    data.putInt(CARRY, (int) (total % UNITS_PER_XP));
    if (total >= UNITS_PER_XP) {
      SurvivalProgression.awardPractice(player, total / UNITS_PER_XP);
    }
  }

  private static void clonePlayer(PlayerEvent.Clone event) {
    var previous = event.getOriginal().getPersistentData();
    if (previous.contains(CARRY, Tag.TAG_INT)) {
      event.getEntity().getPersistentData().putInt(CARRY, previous.getInt(CARRY));
    }
  }

  public interface FoodOwner {
    void aeroscapes$survivalFoodOwner(@Nullable ServerPlayer player);
  }
}

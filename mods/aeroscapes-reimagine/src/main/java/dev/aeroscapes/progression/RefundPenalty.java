package dev.aeroscapes.progression;

import dev.aeroscapes.races.RaceIdentity;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.puffish.skillsmod.SkillsMod;

/** Keeps the practice-earned source intact and applies a separate, recoverable deduction. */
public final class RefundPenalty {
  private static final String DATA = "aeroscapes_reimagine_talent_refunds";
  static final ResourceLocation SOURCE =
      ResourceLocation.parse("aeroscapes_reimagine:redistribution");
  private static final int PRACTICE_PER_POINT = 3000;

  private RefundPenalty() {}

  static int tenths(ServerPlayer player, String pool) {
    return player.getPersistentData().getCompound(DATA).getCompound(pool).getInt("tenths");
  }

  static int untilNext(ServerPlayer player, String pool) {
    int remaining =
        player.getPersistentData().getCompound(DATA).getCompound(pool).getInt("practice_due");
    return remaining > 0 ? 1 + (remaining - 1) % PRACTICE_PER_POINT : 0;
  }

  static int due(ServerPlayer player, String pool) {
    return player.getPersistentData().getCompound(DATA).getCompound(pool).getInt("practice_due");
  }

  static int addLoss(int due, int loss) {
    return Math.clamp((long) due + (long) loss * PRACTICE_PER_POINT, 0, Integer.MAX_VALUE);
  }

  static int pointsDue(int due) {
    return Math.ceilDiv(due, PRACTICE_PER_POINT);
  }

  @Nullable
  static CompoundTag snapshot(ServerPlayer player) {
    var data = player.getPersistentData();
    return data.contains(DATA, Tag.TAG_COMPOUND) ? data.getCompound(DATA).copy() : null;
  }

  static void restore(ServerPlayer player, @Nullable CompoundTag snapshot) {
    if (snapshot == null) player.getPersistentData().remove(DATA);
    else player.getPersistentData().put(DATA, snapshot);
  }

  static void apply(ServerPlayer player, List<TalentRefunds.PoolQuote> quotes) {
    var data = player.getPersistentData().getCompound(DATA).copy();
    for (var quote : quotes) {
      if (quote.paid() == 0) continue;
      var pool = data.getCompound(quote.pool());
      pool.putInt("tenths", quote.remainder());
      pool.putInt("practice_due", quote.nextDue());
      data.put(quote.pool(), pool);
    }
    if (!data.isEmpty()) player.getPersistentData().put(DATA, data);
  }

  public static void practice(ServerPlayer player, String skill, long earned) {
    if (earned <= 0 || !player.getPersistentData().contains(DATA, Tag.TAG_COMPOUND)) return;
    String pool;
    if ("magic".equals(skill)) pool = "magic";
    else if (ProgressionBridge.WARRIOR_PRACTICE.equals(skill)
        || ProgressionBridge.RANGER_PRACTICE.equals(skill)) pool = skill;
    else if (SurvivalProgression.SKILL.equals(skill)) {
      if (SurvivalProgression.awardingDiscovery(player)) return;
      pool = skill;
    } else if (ProfessionDiscipline.bySkill(skill).isPresent()) pool = skill;
    else return;
    CompoundTag state = player.getPersistentData().getCompound(DATA).getCompound(pool);
    int due = state.getInt("practice_due");
    if (due > 0) {
      int remaining = (int) Math.max(0L, due - earned);
      state.putInt("practice_due", remaining);
      if (pointsDue(remaining) < pointsDue(due)) setDeduction(player, pool, remaining);
    }
  }

  static void sync(ServerPlayer player, String pool) {
    int due = player.getPersistentData().getCompound(DATA).getCompound(pool).getInt("practice_due");
    setDeduction(player, pool, due);
  }

  static void splitProfessionDebt(ServerPlayer player, Map<String, Long> levels) {
    var data = player.getPersistentData().getCompound(DATA);
    if (!data.contains("profession", Tag.TAG_COMPOUND)) return;
    var starter = RaceIdentity.profession(player);
    // The old balance did not record which trade incurred the refund. Charge it to one tree.
    String selected =
        starter != null
            ? starter.practiceSkill()
            : Arrays.stream(ProfessionDiscipline.values())
                .max(Comparator.comparingLong(tree -> levels.getOrDefault(tree.skill(), 0L)))
                .orElseThrow()
                .skill();
    var previous = data.getCompound("profession");
    var next = data.getCompound(selected);
    int tenths = previous.getInt("tenths") + next.getInt("tenths");
    int practice = previous.getInt("practice_due") + next.getInt("practice_due");
    next.putInt("tenths", tenths % 10);
    next.putInt("practice_due", practice + tenths / 10 * PRACTICE_PER_POINT);
    data.put(selected, next);
    data.remove("profession");
  }

  private static void setDeduction(ServerPlayer player, String pool, int due) {
    var category = ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", pool);
    int points = -pointsDue(due);
    var provider = SkillsMod.getInstance();
    if (provider.getPoints(player, category, SOURCE).orElse(0) != points)
      provider.setPoints(player, category, SOURCE, points, true);
  }

  static void clonePlayer(PlayerEvent.Clone event) {
    var original = event.getOriginal().getPersistentData();
    if (original.contains(DATA, Tag.TAG_COMPOUND))
      event.getEntity().getPersistentData().put(DATA, original.getCompound(DATA).copy());
  }
}

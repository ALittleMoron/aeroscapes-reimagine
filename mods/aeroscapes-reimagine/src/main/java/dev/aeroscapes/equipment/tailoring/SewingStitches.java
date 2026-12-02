package dev.aeroscapes.equipment.tailoring;

import net.minecraft.util.RandomSource;

/** Five visible groups of five stitches, including the group the tailor is sewing. */
public final class SewingStitches {
  public static final int GROUP_SIZE = 5;
  public static final int VISIBLE_GROUPS = 5;
  private static final int VISIBLE_STITCHES = GROUP_SIZE * VISIBLE_GROUPS;
  private static final int BITS_PER_GROUP = GROUP_SIZE * 2;

  private final RandomSource random;
  private long directions;
  private int entered;
  private int completed;

  public SewingStitches(long seed) {
    random = RandomSource.create(seed);
    for (int index = 0; index < VISIBLE_STITCHES; index++) {
      directions |= (long) random.nextInt(4) << (2 * index);
    }
  }

  public boolean enter(int direction) {
    if (direction != directionAt(directions, entered)) {
      entered = 0;
      return false;
    }
    entered++;
    if (entered == GROUP_SIZE) {
      directions >>>= BITS_PER_GROUP;
      for (int index = VISIBLE_STITCHES - GROUP_SIZE; index < VISIBLE_STITCHES; index++) {
        directions |= (long) random.nextInt(4) << (2 * index);
      }
      entered = 0;
      completed++;
    }
    return true;
  }

  public long directions() {
    return directions;
  }

  public int entered() {
    return entered;
  }

  public int completed() {
    return completed;
  }

  public static int directionAt(long directions, int index) {
    return (int) (directions >>> (2 * index)) & 3;
  }
}

package io.github.alittlemorecraft.held_models;

import punchy.client.renderer.layer.ArmToolTuning;

public final class PunchyBucketGrip {
  private PunchyBucketGrip() {}

  public static ArmToolTuning.Profile armProfile(ArmToolTuning.Profile nativeProfile) {
    return new ArmToolTuning.Profile(
        nativeProfile.scale,
        nativeProfile.offX,
        nativeProfile.offY - .52F,
        nativeProfile.offZ,
        nativeProfile.rotX,
        nativeProfile.rotY,
        nativeProfile.rotZ);
  }
}

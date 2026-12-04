package dev.aeroscapes.simulatedadditionslocator;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipInputStream;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;

public final class SimulatedAdditionsLocator implements IModFileCandidateLocator {
  private static final String FILE_NAME = "create_simulated_additions-0.2.3-neoforge-1.21.1.jar";
  private static final int FILE_SIZE = 696072;
  private static final String SHA_512 =
      "b67e62a4e6e5e090e4aa668195a9d7feb3f16f72ebd1199e47dbcd52929de58a2456"
          + "b2ab779c7f23f220f6858f92611995e6a0ea0a29995665ea98cf01209bc7";
  private static final String MIXIN_CONFIG = "create_simulated_additions.mixins.json";
  private static final String GUI_MIXINS =
      """
                "CreativeModeInventoryScreenBannerMixin",
                "AbstractContainerScreenAccessorMixin",
            """;
  private static final String EMPTY_CLIENT_LIST = "\"client\": []";
  private static final String CLIENT_LIST =
      """
            "client": [
                "CreativeModeInventoryScreenBannerMixin",
                "AbstractContainerScreenAccessorMixin"
              ]""";

  @Override
  public int getPriority() {
    // Claim the provider before normal discovery reads the original mixin config.
    return DEFAULT_PRIORITY + 1;
  }

  @Override
  public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
    Path original = FMLPaths.MODSDIR.get().resolve(FILE_NAME);
    if (Files.notExists(original)) {
      return;
    }

    try {
      String config = readClientScopedConfig(original);
      Path overlay = Files.createTempDirectory("aeroscapes-simulated-additions-");
      Path replacement = overlay.resolve(MIXIN_CONFIG);
      // SecureJarHandler may read lazy resources for the life of the launch.
      overlay.toFile().deleteOnExit();
      replacement.toFile().deleteOnExit();
      Files.writeString(replacement, config, StandardCharsets.UTF_8);

      var loaded =
          pipeline.addPath(
              List.of(original, overlay),
              ModFileDiscoveryAttributes.DEFAULT,
              IncompatibleFileReporting.ERROR);
      if (loaded.isEmpty()) {
        throw new IOException("NeoForge did not register the verified JAR and mixin overlay");
      }
    } catch (IOException | NoSuchAlgorithmException error) {
      context.addLocated(original);
      pipeline.addIssue(
          ModLoadingIssue.error("fml.modloadingissue.brokenfile")
              .withAffectedPath(original)
              .withCause(error));
    }
  }

  private static String readClientScopedConfig(Path original)
      throws IOException, NoSuchAlgorithmException {
    if (Files.size(original) != FILE_SIZE) {
      throw new IOException("Unexpected file size for Create Simulated Additions 0.2.3");
    }
    byte[] bytes = Files.readAllBytes(original);
    String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(bytes));
    if (!SHA_512.equals(hash)) {
      throw new IOException("Unexpected SHA-512 for Create Simulated Additions 0.2.3");
    }

    try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
      for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
        if (MIXIN_CONFIG.equals(entry.getName())) {
          String config = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
          if (!config.contains(GUI_MIXINS) || !config.contains(EMPTY_CLIENT_LIST)) {
            throw new IOException("Unexpected mixin configuration in the pinned JAR");
          }
          return config.replace(GUI_MIXINS, "").replace(EMPTY_CLIENT_LIST, CLIENT_LIST);
        }
      }
    }
    throw new IOException("Missing " + MIXIN_CONFIG + " in the pinned JAR");
  }
}

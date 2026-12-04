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

  private static final String STRUTS_MIXIN_CONFIG = "struts.mixins.json";
  private static final String STRUTS_HASH =
      "f7c9c3b66c926c163a8c747d3b50c45589f1796711bc9de0e3bb3f024cb18a552e9b7df6e6"
          + "67b813d12aba50377a39a1cd80a493925f164deb89c8a9dc709f49";
  private static final String JARJAR_METADATA = "META-INF/jarjar/metadata.json";
  private static final String LEGACY_FANCY_TAB_ENTRY =
      """
      ,
          {
            "identifier": {
              "group": "maven.modrinth",
              "artifact": "fancytabsections"
            },
            "version": {
              "range": "[6.0-NEOFORGE-1.21.1,)",
              "artifactVersion": "6.0-NEOFORGE-1.21.1"
            },
            "path": "META-INF/jarjar/fancytabsections-6.0-NEOFORGE-1.21.1.jar",
            "isObfuscated": false
          }""";
  private static final List<ResourceOverlay> OVERLAYS =
      List.of(
          new ResourceOverlay(
              FILE_NAME,
              FILE_SIZE,
              SHA_512,
              MIXIN_CONFIG,
              List.of(
                  new ConfigEdit(GUI_MIXINS, ""), new ConfigEdit(EMPTY_CLIENT_LIST, CLIENT_LIST))),
          new ResourceOverlay(
              "struts-1.3.1.jar",
              216678,
              STRUTS_HASH,
              STRUTS_MIXIN_CONFIG,
              List.of(
                  new ConfigEdit("    \"StrutRenderSystemAccessor\",\n", ""),
                  new ConfigEdit(
                      "  \"injectors\": {",
                      "  \"client\": [\"StrutRenderSystemAccessor\"],\n  \"injectors\": {"))),
          new ResourceOverlay(
              "dashpanels-2.1+neoforge1.21.1.jar",
              891155,
              "aecba4c55d94852919a2afb8aa717001900df8a5bac395ad5858545b4bdf95a8f37fd6e"
                  + "e99254746e65f0999fb30aaa2029fab13ca1efb82a0da9dccc718cd98",
              JARJAR_METADATA,
              List.of(new ConfigEdit(LEGACY_FANCY_TAB_ENTRY, ""))));

  @Override
  public int getPriority() {
    // Apply the verified resource overlay before NeoForge discovers the provider.
    return DEFAULT_PRIORITY + 1;
  }

  @Override
  public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
    for (ResourceOverlay overlay : OVERLAYS) {
      applyOverlay(context, pipeline, overlay);
    }
  }

  private static void applyOverlay(
      ILaunchContext context, IDiscoveryPipeline pipeline, ResourceOverlay selected) {
    Path original = FMLPaths.MODSDIR.get().resolve(selected.fileName());
    if (Files.notExists(original)) {
      return;
    }

    try {
      String config = readPatchedResource(original, selected);
      Path overlay = Files.createTempDirectory("aeroscapes-provider-overlay-");
      Path replacement = overlay.resolve(selected.resource());
      // SecureJarHandler may read lazy resources for the life of the launch.
      overlay.toFile().deleteOnExit();
      Path parent = overlay;
      for (Path name : overlay.relativize(replacement.getParent())) {
        if (name.toString().isEmpty()) continue;
        parent = Files.createDirectory(parent.resolve(name));
        parent.toFile().deleteOnExit();
      }
      replacement.toFile().deleteOnExit();
      Files.writeString(replacement, config, StandardCharsets.UTF_8);

      var loaded =
          pipeline.addPath(
              List.of(original, overlay),
              ModFileDiscoveryAttributes.DEFAULT,
              IncompatibleFileReporting.ERROR);
      if (loaded.isEmpty()) {
        throw new IOException("NeoForge did not register the verified JAR and resource overlay");
      }
    } catch (IOException | NoSuchAlgorithmException error) {
      context.addLocated(original);
      pipeline.addIssue(
          ModLoadingIssue.error("fml.modloadingissue.brokenfile")
              .withAffectedPath(original)
              .withCause(error));
    }
  }

  private static String readPatchedResource(Path original, ResourceOverlay selected)
      throws IOException, NoSuchAlgorithmException {
    if (Files.size(original) != selected.fileSize()) {
      throw new IOException("Unexpected file size for " + selected.fileName());
    }
    byte[] bytes = Files.readAllBytes(original);
    String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(bytes));
    if (!selected.sha512().equals(hash)) {
      throw new IOException("Unexpected SHA-512 for " + selected.fileName());
    }

    try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
      for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
        if (selected.resource().equals(entry.getName())) {
          String config =
              new String(zip.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
          for (ConfigEdit edit : selected.edits()) {
            int index = config.indexOf(edit.from());
            if (index == -1 || index != config.lastIndexOf(edit.from())) {
              throw new IOException("Unexpected resource contents in " + selected.fileName());
            }
            config = config.replace(edit.from(), edit.to());
          }
          return config;
        }
      }
    }
    throw new IOException("Missing " + selected.resource() + " in " + selected.fileName());
  }

  private record ConfigEdit(String from, String to) {}

  private record ResourceOverlay(
      String fileName, int fileSize, String sha512, String resource, List<ConfigEdit> edits) {}
}

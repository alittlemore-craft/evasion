package io.github.alittlemorecraft.smoke_screens;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ModMismatchEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Read the original IDs without adding duplicate entries to registries or command suggestions. */
public final class LegacyIds {
  private static final String NAMESPACE = "smoke_screens";
  static final String ARROW = "aeroscapes_reimagine:smoke_arrow";
  static final String LOAD = NAMESPACE + ":load";

  private LegacyIds() {}

  static ResourceLocation oldId(String path) {
    return ResourceLocation.fromNamespaceAndPath(NAMESPACE, path);
  }

  static void resolveRename(ModMismatchEvent event) {
    var change = event.getVersionDifference(NAMESPACE);
    if (change.isPresent() && change.get().isMissing()) event.markResolved(NAMESPACE);
  }

  static void register(IEventBus bus, DeferredRegister<?>... registries) {
    for (var registry : registries) {
      for (var entry : registry.getEntries()) {
        var id = entry.getId();
        registry.addAlias(oldId(id.getPath()), id);
      }
      registry.register(bus);
    }
  }

  // Recipe books and advancement files store plain strings and bypass NeoForge aliases.
  public static String recipe(String id) {
    if (id.equals(ARROW)) return SmokeScreensMod.ID + ":smoke_arrow";
    return id.startsWith(NAMESPACE + ":")
        ? SmokeScreensMod.ID + id.substring(NAMESPACE.length())
        : id;
  }
}

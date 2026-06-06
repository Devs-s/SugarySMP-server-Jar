package net.fabricmc.installer.util;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import mjson.Json;

public class MetaHandler extends CompletableHandler<List<GameVersion>> {
   private final String name;
   private final String metaPath;
   private List<GameVersion> versions;

   public MetaHandler(String name, String path) {
      this.name = name;
      this.metaPath = path;
   }

   public String getName() {
      return this.name;
   }

   public void load() throws IOException {
      Json json = FabricService.queryMetaJson(this.metaPath);
      this.versions = (List)json.asJsonList().stream().map(GameVersion::new).collect(Collectors.toList());
      this.complete(this.versions);
   }

   public List<GameVersion> getVersions() {
      return Collections.unmodifiableList(this.versions);
   }

   public GameVersion getLatestVersion(boolean snapshot) {
      if (this.versions.isEmpty()) {
         throw new RuntimeException("no versions available at " + this.metaPath);
      } else {
         if (!snapshot) {
            for(GameVersion version : this.versions) {
               if (version.isStable()) {
                  return version;
               }
            }
         }

         return (GameVersion)this.versions.get(0);
      }
   }

   public GameVersion parseVersion(String value, boolean snapshot) {
      if (value != null && !value.isEmpty() && !value.equalsIgnoreCase("latest")) {
         for(GameVersion version : this.versions) {
            if (version.version.equals(value)) {
               return version;
            }
         }

         return null;
      } else {
         return this.getLatestVersion(snapshot);
      }
   }

   public static final class GameVersion {
      final String version;
      final boolean stable;

      public GameVersion(Json json) {
         this.version = json.at("version").asString();
         this.stable = json.at("stable").asBoolean();
      }

      public String getVersion() {
         return this.version;
      }

      public boolean isStable() {
         return this.stable;
      }
   }
}

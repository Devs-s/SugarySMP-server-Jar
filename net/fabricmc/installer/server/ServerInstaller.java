package net.fabricmc.installer.server;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarInputStream;
import java.util.jar.Manifest;
import java.util.jar.Attributes.Name;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import mjson.Json;
import net.fabricmc.installer.LoaderVersion;
import net.fabricmc.installer.util.FabricService;
import net.fabricmc.installer.util.InstallerProgress;
import net.fabricmc.installer.util.Library;
import net.fabricmc.installer.util.Utils;

public class ServerInstaller {
   private static final String servicesDir = "META-INF/services/";
   private static final String manifestPath = "META-INF/MANIFEST.MF";
   public static final String DEFAULT_LAUNCH_JAR_NAME = "fabric-server-launch.jar";
   private static final Pattern SIGNATURE_FILE_PATTERN = Pattern.compile("META-INF/[^/]+\\.(SF|DSA|RSA|EC)");

   public static void install(Path dir, LoaderVersion loaderVersion, String gameVersion, InstallerProgress progress) throws IOException {
      Path launchJar = dir.resolve("fabric-server-launch.jar");
      install(dir, loaderVersion, gameVersion, progress, launchJar);
   }

   public static void install(Path dir, LoaderVersion loaderVersion, String gameVersion, InstallerProgress progress, Path launchJar) throws IOException {
      progress.updateProgress((new MessageFormat(Utils.BUNDLE.getString("progress.installing.server"))).format(new Object[]{String.format("%s(%s)", loaderVersion.name, gameVersion)}));
      Files.createDirectories(dir);
      Path libsDir = dir.resolve("libraries");
      Files.createDirectories(libsDir);
      progress.updateProgress(Utils.BUNDLE.getString("progress.download.libraries"));
      List<Library> libraries = new ArrayList();
      String mainClassMeta;
      if (loaderVersion.path == null) {
         Json json = FabricService.queryMetaJson(String.format("v2/versions/loader/%s/%s/server/json", gameVersion, loaderVersion.name));

         for(Json libraryJson : json.at("libraries").asJsonList()) {
            libraries.add(new Library(libraryJson));
         }

         mainClassMeta = json.at("mainClass").asString();
      } else {
         libraries.add(new Library(String.format("net.fabricmc:fabric-loader:%s", loaderVersion.name), (String)null, loaderVersion.path));
         libraries.add(new Library(String.format("net.fabricmc:intermediary:%s", gameVersion), "https://maven.fabricmc.net/", (Path)null));
         ZipFile zf = new ZipFile(loaderVersion.path.toFile());

         try {
            ZipEntry entry = zf.getEntry("fabric-installer.json");
            Json json = Json.read(Utils.readString(zf.getInputStream(entry)));
            Json librariesElem = json.at("libraries");

            for(Json libraryJson : librariesElem.at("common").asJsonList()) {
               libraries.add(new Library(libraryJson));
            }

            for(Json libraryJson : librariesElem.at("server").asJsonList()) {
               libraries.add(new Library(libraryJson));
            }

            mainClassMeta = json.at("mainClass").at("server").asString();
         } catch (Throwable var19) {
            try {
               zf.close();
            } catch (Throwable var17) {
               var19.addSuppressed(var17);
            }

            throw var19;
         }

         zf.close();
      }

      String mainClassManifest = "net.fabricmc.loader.launch.server.FabricServerLauncher";
      List<Path> libraryFiles = new ArrayList();

      for(Library library : libraries) {
         Path libraryFile = libsDir.resolve(library.getPath());
         if (library.inputPath == null) {
            progress.updateProgress((new MessageFormat(Utils.BUNDLE.getString("progress.download.library.entry"))).format(new Object[]{library.name}));
            FabricService.downloadSubstitutedMaven(library.getURL(), libraryFile);
         } else {
            Files.createDirectories(libraryFile.getParent());
            Files.copy(library.inputPath, libraryFile, StandardCopyOption.REPLACE_EXISTING);
         }

         libraryFiles.add(libraryFile);
         if (library.name.matches("net\\.fabricmc:fabric-loader:.*")) {
            JarFile jarFile = new JarFile(libraryFile.toFile());

            try {
               Manifest manifest = jarFile.getManifest();
               mainClassManifest = manifest.getMainAttributes().getValue("Main-Class");
            } catch (Throwable var18) {
               try {
                  jarFile.close();
               } catch (Throwable var16) {
                  var18.addSuppressed(var16);
               }

               throw var18;
            }

            jarFile.close();
         }
      }

      progress.updateProgress(Utils.BUNDLE.getString("progress.generating.launch.jar"));
      boolean shadeLibraries = Utils.compareVersions(loaderVersion.name, "0.12.5") <= 0;
      makeLaunchJar(launchJar, mainClassMeta, mainClassManifest, libraryFiles, shadeLibraries, progress);
   }

   private static void makeLaunchJar(Path file, String launchMainClass, String jarMainClass, List<Path> libraryFiles, boolean shadeLibraries, InstallerProgress progress) throws IOException {
      Files.deleteIfExists(file);
      ZipOutputStream zipOutputStream = new ZipOutputStream(Files.newOutputStream(file));

      try {
         Set<String> addedEntries = new HashSet();
         addedEntries.add("META-INF/MANIFEST.MF");
         zipOutputStream.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
         Manifest manifest = new Manifest();
         Attributes mainAttributes = manifest.getMainAttributes();
         mainAttributes.put(Name.MANIFEST_VERSION, "1.0");
         mainAttributes.put(Name.MAIN_CLASS, jarMainClass);
         if (!shadeLibraries) {
            mainAttributes.put(Name.CLASS_PATH, libraryFiles.stream().map((fx) -> file.getParent().relativize(fx).normalize().toString().replace("\\", "/")).collect(Collectors.joining(" ")));
         }

         manifest.write(zipOutputStream);
         zipOutputStream.closeEntry();
         addedEntries.add("fabric-server-launch.properties");
         zipOutputStream.putNextEntry(new ZipEntry("fabric-server-launch.properties"));
         zipOutputStream.write(("launch.mainClass=" + launchMainClass + "\n").getBytes(StandardCharsets.UTF_8));
         zipOutputStream.closeEntry();
         if (shadeLibraries) {
            Map<String, Set<String>> services = new HashMap();
            byte[] buffer = new byte['耀'];

            for(Path f : libraryFiles) {
               progress.updateProgress((new MessageFormat(Utils.BUNDLE.getString("progress.generating.launch.jar.library"))).format(new Object[]{f.getFileName().toString()}));
               JarInputStream jis = new JarInputStream(Files.newInputStream(f));

               JarEntry entry;
               try {
                  while((entry = jis.getNextJarEntry()) != null) {
                     if (!entry.isDirectory()) {
                        String name = entry.getName();
                        if (name.startsWith("META-INF/services/") && name.indexOf(47, "META-INF/services/".length()) < 0) {
                           parseServiceDefinition(name, jis, services);
                        } else if (!SIGNATURE_FILE_PATTERN.matcher(name).matches()) {
                           if (!addedEntries.add(name)) {
                              System.out.printf("duplicate file: %s%n", name);
                           } else {
                              JarEntry newEntry = new JarEntry(name);
                              zipOutputStream.putNextEntry(newEntry);

                              int r;
                              while((r = jis.read(buffer, 0, buffer.length)) >= 0) {
                                 zipOutputStream.write(buffer, 0, r);
                              }

                              zipOutputStream.closeEntry();
                           }
                        }
                     }
                  }
               } catch (Throwable var21) {
                  try {
                     jis.close();
                  } catch (Throwable var20) {
                     var21.addSuppressed(var20);
                  }

                  throw var21;
               }

               jis.close();
            }

            for(Map.Entry<String, Set<String>> entry : services.entrySet()) {
               JarEntry newEntry = new JarEntry((String)entry.getKey());
               zipOutputStream.putNextEntry(newEntry);
               writeServiceDefinition((Collection)entry.getValue(), zipOutputStream);
               zipOutputStream.closeEntry();
            }
         }
      } catch (Throwable var22) {
         try {
            zipOutputStream.close();
         } catch (Throwable var19) {
            var22.addSuppressed(var19);
         }

         throw var22;
      }

      zipOutputStream.close();
   }

   private static void parseServiceDefinition(String name, InputStream rawIs, Map<String, Set<String>> services) throws IOException {
      Collection<String> out = null;
      BufferedReader reader = new BufferedReader(new InputStreamReader(rawIs, StandardCharsets.UTF_8));

      String line;
      while((line = reader.readLine()) != null) {
         int pos = line.indexOf(35);
         if (pos >= 0) {
            line = line.substring(0, pos);
         }

         line = line.trim();
         if (!line.isEmpty()) {
            if (out == null) {
               out = (Collection)services.computeIfAbsent(name, (ignore) -> new LinkedHashSet());
            }

            out.add(line);
         }
      }

   }

   private static void writeServiceDefinition(Collection<String> defs, OutputStream os) throws IOException {
      BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(os, StandardCharsets.UTF_8));

      for(String def : defs) {
         writer.write(def);
         writer.write(10);
      }

      writer.flush();
   }
}

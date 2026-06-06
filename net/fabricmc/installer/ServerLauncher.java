package net.fabricmc.installer;

import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.jar.Attributes.Name;
import java.util.zip.ZipError;
import net.fabricmc.installer.server.MinecraftServerDownloader;
import net.fabricmc.installer.server.ServerInstaller;
import net.fabricmc.installer.util.InstallerProgress;
import net.fabricmc.installer.util.Utils;

public final class ServerLauncher {
   private static final String INSTALL_CONFIG_NAME = "install.properties";
   private static final Path DATA_DIR = Paths.get(".fabric", "server");

   public static void main(String[] args) throws Throwable {
      LaunchData launchData;
      try {
         launchData = initialise();
      } catch (IOException e) {
         throw new RuntimeException("Failed to setup fabric server", e);
      }

      Objects.requireNonNull(launchData, "launchData is null, cannot proceed");
      System.setProperty("fabric.gameJarPath", launchData.serverJar.toAbsolutePath().toString());
      URLClassLoader launchClassLoader = new URLClassLoader(new URL[]{launchData.launchJar.toUri().toURL()});
      MethodHandle handle = MethodHandles.publicLookup().findStatic(launchClassLoader.loadClass(launchData.mainClass), "main", MethodType.methodType(Void.TYPE, String[].class));
      handle.invokeExact(args);
   }

   private static LaunchData initialise() throws IOException {
      Properties properties = readProperties();
      String customLoaderPath = System.getProperty("fabric.customLoaderPath");
      LoaderVersion loaderVersion;
      if (customLoaderPath == null) {
         loaderVersion = new LoaderVersion((String)Objects.requireNonNull(properties.getProperty("fabric-loader-version"), "no loader-version specified in install.properties"));
      } else {
         loaderVersion = new LoaderVersion(Paths.get(customLoaderPath));
      }

      String gameVersion = (String)Objects.requireNonNull(properties.getProperty("game-version"), "no game-version specified in install.properties");
      validateLoaderVersion(loaderVersion);
      Path baseDir = Paths.get(".").toAbsolutePath().normalize();
      Path dataDir = baseDir.resolve(DATA_DIR);
      String customServerJar = System.getProperty("fabric.installer.server.gameJar", (String)null);
      Path serverJar = customServerJar == null ? dataDir.resolve(String.format("%s-server.jar", gameVersion)) : Paths.get(customServerJar);
      Path serverLaunchJar = dataDir.resolve(String.format("fabric-loader-server-%s-minecraft-%s.jar", loaderVersion.name, gameVersion));
      if (!Files.exists(serverJar, new LinkOption[0])) {
         InstallerProgress.CONSOLE.updateProgress(Utils.BUNDLE.getString("progress.download.minecraft"));
         MinecraftServerDownloader downloader = new MinecraftServerDownloader(gameVersion);
         downloader.downloadMinecraftServer(serverJar);
      }

      if (Files.exists(serverLaunchJar, new LinkOption[0])) {
         try {
            List<Path> classPath = new ArrayList();
            String mainClass = readManifest(serverLaunchJar, classPath);
            boolean allPresent = true;

            for(Path file : classPath) {
               if (!Files.exists(file, new LinkOption[0])) {
                  allPresent = false;
                  break;
               }
            }

            if (allPresent) {
               return new LaunchData(serverJar, serverLaunchJar, mainClass);
            }

            System.err.println("Detected incomplete install, reinstalling");
         } catch (ZipError | IOException e) {
            System.err.println("Failed to analyze or verify existing install: " + ((Throwable)e).getMessage());
         }
      }

      Files.createDirectories(dataDir);
      ServerInstaller.install(baseDir, loaderVersion, gameVersion, InstallerProgress.CONSOLE, serverLaunchJar);
      String mainClass = readManifest(serverLaunchJar, (List)null);
      return new LaunchData(serverJar, serverLaunchJar, mainClass);
   }

   private static Properties readProperties() throws IOException {
      Properties properties = new Properties();
      URL config = getConfigFromResources();
      if (config == null) {
         throw new RuntimeException("Jar does not contain unattended install.properties file");
      } else {
         try {
            InputStreamReader reader = new InputStreamReader(config.openStream(), StandardCharsets.UTF_8);

            try {
               properties.load(reader);
            } catch (Throwable var6) {
               try {
                  reader.close();
               } catch (Throwable var5) {
                  var6.addSuppressed(var5);
               }

               throw var6;
            }

            reader.close();
            return properties;
         } catch (IOException e) {
            throw new IOException("Failed to read install.properties", e);
         }
      }
   }

   private static String readManifest(Path path, List<Path> classPathOut) throws IOException {
      JarFile jarFile = new JarFile(path.toFile());

      String cp;
      try {
         Manifest manifest = jarFile.getManifest();
         String mainClass = manifest.getMainAttributes().getValue(Name.MAIN_CLASS);
         if (mainClass == null) {
            throw new IOException("Jar does not have a Main-Class attribute");
         }

         if (classPathOut != null) {
            cp = manifest.getMainAttributes().getValue(Name.CLASS_PATH);
            StringTokenizer tokenizer = new StringTokenizer(cp);
            URL baseUrl = path.toUri().toURL();

            while(tokenizer.hasMoreTokens()) {
               String token = tokenizer.nextToken();
               URL url = new URL(baseUrl, token);

               try {
                  classPathOut.add(Paths.get(url.toURI()));
               } catch (URISyntaxException var12) {
                  throw new IOException(String.format("invalid class path entry in %s manifest: %s", path, token));
               }
            }
         }

         cp = mainClass;
      } catch (Throwable var13) {
         try {
            jarFile.close();
         } catch (Throwable var11) {
            var13.addSuppressed(var11);
         }

         throw var13;
      }

      jarFile.close();
      return cp;
   }

   private static void validateLoaderVersion(LoaderVersion loaderVersion) {
      if (Utils.compareVersions(loaderVersion.name, "0.12") < 0) {
         throw new UnsupportedOperationException("Fabric loader 0.12 or higher is required for unattended server installs. Please use a newer fabric loader version, or the full installer.");
      }
   }

   private static URL getConfigFromResources() {
      return ServerLauncher.class.getClassLoader().getResource("install.properties");
   }

   private static class LaunchData {
      final Path serverJar;
      final Path launchJar;
      final String mainClass;

      private LaunchData(Path serverJar, Path launchJar, String mainClass) {
         this.serverJar = (Path)Objects.requireNonNull(serverJar, "serverJar");
         this.launchJar = (Path)Objects.requireNonNull(launchJar, "launchJar");
         this.mainClass = (String)Objects.requireNonNull(mainClass, "mainClass");
      }
   }
}

package net.fabricmc.installer.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Utils {
   public static final DateFormat ISO_8601 = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ");
   public static final ResourceBundle BUNDLE = ResourceBundle.getBundle("lang/installer", Locale.getDefault(), new ResourceBundle.Control() {
      public ResourceBundle newBundle(String baseName, Locale locale, String format, ClassLoader loader, boolean reload) throws IllegalAccessException, InstantiationException, IOException {
         String bundleName = this.toBundleName(baseName, locale);
         String resourceName = this.toResourceName(bundleName, "properties").toLowerCase(Locale.ROOT);
         InputStream stream = loader.getResourceAsStream(resourceName);

         PropertyResourceBundle var10;
         label56: {
            try {
               if (stream != null) {
                  InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8);

                  try {
                     var10 = new PropertyResourceBundle(reader);
                  } catch (Throwable var14) {
                     try {
                        reader.close();
                     } catch (Throwable var13) {
                        var14.addSuppressed(var13);
                     }

                     throw var14;
                  }

                  reader.close();
                  break label56;
               }
            } catch (Throwable var15) {
               if (stream != null) {
                  try {
                     stream.close();
                  } catch (Throwable var12) {
                     var15.addSuppressed(var12);
                  }
               }

               throw var15;
            }

            if (stream != null) {
               stream.close();
            }

            return super.newBundle(baseName, locale, format, loader, reload);
         }

         if (stream != null) {
            stream.close();
         }

         return var10;
      }
   });

   public static Path findDefaultInstallDir() {
      Path dir;
      if (OperatingSystem.CURRENT == OperatingSystem.WINDOWS && System.getenv("APPDATA") != null) {
         dir = Paths.get(System.getenv("APPDATA")).resolve(".minecraft");
      } else {
         String home = System.getProperty("user.home", ".");
         Path homeDir = Paths.get(home);
         if (OperatingSystem.CURRENT == OperatingSystem.MACOS) {
            dir = homeDir.resolve("Library").resolve("Application Support").resolve("minecraft");
         } else {
            dir = homeDir.resolve(".minecraft");
            if (OperatingSystem.CURRENT == OperatingSystem.LINUX && !Files.exists(dir, new LinkOption[0])) {
               Path flatpack = homeDir.resolve(".var").resolve("app").resolve("com.mojang.Minecraft").resolve(".minecraft");
               if (Files.exists(flatpack, new LinkOption[0])) {
                  dir = flatpack;
               }
            }
         }
      }

      return dir.toAbsolutePath().normalize();
   }

   public static String readString(Path path) throws IOException {
      return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
   }

   public static String readString(InputStream is) throws IOException {
      byte[] data = new byte[Math.max(1000, is.available())];
      int offset = 0;

      int len;
      try {
         while((len = is.read(data, offset, data.length - offset)) >= 0) {
            offset += len;
            if (offset == data.length) {
               int next = is.read();
               if (next < 0) {
                  break;
               }

               data = Arrays.copyOf(data, data.length * 2);
               data[offset++] = (byte)next;
            }
         }
      } catch (SocketTimeoutException e) {
         throw new IOException(String.format("Timed out after reading %d bytes", offset), e);
      }

      return new String(data, 0, offset, StandardCharsets.UTF_8);
   }

   public static void writeToFile(Path path, String string) throws IOException {
      Files.write(path, string.getBytes(StandardCharsets.UTF_8), new OpenOption[0]);
   }

   public static String getProfileIcon() {
      try {
         InputStream is = Utils.class.getClassLoader().getResourceAsStream("profile_icon.png");

         String var4;
         try {
            byte[] ret = new byte[4096];
            int offset = 0;

            int len;
            while((len = is.read(ret, offset, ret.length - offset)) != -1) {
               offset += len;
               if (offset == ret.length) {
                  ret = Arrays.copyOf(ret, ret.length * 2);
               }
            }

            var4 = "data:image/png;base64," + Base64.getEncoder().encodeToString(Arrays.copyOf(ret, offset));
         } catch (Throwable var6) {
            if (is != null) {
               try {
                  is.close();
               } catch (Throwable var5) {
                  var6.addSuppressed(var5);
               }
            }

            throw var6;
         }

         if (is != null) {
            is.close();
         }

         return var4;
      } catch (IOException e) {
         e.printStackTrace();
         return "TNT";
      }
   }

   public static String sha1String(Path path) throws IOException {
      return bytesToHex(sha1(path));
   }

   public static byte[] sha1(Path path) throws IOException {
      MessageDigest digest = sha1Digest();
      InputStream is = Files.newInputStream(path);

      try {
         byte[] buffer = new byte[65536];

         int len;
         while((len = is.read(buffer)) >= 0) {
            digest.update(buffer, 0, len);
         }
      } catch (Throwable var6) {
         if (is != null) {
            try {
               is.close();
            } catch (Throwable var5) {
               var6.addSuppressed(var5);
            }
         }

         throw var6;
      }

      if (is != null) {
         is.close();
      }

      return digest.digest();
   }

   private static MessageDigest sha1Digest() {
      try {
         return MessageDigest.getInstance("SHA-1");
      } catch (NoSuchAlgorithmException e) {
         throw new RuntimeException("Something has gone really wrong", e);
      }
   }

   public static String bytesToHex(byte[] bytes) {
      StringBuilder output = new StringBuilder();

      for(byte b : bytes) {
         output.append(String.format(Locale.ENGLISH, "%02x", b));
      }

      return output.toString();
   }

   public static int compareVersions(String versionA, String versionB) {
      Pattern pattern = Pattern.compile("(\\d+(?:\\.\\d+)*)(?:-([^+]+))?(?:\\+.*)?");
      Matcher matcherA = pattern.matcher(versionA);
      Matcher matcherB = pattern.matcher(versionB);
      if (matcherA.matches() && matcherB.matches()) {
         int cmp = compareVersionGroups(matcherA.group(1), matcherB.group(1));
         if (cmp != 0) {
            return cmp;
         } else {
            boolean aHasPreRelease = matcherA.group(2) != null;
            boolean bHasPreRelease = matcherB.group(2) != null;
            if (aHasPreRelease != bHasPreRelease) {
               return aHasPreRelease ? -1 : 1;
            } else {
               if (aHasPreRelease) {
                  cmp = compareVersionGroups(matcherA.group(2), matcherB.group(2));
                  if (cmp != 0) {
                     return cmp;
                  }
               }

               return 0;
            }
         }
      } else {
         return versionA.compareTo(versionB);
      }
   }

   private static int compareVersionGroups(String groupA, String groupB) {
      String[] partsA = groupA.split("\\.");
      String[] partsB = groupB.split("\\.");

      for(int i = 0; i < Math.min(partsA.length, partsB.length); ++i) {
         String partA = partsA[i];
         String partB = partsB[i];

         try {
            int a = Integer.parseInt(partA);

            try {
               int b = Integer.parseInt(partB);
               int cmp = Integer.compare(a, b);
               if (cmp != 0) {
                  return cmp;
               }
            } catch (NumberFormatException var10) {
               return -1;
            }
         } catch (NumberFormatException var12) {
            try {
               Integer.parseInt(partB);
               return 1;
            } catch (NumberFormatException var11) {
            }
         }

         int cmp = partA.compareTo(partB);
         if (cmp != 0) {
            return cmp;
         }
      }

      return Integer.compare(partsA.length, partsB.length);
   }
}

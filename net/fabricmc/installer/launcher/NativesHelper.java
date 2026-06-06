package net.fabricmc.installer.launcher;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.installer.util.OperatingSystem;

public class NativesHelper {
   private static final String OS_ID;
   private static final Map<String, String> NATIVES_MAP;
   private static boolean loaded;

   private static Map<String, String> getNativesMap() {
      Map<String, String> natives = new HashMap();
      natives.put("windows-aarch64", "natives/windows-ARM64.dll");
      natives.put("windows-win32", "natives/windows-Win32.dll");
      natives.put("windows-amd64", "natives/windows-x64.dll");
      natives.put("macos-x86_64", "natives/macos-x86_64_arm64.dylib");
      natives.put("macos-aarch64", "natives/macos-x86_64_arm64.dylib");
      return natives;
   }

   public static boolean loadSafelyIfCompatible() {
      if (isCompatible()) {
         try {
            loadNatives();
            return true;
         } catch (Throwable e) {
            e.printStackTrace();
         }
      }

      return false;
   }

   private static boolean isCompatible() {
      return NATIVES_MAP.containsKey(OS_ID);
   }

   private static void loadNatives() throws IOException {
      if (!loaded) {
         String nativeName = (String)NATIVES_MAP.get(OS_ID);
         Path nativePath = Files.createTempFile("fabric-installer-native", (String)null);
         InputStream is = NativesHelper.class.getClassLoader().getResourceAsStream(nativeName);

         try {
            Objects.requireNonNull(is, "Could not load: " + nativeName);
            Files.copy(is, nativePath, new CopyOption[]{StandardCopyOption.REPLACE_EXISTING});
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

         System.load(nativePath.toString());
         loaded = true;
      }
   }

   static {
      OS_ID = OperatingSystem.CURRENT.name().toLowerCase(Locale.ROOT) + "-" + System.getProperty("os.arch").toLowerCase(Locale.ROOT);
      NATIVES_MAP = getNativesMap();
      loaded = false;
      System.out.println("OS_ID: " + OS_ID);
   }
}

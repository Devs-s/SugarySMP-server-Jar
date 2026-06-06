package net.fabricmc.installer.util;

import java.util.Locale;

public enum OperatingSystem {
   WINDOWS,
   MACOS,
   LINUX;

   public static final OperatingSystem CURRENT = getCurrent();

   private static OperatingSystem getCurrent() {
      String osName = System.getProperty("os.name").toLowerCase(Locale.ENGLISH);
      if (osName.contains("win")) {
         return WINDOWS;
      } else {
         return osName.contains("mac") ? MACOS : LINUX;
      }
   }

   // $FF: synthetic method
   private static OperatingSystem[] $values() {
      return new OperatingSystem[]{WINDOWS, MACOS, LINUX};
   }
}

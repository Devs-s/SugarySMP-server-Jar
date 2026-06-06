package net.fabricmc.installer.launcher;

public class MojangLauncherHelperWrapper {
   public static boolean isMojangLauncherOpen() {
      return NativesHelper.loadSafelyIfCompatible() ? MojangLauncherHelper.isMojangLauncherOpen() : false;
   }
}

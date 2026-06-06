package net.fabricmc.installer.util;

public interface InstallerProgress {
   InstallerProgress CONSOLE = new InstallerProgress() {
      public void updateProgress(String text) {
         System.out.println(text);
      }

      public void error(Throwable throwable) {
         throw new RuntimeException(throwable);
      }
   };

   void updateProgress(String var1);

   void error(Throwable var1);
}

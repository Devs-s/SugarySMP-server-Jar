package net.fabricmc.installer.server;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.GridBagConstraints;
import java.awt.Desktop.Action;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.MessageFormat;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.fabricmc.installer.Handler;
import net.fabricmc.installer.InstallerGui;
import net.fabricmc.installer.LoaderVersion;
import net.fabricmc.installer.util.ArgumentParser;
import net.fabricmc.installer.util.InstallerProgress;
import net.fabricmc.installer.util.Utils;

public class ServerHandler extends Handler {
   public String name() {
      return "Server";
   }

   public void install() {
      String gameVersion = (String)this.gameVersionComboBox.getSelectedItem();
      LoaderVersion loaderVersion = this.queryLoaderVersion();
      if (loaderVersion != null) {
         (new Thread(() -> {
            try {
               ServerInstaller.install(Paths.get(this.installLocation.getText()).toAbsolutePath(), loaderVersion, gameVersion, this);
               ServerPostInstallDialog.show(this);
            } catch (Exception e) {
               this.error(e);
            }

            this.buttonInstall.setEnabled(true);
         })).start();
      }
   }

   public void installCli(ArgumentParser args) throws Exception {
      Path dir = Paths.get(args.getOrDefault("dir", () -> ".")).toAbsolutePath().normalize();
      if (!Files.isDirectory(dir, new LinkOption[0])) {
         throw new FileNotFoundException("Server directory not found at " + dir + " or not a directory");
      } else {
         LoaderVersion loaderVersion = new LoaderVersion(this.getLoaderVersion(args));
         String gameVersion = this.getGameVersion(args);
         ServerInstaller.install(dir, loaderVersion, gameVersion, InstallerProgress.CONSOLE);
         if (args.has("downloadMinecraft")) {
            InstallerProgress.CONSOLE.updateProgress(Utils.BUNDLE.getString("progress.download.minecraft"));
            Path serverJar = dir.resolve("server.jar");
            MinecraftServerDownloader downloader = new MinecraftServerDownloader(gameVersion);
            downloader.downloadMinecraftServer(serverJar);
            InstallerProgress.CONSOLE.updateProgress(Utils.BUNDLE.getString("progress.done"));
         }

         InstallerProgress.CONSOLE.updateProgress((new MessageFormat(Utils.BUNDLE.getString("progress.done.start.server"))).format(new Object[]{"fabric-server-launch.jar"}));
      }
   }

   public String cliHelp() {
      return "-dir <install dir, default current dir> -mcversion <minecraft version, default latest> -loader <loader version, default latest> -downloadMinecraft";
   }

   public void setupPane1(JPanel pane, GridBagConstraints c, InstallerGui installerGui) {
      if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Action.BROWSE)) {
         JLabel label = new JLabel(String.format("<html><a href=\"\">%s</a></html>", Utils.BUNDLE.getString("prompt.server.launcher")));
         label.setCursor(new Cursor(12));
         label.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
               try {
                  Desktop.getDesktop().browse(new URI("https://fabricmc.net/use/server/"));
               } catch (URISyntaxException | IOException ex) {
                  ((Exception)ex).printStackTrace();
               }

            }
         });
         this.addRow(pane, c, (String)null, new Component[]{label});
      }
   }

   public void setupPane2(JPanel pane, GridBagConstraints c, InstallerGui installerGui) {
      this.installLocation.setText(Paths.get(".").toAbsolutePath().normalize().toString());
   }
}

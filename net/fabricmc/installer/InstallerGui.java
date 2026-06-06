package net.fabricmc.installer;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Image;
import java.awt.Toolkit;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.xml.stream.XMLStreamException;
import net.fabricmc.installer.util.Utils;

public class InstallerGui extends JFrame {
   public static InstallerGui instance;
   private JTabbedPane contentPane;

   public InstallerGui() throws IOException {
      this.initComponents();
      this.setContentPane(this.contentPane);
      this.setDefaultCloseOperation(3);
      Image iconImage = Toolkit.getDefaultToolkit().getImage(ClassLoader.getSystemClassLoader().getResource("icon.png"));
      this.setIconImage(iconImage);
      setTaskBarImage(iconImage);
      instance = this;
      Main.loadMetadata();
   }

   public static void selectInstallLocation(Supplier<String> initalDir, Consumer<String> selectedDir) {
      JFileChooser chooser = new JFileChooser();
      chooser.setCurrentDirectory(new File((String)initalDir.get()));
      chooser.setDialogTitle(Utils.BUNDLE.getString("prompt.select.location"));
      chooser.setFileSelectionMode(1);
      chooser.setAcceptAllFileFilterUsed(false);
      if (chooser.showOpenDialog((Component)null) == 0) {
         selectedDir.accept(chooser.getSelectedFile().getAbsolutePath());
      }

   }

   public static void start() throws IOException, ClassNotFoundException, UnsupportedLookAndFeelException, InstantiationException, IllegalAccessException, XMLStreamException {
      String lafCls = UIManager.getSystemLookAndFeelClassName();
      UIManager.setLookAndFeel(lafCls);
      if (lafCls.endsWith("AquaLookAndFeel")) {
         UIManager.put("TabbedPane.foreground", Color.BLACK);
      }

      InstallerGui dialog = new InstallerGui();
      dialog.updateSize(true);
      dialog.setTitle(Utils.BUNDLE.getString("installer.title"));
      dialog.setLocationRelativeTo((Component)null);
      dialog.setVisible(true);
   }

   public void updateSize(boolean updateMinimum) {
      if (updateMinimum) {
         this.setMinimumSize((Dimension)null);
      }

      this.setPreferredSize((Dimension)null);
      this.pack();
      Dimension size = this.getPreferredSize();
      if (updateMinimum) {
         this.setMinimumSize(size);
      }

      this.setPreferredSize(new Dimension(Math.max(450, size.width), size.height));
      this.setSize(this.getPreferredSize());
   }

   private void initComponents() {
      this.contentPane = new JTabbedPane(1);
      Main.HANDLERS.forEach((handler) -> this.contentPane.addTab(Utils.BUNDLE.getString("tab." + handler.name().toLowerCase(Locale.ROOT)), handler.makePanel(this)));
   }

   private static void setTaskBarImage(Image image) {
      try {
         Class<?> taskbarClass = Class.forName("java.awt.Taskbar");
         Method getTaskbar = taskbarClass.getDeclaredMethod("getTaskbar");
         Method setIconImage = taskbarClass.getDeclaredMethod("setIconImage", Image.class);
         Object taskbar = getTaskbar.invoke((Object)null);
         setIconImage.invoke(taskbar, image);
      } catch (Exception var5) {
      }

   }
}

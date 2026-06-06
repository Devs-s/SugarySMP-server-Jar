package net.fabricmc.installer.util;

import java.awt.BorderLayout;
import java.awt.Container;
import java.io.PrintWriter;
import java.io.StringWriter;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

public class CrashDialog {
   public CrashDialog(Throwable throwable) {
      JFrame frame = new JFrame(String.format("Fabric installer %s has crashed!", CrashDialog.class.getPackage().getImplementationVersion()));
      Container pane = frame.getContentPane();
      pane.setLayout(new BorderLayout());
      JTextArea text = new JTextArea();
      text.setTabSize(2);
      pane.add(new JScrollPane(text), "Center");
      StringWriter stringWriter = new StringWriter();
      throwable.printStackTrace(new PrintWriter(stringWriter));
      String stackTrace = stringWriter.toString();
      text.setText(stackTrace);
      frame.setSize(600, 400);
      frame.setDefaultCloseOperation(3);
      frame.doLayout();
      frame.setVisible(true);
   }
}

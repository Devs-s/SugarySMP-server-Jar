package net.fabricmc.installer.util;

import java.awt.event.MouseEvent;
import javax.swing.text.DefaultCaret;

public class NoopCaret extends DefaultCaret {
   public NoopCaret() {
      this.setBlinkRate(0);
      super.setSelectionVisible(false);
   }

   public int getDot() {
      return 0;
   }

   public int getMark() {
      return 0;
   }

   public void setSelectionVisible(boolean vis) {
   }

   protected void positionCaret(MouseEvent e) {
   }

   protected void moveCaret(MouseEvent e) {
   }
}

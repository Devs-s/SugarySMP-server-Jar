package net.fabricmc.installer.util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class CompletableHandler<T> {
   private boolean complete;
   private List<Consumer<T>> completeConsumers = new ArrayList();

   public void onComplete(Consumer<T> completeConsumer) {
      this.completeConsumers.add(completeConsumer);
   }

   protected void complete(T value) {
      this.complete = true;
      this.completeConsumers.forEach((listConsumer) -> listConsumer.accept(value));
   }

   public boolean isComplete() {
      return this.complete;
   }
}

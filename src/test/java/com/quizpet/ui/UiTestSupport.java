package main.java.com.quizpet.ui;

import java.awt.Toolkit;
import java.lang.reflect.Field;
import javax.swing.Timer;

final class UiTestSupport {
  private UiTestSupport() { }

  static void awaitQuery(AppController app) {
    try {
      Field field = AppController.class.getDeclaredField("screenQuery");
      field.setAccessible(true);
      if (field.get(app) == null) return;
      var loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
      long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
      Timer timer = new Timer(10, event -> {
        try {
          if (field.get(app) == null || System.nanoTime() >= deadline) loop.exit();
        } catch (IllegalAccessException e) {
          throw new AssertionError(e);
        }
      });
      timer.start();
      try {
        loop.enter();
      } finally {
        timer.stop();
      }
      assert field.get(app) == null : "비동기 화면 조회가 완료되지 않았습니다.";
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
  }
}

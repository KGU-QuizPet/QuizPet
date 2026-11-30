package main.java.com.quizpet.ui;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import main.java.com.quizpet.ui.screen.HomePanel;

public final class PageHomeNavigationTest {
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      try {
        AppController app = new AppController(Files.createTempDirectory("quizpet-page-navigation-"));
        app.createUser("상단바이동");
        app.createPet("이동펫", "DUCK");
        List<Action> pages = List.of(app::showCategories, () -> app.selectCategory("SCIENCE"),
            () -> app.showHistory(null), () -> app.showWrongNote(null, false), () -> {
              app.selectCategory("SCIENCE");
              app.startQuiz();
              app.endQuiz();
            }, app::showBossBattle);
        for (Action page : pages) {
          page.run();
          assertNoHomeButton(app.getView());
          assert app.getTopBar().isVisible();
          app.getTopBar().getTab("HOME").doClick();
          UiTestSupport.awaitQuery(app);
          assert visibleHome(app.getView()) : "상단 바에서 홈으로 이동할 수 있어야 합니다.";
        }
      } catch (Exception e) {
        throw new AssertionError(e);
      }
    });
    System.out.println("Page home navigation checks passed");
  }

  private static void assertNoHomeButton(Component root) {
    if (root instanceof AbstractButton button) {
      assert !"홈으로".equals(button.getText()) && !"메인으로".equals(button.getText())
          : "중복 홈 버튼: " + button.getText();
    }
    if (root instanceof Container container) {
      for (Component child : container.getComponents()) assertNoHomeButton(child);
    }
  }

  private static boolean visibleHome(Component root) {
    if (!root.isVisible()) return false;
    if (root instanceof HomePanel) return true;
    if (root instanceof Container container) {
      for (Component child : container.getComponents()) if (visibleHome(child)) return true;
    }
    return false;
  }

  @FunctionalInterface
  private interface Action {
    void run() throws Exception;
  }
}

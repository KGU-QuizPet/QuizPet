package main.java.com.quizpet.ui;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import main.java.com.quizpet.model.LearningRecord;
import main.java.com.quizpet.model.Profile;
import main.java.com.quizpet.repository.RecordRepository;
import main.java.com.quizpet.service.RecordService;
import main.java.com.quizpet.ui.screen.BossBattlePanel;
import main.java.com.quizpet.ui.screen.HistoryPanel;
import main.java.com.quizpet.ui.screen.HomePanel;
import main.java.com.quizpet.ui.screen.StartPanel;

public final class AsyncScreenQueryTest {
  public static void main(String[] args) throws Exception {
    checkBackgroundReadAndNavigation(false);
    checkBackgroundReadAndNavigation(true);
    checkCompletedResultIsDiscarded();
    checkUserSwitch();
    checkFailureAndRetry();
    System.out.println("Async screen query checks passed");
  }

  private static void checkCompletedResultIsDiscarded() throws Exception {
    Fixture fixture = create(false);
    CountDownLatch delivered = new CountDownLatch(1);
    try {
      SwingUtilities.invokeAndWait(() -> fixture.app.getTopBar().getTab("HISTORY").doClick());
      assert fixture.repository.entered.await(5, TimeUnit.SECONDS);
      SwingUtilities.invokeAndWait(() -> {
        try {
          Field field = AppController.class.getDeclaredField("screenQuery");
          field.setAccessible(true);
          SwingWorker<?, ?> worker = (SwingWorker<?, ?>) field.get(fixture.app);
          worker.addPropertyChangeListener(event -> {
            if (event.getNewValue() == SwingWorker.StateValue.DONE) delivered.countDown();
          });
          fixture.repository.release.countDown();
          // 읽기는 끝났지만 EDT의 완료 콜백보다 먼저 화면 이동이 일어나는 순서를 고정합니다.
          worker.get(5, TimeUnit.SECONDS);
          fixture.app.getTopBar().getTab("BATTLE").doClick();
        } catch (Exception e) {
          throw new AssertionError(e);
        }
      });
      assert delivered.await(5, TimeUnit.SECONDS);
      SwingUtilities.invokeAndWait(() -> {
        assert visible(fixture.app.getView(), BossBattlePanel.class) : "완료 대기 중이던 조회 결과가 적용됐습니다.";
      });
    } finally {
      fixture.repository.release.countDown();
    }
  }

  private static void checkBackgroundReadAndNavigation(boolean fail) throws Exception {
    Fixture fixture = create(fail);
    try {
      SwingUtilities.invokeAndWait(() -> fixture.app.getTopBar().getTab("HISTORY").doClick());
      assert fixture.repository.entered.await(5, TimeUnit.SECONDS) : "기록 조회가 시작되지 않았습니다.";
      // 읽기가 끝나기 전에도 EDT에서 다른 화면으로 이동할 수 있어야 합니다.
      SwingUtilities.invokeAndWait(() -> {
        fixture.app.getTopBar().getTab("BATTLE").doClick();
        assert visible(fixture.app.getView(), BossBattlePanel.class);
      });
      fixture.repository.release.countDown();
      assert fixture.repository.finished.await(5, TimeUnit.SECONDS);
      SwingUtilities.invokeAndWait(() -> {
        assert visible(fixture.app.getView(), BossBattlePanel.class) : "이전 조회가 이동한 화면을 덮었습니다.";
        assert !visible(fixture.app.getView(), HistoryPanel.class);
      });
    } finally {
      fixture.repository.release.countDown();
    }
  }

  private static void checkUserSwitch() throws Exception {
    Fixture fixture = create(false);
    SwingUtilities.invokeAndWait(() -> fixture.app.getTopBar().getTab("HOME").doClick());
    try {
      assert fixture.repository.entered.await(5, TimeUnit.SECONDS);
      SwingUtilities.invokeAndWait(() -> {
        try {
          fixture.app.showStart();
          JList<?> profiles = findList(fixture.app.getView());
          for (int i = 0; i < profiles.getModel().getSize(); i++) {
            Profile profile = (Profile) profiles.getModel().getElementAt(i);
            if (profile.getUser().getUserId().equals(fixture.secondUserId)) profiles.setSelectedIndex(i);
          }
          profiles.getActionMap().get(StartPanel.ENTER_ACTION).actionPerformed(null);
          UiTestSupport.awaitQuery(fixture.app);
          assert visible(fixture.app.getView(), HomePanel.class);
          assert fixture.app.getTopBar().getSelectedTab().equals("HOME");
        } catch (Exception e) {
          throw new AssertionError(e);
        }
      });
      fixture.repository.release.countDown();
      assert fixture.repository.finished.await(5, TimeUnit.SECONDS);
      SwingUtilities.invokeAndWait(() -> {
        HomePanel home = (HomePanel) java.util.Arrays.stream(fixture.app.getView().getComponents())
            .filter(HomePanel.class::isInstance).findFirst().orElseThrow();
        assert labels(home).contains("다른펫") : "이전 사용자의 조회 결과가 적용되었습니다.";
        assert !labels(home).contains("비동기펫");
      });
    } finally {
      fixture.repository.release.countDown();
    }
  }

  private static void checkFailureAndRetry() throws Exception {
    Fixture fixture = create(true);
    try {
      SwingUtilities.invokeAndWait(() -> fixture.app.getTopBar().getTab("HOME").doClick());
      assert fixture.repository.entered.await(5, TimeUnit.SECONDS);
      fixture.repository.release.countDown();
      SwingUtilities.invokeAndWait(() -> {
        UiTestSupport.awaitQuery(fixture.app);
        JButton retry = findButton(fixture.app.getView(), "다시 불러오기");
        assert retry != null : "실패 후 재시도 버튼이 필요합니다.";
        retry.doClick();
        UiTestSupport.awaitQuery(fixture.app);
        assert visible(fixture.app.getView(), HomePanel.class);
      });
      assert fixture.repository.reads.get() == 2 : "재시도는 기록 파일을 새로 읽어야 합니다.";
    } finally {
      fixture.repository.release.countDown();
    }
  }

  private static Fixture create(boolean fail) throws Exception {
    Fixture[] result = new Fixture[1];
    SwingUtilities.invokeAndWait(() -> {
      try {
        Path save = Files.createTempDirectory("quizpet-async-query-");
        AppController app = new AppController(save);
        var first = app.createUser("비동기조회");
        app.createPet("비동기펫", "DUCK");
        var second = app.createUser("다른사용자");
        app.createPet("다른펫", "DUCK");
        app.selectUser(first.getUserId());
        BlockingRepository repository = new BlockingRepository(save.resolve("record.txt"), fail);
        Field records = AppController.class.getDeclaredField("records");
        records.setAccessible(true);
        Field source = RecordService.class.getDeclaredField("recordRepository");
        source.setAccessible(true);
        source.set(records.get(app), repository);
        result[0] = new Fixture(app, repository, second.getUserId());
      } catch (Exception e) {
        throw new AssertionError(e);
      }
    });
    return result[0];
  }

  private record Fixture(AppController app, BlockingRepository repository, String secondUserId) { }

  private static final class BlockingRepository extends RecordRepository {
    final CountDownLatch entered = new CountDownLatch(1);
    final CountDownLatch release = new CountDownLatch(1);
    final CountDownLatch finished = new CountDownLatch(1);
    final AtomicInteger reads = new AtomicInteger();
    final boolean fail;

    BlockingRepository(Path path, boolean fail) {
      super(path);
      this.fail = fail;
    }

    @Override
    public List<LearningRecord> findAll() throws IOException {
      assert !SwingUtilities.isEventDispatchThread() : "기록 파일을 EDT에서 읽었습니다.";
      if (reads.incrementAndGet() == 1) {
        entered.countDown();
        try {
          boolean released = false;
          while (!released) {
            try {
              released = release.await(5, TimeUnit.SECONDS);
              assert released : "테스트의 조회 대기가 해제되지 않았습니다.";
            } catch (InterruptedException ignored) {
              // 취소를 즉시 반영하지 못하는 파일 조회도 결과 적용을 막아야 합니다.
            }
          }
          if (fail) throw new IOException("의도한 조회 실패");
          return super.findAll();
        } finally {
          finished.countDown();
        }
      }
      return super.findAll();
    }
  }

  private static JList<?> findList(Component root) {
    if (!root.isVisible()) return null;
    if (root instanceof JList<?> list) return list;
    if (root instanceof Container container) {
      for (Component child : container.getComponents()) {
        JList<?> found = findList(child);
        if (found != null) return found;
      }
    }
    return null;
  }

  private static String labels(Component root) {
    String result = root instanceof javax.swing.JLabel label ? label.getText() : "";
    if (root instanceof Container container) {
      for (Component child : container.getComponents()) result += labels(child);
    }
    return result;
  }

  private static boolean visible(Component root, Class<?> type) {
    if (!root.isVisible()) return false;
    if (type.isInstance(root)) return true;
    if (root instanceof Container container) {
      for (Component child : container.getComponents()) if (visible(child, type)) return true;
    }
    return false;
  }

  private static JButton findButton(Component root, String text) {
    if (!root.isVisible()) return null;
    if (root instanceof JButton button && text.equals(button.getText())) return button;
    if (root instanceof Container container) {
      for (Component child : container.getComponents()) {
        JButton found = findButton(child, text);
        if (found != null) return found;
      }
    }
    return null;
  }
}

package main.java.com.quizpet.ui;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import javax.swing.SwingUtilities;
import main.java.com.quizpet.model.Category;
import main.java.com.quizpet.model.LearningRecord;
import main.java.com.quizpet.repository.RecordRepository;
import main.java.com.quizpet.service.RecordService;
import main.java.com.quizpet.ui.screen.HomePanel;

public final class RecordQueryReuseTest {
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      try {
        Path save = Files.createTempDirectory("quizpet-record-query-");
        AppController app = new AppController(save);
        String userId = app.createUser("조회사용자").getUserId();
        app.createPet("조회펫", "DUCK");
        CountingRepository repository = new CountingRepository(save.resolve("record.txt"));
        Field records = AppController.class.getDeclaredField("records");
        records.setAccessible(true);
        Field source = RecordService.class.getDeclaredField("recordRepository");
        source.setAccessible(true);
        source.set(records.get(app), repository);

        repository.save(new LearningRecord("R1", userId, "Q-SCI-001", "S1", "O", false, 0,
            LocalDateTime.of(2026, 11, 29, 12, 0)));
        assertSingleRead(repository, app::showHome, "홈");
        assertSingleRead(repository, () -> app.showHistory(null), "전체 기록");
        assertSingleRead(repository, () -> app.showHistory("SCIENCE"), "분야별 기록");

        repository.save(new LearningRecord("R2", userId, "Q-SCI-001", "S2", "X", true, 10,
            LocalDateTime.of(2026, 11, 29, 12, 1)));
        assertSingleRead(repository, app::showHome, "기록 추가 후 홈");
        HomePanel home = (HomePanel) Arrays.stream(app.getView().getComponents())
            .filter(HomePanel.class::isInstance).findFirst().orElseThrow();
        assert home.getProgressCard(Category.SCIENCE).getCaptionText().equals("50% · 2문제")
            : "다음 조회에는 새 기록을 반영해야 합니다.";

        // 다음 조회는 이전 목록을 캐시하지 않고 실제 파일을 다시 검증해야 합니다.
        Files.writeString(save.resolve("record.txt"), "broken\n");
        try {
          app.showHome();
          throw new AssertionError("변경된 기록 파일의 손상을 감지해야 합니다.");
        } catch (IOException expected) {
          assert expected.getMessage().contains("record.txt");
        }
      } catch (Exception e) {
        throw new AssertionError(e);
      }
    });
    System.out.println("Record query reuse checks passed");
  }

  private static void assertSingleRead(CountingRepository repository, Action action, String screen)
      throws IOException {
    repository.reads = 0;
    action.run();
    assert repository.reads == 1 : screen + " 기록 파일 조회 횟수: " + repository.reads;
  }

  private static final class CountingRepository extends RecordRepository {
    private int reads;

    CountingRepository(Path path) {
      super(path);
    }

    @Override
    public List<LearningRecord> findAll() throws IOException {
      reads++;
      return super.findAll();
    }
  }

  @FunctionalInterface
  private interface Action {
    void run() throws IOException;
  }
}

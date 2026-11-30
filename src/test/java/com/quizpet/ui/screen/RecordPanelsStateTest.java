package main.java.com.quizpet.ui.screen;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import main.java.com.quizpet.model.LearningRecord;
import main.java.com.quizpet.repository.RecordRepository;
import main.java.com.quizpet.ui.AppController;
import main.java.com.quizpet.ui.screen.HistoryPanel.HistoryView;
import main.java.com.quizpet.ui.screen.HistoryPanel.WrongNoteView;

public final class RecordPanelsStateTest {
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      checkIndependentFilters();
      try {
        checkRecentLimit();
      } catch (Exception e) {
        throw new AssertionError(e);
      }
    });
    System.out.println("Record panel state checks passed");
  }

  private static void checkIndependentFilters() {
    HistoryPanel panel = new HistoryPanel();
    AtomicReference<String> recordFilter = new AtomicReference<>();
    AtomicReference<String> wrongFilter = new AtomicReference<>();
    panel.setOnCategoryChanged(recordFilter::set);
    panel.setOnWrongNoteCategoryChanged(wrongFilter::set);
    panel.showWrongNote(new WrongNoteView("SPORTS", 1, 0, List.of(
        new WrongNoteView.WrongItem("Q1", "스포츠", "문제", "X", "O", "해설"))));
    find(panel, JCheckBox.class).get(0).doClick();
    assert panel.isNeedsReviewOnly();
    panel.showHistoryError("기록 조회 실패");
    panel.showHistory(new HistoryView("SCIENCE", 0, 0, 0, List.of(), List.of()));
    find(panel, JToggleButton.class).stream().filter(b -> b.getText().equals("역사"))
        .findFirst().orElseThrow().doClick();
    assert recordFilter.get().equals("HISTORY");
    assert wrongFilter.get() == null : "기록 필터 변경이 오답 필터 이벤트를 발생시켰습니다.";
    assert panel.getWrongCategoryId().equals("SPORTS");
    assert panel.isNeedsReviewOnly() : "기록 조회가 오답 필터 상태를 초기화했습니다.";
    panel.showWrongNoteError("오답 조회 실패");
    assert panel.getWrongCategoryId().equals("SPORTS") && panel.isNeedsReviewOnly();
    panel.clearWrongNote();
    assert panel.getWrongCategoryId() == null && !panel.isNeedsReviewOnly();
  }

  private static void checkRecentLimit() throws Exception {
    var save = Files.createTempDirectory("quizpet-recent-limit-");
    AppController app = new AppController(save);
    var user = app.createUser("최근기록");
    app.createPet("기록펫", "DUCK");
    var repository = new RecordRepository(save.resolve("record.txt"));
    var time = LocalDateTime.of(2026, 11, 30, 12, 0);
    for (int i = 0; i < 21; i++) {
      repository.save(new LearningRecord("R" + i, user.getUserId(), "Q-SCI-001", "S" + i,
          "답안" + i, false, 0, time.plusSeconds(i)));
    }
    app.showHistory(null);
    JTable table = find(app.getView(), JTable.class).get(0);
    assert table.getRowCount() == 20;
    assert table.getValueAt(0, 3).equals("답안20");
    assert table.getValueAt(19, 3).equals("답안1");
    assert find(app.getView(), JLabel.class).stream().anyMatch(label -> label.getText().equals("최근 20건 · 최신순"));
    JLabel total = find(app.getView(), JLabel.class).stream()
        .filter(label -> "총 학습 횟수".equals(label.getAccessibleContext().getAccessibleName())
            && label.getFont().getSize() >= 26)
        .findFirst().orElseThrow();
    assert total.getText().equals("21") : "누적 통계는 최근 20건으로 제한하면 안 됩니다.";
  }

  private static <T> List<T> find(Component root, Class<T> type) {
    List<T> result = new ArrayList<>();
    if (!root.isVisible()) return result;
    if (type.isInstance(root)) result.add(type.cast(root));
    if (root instanceof Container container) {
      for (Component child : container.getComponents()) result.addAll(find(child, type));
    }
    return result;
  }
}

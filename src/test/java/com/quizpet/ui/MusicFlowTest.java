package main.java.com.quizpet.ui;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import main.java.com.quizpet.audio.MusicTrack;
import main.java.com.quizpet.model.Category;

public final class MusicFlowTest {
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      try {
        AppController app = new AppController(Files.createTempDirectory("quizpet-music-"));
        List<MusicTrack> tracks = new ArrayList<>();
        app.setOnMusic(tracks::add);
        assert last(tracks) == MusicTrack.MENU;
        app.createUser("음악테스트");
        app.createPet("음악펫", "DUCK");
        app.showCategories();
        assert last(tracks) == MusicTrack.STUDY;
        app.selectCategory(Category.values()[0].getCategoryId());
        var session = app.startQuiz();
        assert last(tracks) == MusicTrack.QUIZ;
        while (!session.isFinished()) {
          app.submitAnswer(session.getCurrentQuestion().getAnswer());
          assert last(tracks) == MusicTrack.QUIZ;
          app.nextQuestion();
        }
        assert last(tracks) == MusicTrack.RESULT;
        app.showBossBattle();
        assert last(tracks) == MusicTrack.BOSS_SELECT;
        app.showHistory(null);
        assert last(tracks) == MusicTrack.STUDY;
        app.showHome();
        assert last(tracks) == MusicTrack.MENU;
      } catch (Exception e) { throw new AssertionError(e); }
    });
    System.out.println("MusicFlow checks passed");
  }
  private static MusicTrack last(List<MusicTrack> tracks) { return tracks.get(tracks.size() - 1); }
}

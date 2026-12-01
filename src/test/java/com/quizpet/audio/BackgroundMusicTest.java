package main.java.com.quizpet.audio;

import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import javax.swing.SwingUtilities;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;

public final class BackgroundMusicTest {
  public static void main(String[] args) throws Exception {
    QueueExecutor worker = new QueueExecutor();
    List<String> events = new ArrayList<>();
    BackgroundMusic music = new BackgroundMusic(worker, track -> clip(track, events));
    music.play(MusicTrack.MENU);
    music.play(MusicTrack.MENU);
    worker.drain();
    assert events.equals(List.of("MENU:loop")) : events;
    music.play(MusicTrack.MENU);
    worker.drain();
    assert events.equals(List.of("MENU:loop")) : events;
    music.play(MusicTrack.STUDY);
    music.play(MusicTrack.QUIZ);
    worker.drain();
    assert events.equals(List.of("MENU:loop", "MENU:stop", "MENU:close", "QUIZ:loop")) : events;
    music.setMuted(true);
    worker.drain();
    music.play(MusicTrack.BATTLE);
    worker.drain();
    assert !events.contains("BATTLE:loop");
    music.setMuted(false);
    worker.drain();
    assert events.get(events.size() - 1).equals("BATTLE:loop");
    music.close();
    music.close();
    music.play(MusicTrack.MENU);
    music.setMuted(false);
    worker.drain();
    assert events.get(events.size() - 1).equals("BATTLE:close");
    assert worker.isShutdown();

    // A slow device open must never start an obsolete track.
    QueueExecutor slowWorker = new QueueExecutor();
    List<String> slowEvents = new ArrayList<>();
    BackgroundMusic[] slow = new BackgroundMusic[1];
    slow[0] = new BackgroundMusic(slowWorker, track -> {
      if (track == MusicTrack.MENU) slow[0].play(MusicTrack.VICTORY);
      return clip(track, slowEvents);
    });
    slow[0].play(MusicTrack.MENU);
    slowWorker.drain();
    assert !slowEvents.contains("MENU:loop") : slowEvents;
    assert slowEvents.contains("MENU:close");
    assert slowEvents.contains("VICTORY:loop");
    slow[0].close();
    slowWorker.drain();

    QueueExecutor closingWorker = new QueueExecutor();
    List<String> closingEvents = new ArrayList<>();
    BackgroundMusic[] closing = new BackgroundMusic[1];
    closing[0] = new BackgroundMusic(closingWorker, track -> {
      closing[0].close();
      return clip(track, closingEvents);
    });
    closing[0].play(MusicTrack.MENU);
    closingWorker.drain();
    assert !closingEvents.contains("MENU:loop");
    assert closingEvents.contains("MENU:close");

    QueueExecutor failingWorker = new QueueExecutor();
    BackgroundMusic failing = new BackgroundMusic(failingWorker, track -> {
      throw new IllegalArgumentException("test: no audio device");
    });
    failing.play(MusicTrack.MENU);
    failingWorker.drain();
    failing.setMuted(true);
    failing.close();
    failingWorker.drain();

    var asyncWorker = Executors.newSingleThreadExecutor();
    var opening = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var asyncEvents = new CopyOnWriteArrayList<String>();
    BackgroundMusic async = new BackgroundMusic(asyncWorker, track -> {
      assert !SwingUtilities.isEventDispatchThread() : "Device open must stay off the EDT";
      if (track == MusicTrack.MENU) {
        opening.countDown();
        if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError("open timed out");
      }
      return clip(track, asyncEvents);
    });
    try {
      SwingUtilities.invokeAndWait(() -> async.play(MusicTrack.MENU));
      assert opening.await(5, TimeUnit.SECONDS);
      SwingUtilities.invokeAndWait(() -> async.play(MusicTrack.QUIZ));
      release.countDown();
      asyncWorker.submit(() -> { }).get(5, TimeUnit.SECONDS);
      assert !asyncEvents.contains("MENU:loop") : asyncEvents;
      assert asyncEvents.contains("MENU:close");
      assert asyncEvents.contains("QUIZ:loop");
    } finally {
      release.countDown();
      async.close();
      assert asyncWorker.awaitTermination(5, TimeUnit.SECONDS);
    }
    assert asyncEvents.get(asyncEvents.size() - 1).equals("QUIZ:close");

    for (MusicTrack track : MusicTrack.values()) {
      var resource = BackgroundMusicTest.class.getResource(track.resource());
      assert resource != null : track;
      try (var audio = AudioSystem.getAudioInputStream(resource)) {
        assert audio.getFrameLength() > audio.getFormat().getFrameRate() * 5 : track;
        assert audio.getFormat().getChannels() == 1;
        assert audio.getFormat().getSampleSizeInBits() == 16;
      }
    }
    assert MusicTrack.forScreen("START") == MusicTrack.MENU;
    assert MusicTrack.forScreen("PET_CREATE") == MusicTrack.MENU;
    assert MusicTrack.forScreen("HOME") == MusicTrack.MENU;
    for (String screen : List.of("CATEGORY", "LEARNING", "HISTORY"))
      assert MusicTrack.forScreen(screen) == MusicTrack.STUDY;
    assert MusicTrack.forScreen("QUIZ") == MusicTrack.QUIZ;
    assert MusicTrack.forScreen("ANSWER_FEEDBACK") == MusicTrack.QUIZ;
    assert MusicTrack.forScreen("QUIZ_RESULT") == MusicTrack.RESULT;
    assert MusicTrack.forScreen("BOSS_BATTLE") == MusicTrack.BOSS_SELECT;
    assert MusicTrack.forScreen("LOADING") == null;
    System.out.println("BackgroundMusic checks passed");
  }

  private static Clip clip(MusicTrack track, List<String> events) {
    return (Clip) Proxy.newProxyInstance(Clip.class.getClassLoader(), new Class<?>[]{Clip.class},
        (proxy, method, args) -> {
          events.add(track + ":" + method.getName());
          return null;
        });
  }

  private static final class QueueExecutor extends AbstractExecutorService {
    private final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
    private boolean shutdown;
    public void execute(Runnable task) { assert !shutdown; tasks.add(task); }
    void drain() { while (!tasks.isEmpty()) tasks.remove().run(); }
    public void shutdown() { shutdown = true; }
    public List<Runnable> shutdownNow() { shutdown(); return List.of(); }
    public boolean isShutdown() { return shutdown; }
    public boolean isTerminated() { return shutdown && tasks.isEmpty(); }
    public boolean awaitTermination(long timeout, TimeUnit unit) { return isTerminated(); }
  }
}

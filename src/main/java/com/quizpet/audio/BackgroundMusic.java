package main.java.com.quizpet.audio;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.Clip;
import main.java.com.quizpet.ui.UiStyle;

/** Owns one looping clip; all device operations run on a single background thread. */
public final class BackgroundMusic implements AutoCloseable {
  @FunctionalInterface
  interface Loader {
    Clip open(MusicTrack track) throws Exception;
  }

  private final ExecutorService worker;
  private final Loader loader;
  private MusicTrack requested;
  private boolean muted;
  private boolean closed;
  private long version;
  private Clip playing;

  public BackgroundMusic() {
    this(Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "quizpet-bgm");
      // Let queued clip cleanup finish after the last window is disposed.
      thread.setDaemon(false);
      return thread;
    }), BackgroundMusic::openClip);
  }

  BackgroundMusic(ExecutorService worker, Loader loader) {
    this.worker = worker;
    this.loader = loader;
  }

  public synchronized void play(MusicTrack track) {
    Objects.requireNonNull(track, "track");
    if (closed || requested == track) return;
    requested = track;
    schedule();
  }

  public synchronized void setMuted(boolean muted) {
    if (closed || this.muted == muted) return;
    this.muted = muted;
    schedule();
  }

  private void schedule() {
    long requestVersion = ++version;
    worker.execute(() -> replace(requestVersion));
  }

  private void replace(long requestVersion) {
    MusicTrack track;
    synchronized (this) {
      if (closed || requestVersion != version) return;
      track = muted ? null : requested;
    }
    stop();
    if (track == null) return;
    Clip opened = null;
    try {
      opened = loader.open(track);
      synchronized (this) {
        if (closed || requestVersion != version) return;
        opened.loop(Clip.LOOP_CONTINUOUSLY);
        playing = opened;
        opened = null;
      }
    } catch (Exception e) {
      System.getLogger(BackgroundMusic.class.getName()).log(
          System.Logger.Level.WARNING, "배경음악을 재생할 수 없습니다: " + track, e);
    } finally {
      if (opened != null) opened.close();
    }
  }

  private void stop() {
    if (playing != null) {
      try {
        playing.stop();
      } finally {
        playing.close();
        playing = null;
      }
    }
  }

  @Override
  public synchronized void close() {
    if (closed) return;
    closed = true;
    version++;
    worker.execute(this::stop);
    worker.shutdown();
  }

  static AudioInputStream openAudio(MusicTrack track) throws Exception {
    var resource = UiStyle.resource(track.resource());
    if (resource == null) throw new IOException("음원 없음: " + track.resource());
    return AudioSystem.getAudioInputStream(resource);
  }

  private static Clip openClip(MusicTrack track) throws Exception {
    Clip clip = AudioSystem.getClip();
    try (var audio = openAudio(track)) {
      clip.open(audio);
      return clip;
    } catch (Exception e) {
      clip.close();
      throw e;
    }
  }
}

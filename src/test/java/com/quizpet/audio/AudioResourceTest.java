package main.java.com.quizpet.audio;

import java.net.URL;
import java.net.URLClassLoader;
import javax.sound.sampled.AudioInputStream;

/** Also run with only build/test-classes on the classpath to cover terminal launches. */
public final class AudioResourceTest {
  public static void main(String[] args) throws Exception {
    for (MusicTrack track : MusicTrack.values()) {
      try (var audio = BackgroundMusic.openAudio(track)) {
        assert audio.getFrameLength() > 0 : track;
        assert audio.getFormat().getSampleSizeInBits() == 16 : track;
      }
    }
    // Simulate a launcher that supplies Java classes but omits audio resources.
    URL classes = BackgroundMusic.class.getProtectionDomain().getCodeSource().getLocation();
    try (var loader = new URLClassLoader(new URL[]{classes}, ClassLoader.getPlatformClassLoader()) {
      @Override public URL getResource(String name) {
        return name.startsWith("audio/") ? null : super.getResource(name);
      }
    }) {
      Class<?> trackType = loader.loadClass(MusicTrack.class.getName());
      Class<?> musicType = loader.loadClass(BackgroundMusic.class.getName());
      var openAudio = musicType.getDeclaredMethod("openAudio", trackType);
      openAudio.setAccessible(true);
      for (Object track : trackType.getEnumConstants()) {
        try (var audio = (AudioInputStream) openAudio.invoke(null, track)) {
          assert audio.getFrameLength() > 0 : track;
        }
      }
    }
    System.out.println("AudioResource checks passed");
  }
}

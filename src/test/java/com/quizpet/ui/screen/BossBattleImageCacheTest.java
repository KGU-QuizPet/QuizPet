package main.java.com.quizpet.ui.screen;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import main.java.com.quizpet.model.Pet;
import main.java.com.quizpet.model.PetAppearance;
import main.java.com.quizpet.service.BattleService;

public final class BossBattleImageCacheTest {
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      try {
        checkImages();
        checkRepeatedTurns();
      } catch (Exception error) {
        throw new AssertionError(error);
      }
    });
    System.out.println("Boss battle image cache checks passed");
  }

  private static void checkImages() throws Exception {
    String boss = BattleService.BOSSES.get(0).imagePath();
    Image original = (Image) call("load", new Class<?>[] {String.class}, boss);
    assert original != null;
    ImageIcon first = icon(boss, 330, 285);
    assert first == icon(boss, 330, 285) : "Repeated states must reuse the scaled icon";
    ImageIcon small = icon(boss, 150, 140);
    assert small != first && small == icon(boss, 150, 140);
    assert original == call("load", new Class<?>[] {String.class}, boss)
        : "Different sizes must reuse the original image";

    Path resource = Files.createTempFile(Path.of("src/main/resources"), "boss-cache-test-", ".png");
    String path = resource.getFileName().toString();
    try {
      ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_ARGB), "png", resource.toFile());
      ImageIcon wide = icon(path, 30, 30);
      assert wide.getIconWidth() == 30 && wide.getIconHeight() == 15 : "Keep image aspect ratio";
      Files.delete(resource);
      assert icon(path, 30, 30) == wide : "Loaded icons must survive source removal";
      ImageIcon anotherSize = icon(path, 20, 30);
      assert anotherSize != null && anotherSize.getIconWidth() == 20 && anotherSize.getIconHeight() == 10
          : "A new size must scale the cached original without reloading";
    } finally {
      Files.deleteIfExists(resource);
    }

    checkFailedImage(false);
    checkFailedImage(true);
  }

  private static void checkFailedImage(boolean unreadable) throws Exception {
    Path resource = Files.createTempFile(Path.of("src/main/resources"), "boss-cache-failure-", ".png");
    String path = resource.getFileName().toString();
    try {
      if (!unreadable) Files.delete(resource);
      assert icon(path, 330, 285) == null : "Missing or unreadable images use the text fallback";
      ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_ARGB), "png", resource.toFile());
      assert icon(path, 330, 285) == null : "Cache failed scaled lookups";
      assert icon(path, 150, 140) == null : "Cache failed original lookups across sizes";
    } finally {
      Files.deleteIfExists(resource);
    }
  }

  private static void checkRepeatedTurns() throws Exception {
    BossBattlePanel panel = new BossBattlePanel();
    panel.showBattle(new Pet("cache-pet", "cache-user", "캐시펫", PetAppearance.DUCK));
    try {
      Method select = BossBattlePanel.class.getDeclaredMethod("selectBoss", int.class);
      select.setAccessible(true);
      select.invoke(panel, 0);
      Method next = BossBattlePanel.class.getDeclaredMethod("nextTurn");
      next.setAccessible(true);
      next.invoke(panel);
      Object bossHurt = label(panel, "bossImage").getIcon();
      Object petFocus = label(panel, "petImage").getIcon();
      next.invoke(panel);
      next.invoke(panel);
      assert label(panel, "bossImage").getIcon() == bossHurt;
      assert label(panel, "petImage").getIcon() == petFocus;
    } finally {
      panel.stopBattle();
    }
  }

  private static JLabel label(BossBattlePanel panel, String name) throws Exception {
    Field field = BossBattlePanel.class.getDeclaredField(name);
    field.setAccessible(true);
    return (JLabel) field.get(panel);
  }

  private static ImageIcon icon(String path, int width, int height) throws Exception {
    return (ImageIcon) call("icon", new Class<?>[] {String.class, int.class, int.class}, path, width, height);
  }

  private static Object call(String name, Class<?>[] types, Object... args) throws Exception {
    Method method = BossBattlePanel.class.getDeclaredMethod(name, types);
    method.setAccessible(true);
    return method.invoke(null, args);
  }
}

package main.java.com.quizpet.ui.screen;

import java.awt.Component;
import java.awt.Color;
import main.java.com.quizpet.ui.UiStyle;
import main.java.com.quizpet.ui.component.GameButton;
import main.java.com.quizpet.ui.component.GameButton.Variant;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.KeyboardFocusManager;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;

public final class RecordButtonTest {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            KeyboardFocusManager previous = KeyboardFocusManager.getCurrentKeyboardFocusManager();
            TestFocusManager focus = new TestFocusManager();
            KeyboardFocusManager.setCurrentKeyboardFocusManager(focus);
            try {
                for (Variant variant : Variant.values()) {
                    GameButton button = new GameButton("확인", variant, 52);
                    assert button.getPreferredSize().height == 52;
                    focus.focus(null);
                    BufferedImage normal = paint(button);
                    Color expected = switch (variant) {
                        case PRIMARY -> UiStyle.BRAND;
                        case DARK -> UiStyle.TEXT;
                        case GHOST -> UiStyle.SURFACE;
                    };
                    assert normal.getRGB(20, 15) == expected.getRGB() : "variant face palette";
                    button.getModel().setRollover(true);
                    BufferedImage hover = paint(button);
                    assert different(normal, hover) : "hover must change face";
                    button.getModel().setPressed(true);
                    BufferedImage pressed = paint(button);
                    assert pressed.getRGB(80, 1) == 0 : "pressed face must move down";
                    assert different(normal, pressed);
                    button.getModel().setPressed(false);
                    button.getModel().setRollover(false);
                    focus.focus(button);
                    assert button.hasFocus();
                    assert different(normal, paint(button)) : "each variant must show keyboard focus";
                    button.setEnabled(false);
                    BufferedImage disabled = paint(button);
                    assert disabled.getRGB(20, 15) == new Color(0xEFE6D6).getRGB();
                    focus.focus(null);
                    assert !different(disabled, paint(button)) : "disabled buttons must not show focus";
                    int[] clicks = {0};
                    button.addActionListener(e -> clicks[0]++);
                    button.doClick(0);
                    assert clicks[0] == 0;
                    button.setEnabled(true);
                    button.doClick(0);
                    assert clicks[0] == 1;
                }
                assert new GameButton("확인", Variant.PRIMARY, 60).getPreferredSize().height == 60;
                GameButton legacy = new GameButton("기존", Color.WHITE, UiStyle.TEXT, Color.YELLOW);
                assert paint(legacy).getRGB(20, 15) == Color.WHITE.getRGB();
                legacy.getModel().setRollover(true);
                assert paint(legacy).getRGB(20, 15) == Color.YELLOW.getRGB();
                legacy.setPalette(Color.BLUE, Color.WHITE, Color.RED);
                assert paint(legacy).getRGB(20, 15) == Color.RED.getRGB();
                legacy.getModel().setRollover(false);
                assert paint(legacy).getRGB(20, 15) == Color.BLUE.getRGB();
                legacy.setEnabled(false);
                assert paint(legacy).getRGB(20, 15) == new Color(0xD8D3C8).getRGB();
                RecordUi.Segment segment = new RecordUi.Segment();
                segment.setOptions(List.of(new HistoryPanel.CategoryOption("all", "전체"),
                        new HistoryPanel.CategoryOption("science", "과학")));
                AbstractButton button = (AbstractButton) segment.getComponent(1);
                for (boolean selected : new boolean[] {false, true}) {
                    button.setSelected(selected);
                    focus.focus(null);
                    BufferedImage normal = paint(button);
                    focus.focus(button);
                    assert button.hasFocus() : "test focus owner must be active";
                    BufferedImage focused = paint(button);
                    assert different(normal, focused) : "category button must show keyboard focus, including selected state";
                    assert button.isSelected() == selected : "focus must not change category selection";
                }
            } finally {
                KeyboardFocusManager.setCurrentKeyboardFocusManager(previous);
            }
        });
        System.out.println("Record button checks passed");
    }

    private static final class TestFocusManager extends DefaultKeyboardFocusManager {
        void focus(Component component) { setGlobalFocusOwner(component); }
    }

    private static BufferedImage paint(AbstractButton button) {
        button.setSize(180, 52);
        BufferedImage image = new BufferedImage(180, 52, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        button.paint(graphics);
        graphics.dispose();
        return image;
    }

    private static boolean different(BufferedImage first, BufferedImage second) {
        for (int y = 0; y < first.getHeight(); y++) {
            for (int x = 0; x < first.getWidth(); x++) {
                if (first.getRGB(x, y) != second.getRGB(x, y)) return true;
            }
        }
        return false;
    }
}

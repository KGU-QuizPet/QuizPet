package main.java.com.quizpet.ui.component;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JButton;
import main.java.com.quizpet.ui.UiStyle;

public final class GameButton extends JButton {
  public enum Variant { PRIMARY, DARK, GHOST }

  private Variant variant;
  private int height;
  private Color bg;
  private Color hoverBg;

  public GameButton(String text, Color bg, Color fg, Color hoverBg) {
    super(text);
    this.bg = bg;
    this.hoverBg = hoverBg;
    setFont(UiStyle.BODY_FONT.deriveFont(Font.BOLD, 14f));
    setForeground(fg);
    setFocusPainted(false);
    setContentAreaFilled(false);
    setBorderPainted(false);
    setOpaque(false);
    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
  }

  public GameButton(String text, Variant variant, int height) {
    this(text, UiStyle.SURFACE, UiStyle.TEXT, UiStyle.SURFACE);
    this.variant = java.util.Objects.requireNonNull(variant);
    this.height = height;
    setFont(height >= 56 ? UiStyle.BODY_FONT.deriveFont(Font.BOLD, 17f)
        : UiStyle.BODY_FONT.deriveFont(Font.BOLD));
  }

  @Override public Dimension getPreferredSize() {
    if (variant == null) return super.getPreferredSize();
    FontMetrics metrics = getFontMetrics(getFont());
    return new Dimension(metrics.stringWidth(getText()) + (height >= 56 ? 68 : 48), height);
  }

  public void setPalette(Color bg, Color fg, Color hoverBg) {
    this.bg = bg;
    this.hoverBg = hoverBg;
    setForeground(fg);
    repaint();
  }

  @Override protected void paintComponent(Graphics g) {
    if (variant != null) {
      paintShadowButton(g);
      return;
    }
    Graphics2D g2 = (Graphics2D) g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    Color fill;
    if (!isEnabled()) fill = new Color(0xD8D3C8);
    else if (getModel().isRollover() || getModel().isPressed()) fill = hoverBg;
    else fill = bg;
    g2.setColor(fill);
    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
    if (bg.equals(Color.WHITE) && isEnabled()) {
      g2.setColor(UiStyle.BORDER);
      g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
    }
    if (hasFocus()) {
      g2.setColor(UiStyle.TEXT);
      g2.setStroke(new BasicStroke(2));
      g2.drawRoundRect(4, 4, getWidth() - 9, getHeight() - 9, 10, 10);
    }
    g2.dispose();
    super.paintComponent(g);
  }

  private void paintShadowButton(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    Color face;
    Color lip;
    Color text;
    boolean enabled = isEnabled();
    if (!enabled) {
      face = new Color(0xEFE6D6);
      lip = new Color(0xE1D4BE);
      text = UiStyle.HINT;
    } else if (variant == Variant.PRIMARY) {
      face = UiStyle.BRAND;
      lip = new Color(0xD96F00);
      text = Color.WHITE;
    } else if (variant == Variant.DARK) {
      face = UiStyle.TEXT;
      lip = new Color(0x120E20);
      text = Color.WHITE;
    } else {
      face = UiStyle.SURFACE;
      lip = UiStyle.SHADOW;
      text = UiStyle.TEXT;
    }
    if (enabled && getModel().isRollover() && !getModel().isPressed()) {
      face = variant == Variant.GHOST ? new Color(0xFFFAF2) : face.brighter();
    }
    int w = getWidth() - 1;
    int h = getHeight() - 1 - 4;
    int lipHeight = enabled && getModel().isPressed() ? 1 : 4;
    int top = 4 - lipHeight;
    g2.setColor(lip);
    g2.fillRoundRect(0, 4, w, h, 14, 14);
    g2.setColor(face);
    g2.fillRoundRect(0, top, w, h, 14, 14);
    if (variant == Variant.GHOST && enabled) {
      g2.setColor(UiStyle.BORDER);
      g2.setStroke(new BasicStroke(2f));
      g2.drawRoundRect(1, top + 1, w - 2, h - 2, 14, 14);
    }
    if (enabled && hasFocus()) {
      g2.setColor(text);
      g2.setStroke(new BasicStroke(2f));
      g2.drawRoundRect(4, top + 4, w - 8, h - 8, 10, 10);
    }
    g2.setColor(text);
    g2.setFont(getFont());
    FontMetrics fm = g2.getFontMetrics();
    int x = (getWidth() - fm.stringWidth(getText())) / 2;
    int y = top + (h - fm.getHeight()) / 2 + fm.getAscent();
    g2.drawString(getText(), x, y);
    g2.dispose();
  }
}

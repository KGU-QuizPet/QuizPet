package main.java.com.quizpet.audio;

import java.util.Locale;

public enum MusicTrack {
  MENU, STUDY, QUIZ, RESULT, BOSS_SELECT, BATTLE, VICTORY, DEFEAT;

  public String resource() {
    return "/audio/" + name().toLowerCase(Locale.ROOT) + ".wav";
  }

  /** null means the current music continues while a query is loading. */
  public static MusicTrack forScreen(String screen) {
    return switch (screen) {
      case "START", "PET_CREATE", "HOME" -> MENU;
      case "CATEGORY", "LEARNING", "HISTORY" -> STUDY;
      case "QUIZ", "ANSWER_FEEDBACK" -> QUIZ;
      case "QUIZ_RESULT" -> RESULT;
      case "BOSS_BATTLE" -> BOSS_SELECT;
      default -> null;
    };
  }
}

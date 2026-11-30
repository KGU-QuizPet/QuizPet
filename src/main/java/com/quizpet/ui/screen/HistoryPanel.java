package main.java.com.quizpet.ui.screen;

import main.java.com.quizpet.model.Category;
import main.java.com.quizpet.model.LearningRecord;
import main.java.com.quizpet.model.Question;
import main.java.com.quizpet.service.StatisticsService.Statistics;

import javax.swing.JPanel;
import java.awt.CardLayout;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import main.java.com.quizpet.ui.screen.HistoryPanel.HistoryView;
import main.java.com.quizpet.ui.screen.HistoryPanel.WrongNoteView;
import main.java.com.quizpet.ui.screen.HistoryPanel.CategoryOption;
import static main.java.com.quizpet.ui.screen.RecordUi.*;
import static main.java.com.quizpet.ui.screen.RecordViewSupport.*;

public class HistoryPanel extends JPanel {
    public static final String SCREEN_NAME = "HISTORY";
    public static final int RECENT_LIMIT = 20;

    public record HistoryView(
            String selectedCategoryId,
            int totalSubmissions,
            double accuracyPercent,
            long totalXp,
            List<CategoryRate> categoryRates,
            List<RecordRow> recentRecords,
            Set<Category> unavailableCategories
    ) {
        public HistoryView {
            categoryRates = List.copyOf(categoryRates);
            recentRecords = List.copyOf(recentRecords);
            unavailableCategories = Set.copyOf(unavailableCategories);
        }

        public HistoryView(String selectedCategoryId, int totalSubmissions, double accuracyPercent,
                           long totalXp, List<CategoryRate> categoryRates, List<RecordRow> recentRecords) {
            this(selectedCategoryId, totalSubmissions, accuracyPercent, totalXp, categoryRates, recentRecords,
                    totalSubmissions > 0 && categoryRates.isEmpty() ? EnumSet.allOf(Category.class) : Set.of());
        }

        public boolean isEmpty() {
            return totalSubmissions == 0;
        }

        public static HistoryView of(Statistics selected, List<CategoryRate> categoryRates,
                                     List<RecordRow> recentRecords) {
            Objects.requireNonNull(selected, "Statistics가 null입니다.");
            return new HistoryView(selected.getCategoryId(), selected.getTotalAttempts(), selected.getAccuracy(),
                    selected.getTotalEarnedXp(), categoryRates, recentRecords);
        }

        public record CategoryRate(String categoryId, String categoryName, int submissions, double accuracyPercent) {
            public static CategoryRate of(Category category, int submissions, double accuracyPercent) {
                return new CategoryRate(category.getCategoryId(), category.getName(), submissions, accuracyPercent);
            }

            public static CategoryRate of(Category category, Statistics statistics) {
                return of(category, statistics.getTotalAttempts(), statistics.getAccuracy());
            }
        }

        public record RecordRow(LocalDateTime answeredAt, String categoryName, String prompt,
                                String myAnswer, boolean correct, int earnedXp) {
            public static RecordRow of(Question question, LocalDateTime answeredAt, String selectedAnswer,
                                       boolean correct, int earnedXp) {
                return new RecordRow(answeredAt, question.getCategory().getName(), question.getPrompt(),
                        answerText(question, selectedAnswer), correct, earnedXp);
            }

            public static RecordRow of(Question question, LearningRecord record) {
                return of(question, record.getAnsweredAt(), record.getSelectedAnswer(),
                        record.isCorrect(), record.getEarnedXp());
            }
        }
    }

    public record WrongNoteView(
            String selectedCategoryId,
            int submissions,
            double accuracyPercent,
            List<WrongItem> items, boolean queryView, boolean filtered
    ) {
        public WrongNoteView {
            items = List.copyOf(items);
        }

        public WrongNoteView(String categoryId, int submissions, double accuracy, List<WrongItem> items) {
            this(categoryId, submissions, accuracy, items, false, false);
        }

        public boolean isEmpty() {
            return items.isEmpty();
        }

        public record WrongItem(String questionId, String categoryName, String prompt,
                                String lastAnswer, String correctAnswer, String explanation,
                                int wrongCount, String status, LocalDateTime lastAnsweredAt, String details) {
            public WrongItem(String id, String category, String prompt, String answer, String correct, String explanation) {
                this(id, category, prompt, answer, correct, explanation, 0, "-", null, "");
            }
            public static WrongItem of(Question question, String lastAnswer) {
                return new WrongItem(question.getQuestionId(), question.getCategory().getName(),
                        question.getPrompt(), answerText(question, lastAnswer),
                        answerText(question, question.getAnswer()), question.getExplanation());
            }
        }
    }

    public record CategoryOption(String id, String name) {
        public static final CategoryOption ALL = new CategoryOption(null, "전체");

        public static List<CategoryOption> defaults() {
            List<CategoryOption> options = new ArrayList<>();
            options.add(ALL);
            for (Category category : Category.values()) {
                options.add(new CategoryOption(category.getCategoryId(), category.getName()));
            }
            return List.copyOf(options);
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static final String CARD_RECORD = "RECORD";
    private static final String CARD_WRONG_NOTE = "WRONG_NOTE";
    private final CardLayout pages = new CardLayout();
    private final RecordHistoryPanel records = new RecordHistoryPanel();
    private final WrongNotePanel wrongNotes = new WrongNotePanel();

    public HistoryPanel() {
        setLayout(pages);
        setBackground(BG);
        add(records, CARD_RECORD);
        add(wrongNotes, CARD_WRONG_NOTE);
        wrongNotes.setOnWrongNoteBack(this::showRecordPage);
        setCategories(CategoryOption.defaults());
        showRecordPage();
    }

    public void showHistory(HistoryView view) {
        showHistory(view, null);
    }

    public void showHistory(HistoryView view, Integer wrongCount) {
        records.showHistory(view, wrongCount);
        showRecordPage();
    }

    public void showHistoryError(String message) {
        records.showHistoryError(message);
        showRecordPage();
    }

    public void showWrongNote(WrongNoteView view) {
        wrongNotes.showWrongNote(view);
        pages.show(this, CARD_WRONG_NOTE);
    }

    public void showWrongNoteError(String message) {
        wrongNotes.showWrongNoteError(message);
        pages.show(this, CARD_WRONG_NOTE);
    }

    public void setCategories(List<CategoryOption> categories) {
        Objects.requireNonNull(categories, "분야 목록이 null입니다.");
        records.setCategories(categories);
        wrongNotes.setCategories(categories);
    }

    public void showRecordPage() {
        pages.show(this, CARD_RECORD);
    }

    public void setOnGoMain(Runnable action) {
        records.setOnGoMain(action);
        wrongNotes.setOnGoMain(action);
    }

    public void setReviewAvailability(Map<String, String> unavailableReasons) {
        wrongNotes.setReviewAvailability(unavailableReasons);
    }

    public void setWrongNeedsReviewOnly(boolean selected) {
        wrongNotes.setWrongNeedsReviewOnly(selected);
    }

    public boolean isNeedsReviewOnly() {
        return wrongNotes.isNeedsReviewOnly();
    }

    public String getWrongCategoryId() {
        return wrongNotes.getWrongCategoryId();
    }

    public void setWrongCategoryId(String categoryId) {
        wrongNotes.setWrongCategoryId(categoryId);
    }

    public void setOnWrongNoteRefresh(Runnable action) {
        wrongNotes.setOnWrongNoteRefresh(action);
    }

    public void setOnWrongNoteBack(Runnable action) {
        wrongNotes.setOnWrongNoteBack(action);
    }

    public void setReviewEnabled(boolean enabled) {
        wrongNotes.setReviewEnabled(enabled);
    }

    public void clearWrongNote() {
        wrongNotes.clearWrongNote();
    }

    public void setWrongNoteEnabled(boolean enabled) {
        records.setWrongNoteEnabled(enabled);
    }

    public void setOnCategoryChanged(Consumer<String> action) {
        records.setOnCategoryChanged(action);
    }

    public void setOnOpenWrongNote(Consumer<String> action) {
        records.setOnOpenWrongNote(action);
    }

    public void setOnWrongNoteCategoryChanged(Consumer<String> action) {
        wrongNotes.setOnWrongNoteCategoryChanged(action);
    }

    public void setOnReview(Consumer<List<String>> action) {
        wrongNotes.setOnReview(action);
    }
}

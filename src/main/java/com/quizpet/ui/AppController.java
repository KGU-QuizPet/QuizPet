package main.java.com.quizpet.ui;

import java.awt.BorderLayout;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import main.java.com.quizpet.audio.MusicTrack;
import main.java.com.quizpet.model.Category;
import main.java.com.quizpet.model.LearningContent;
import main.java.com.quizpet.model.LearningRecord;
import main.java.com.quizpet.model.Pet;
import main.java.com.quizpet.model.PetStats;
import main.java.com.quizpet.model.PetMood;
import main.java.com.quizpet.model.Question;
import main.java.com.quizpet.model.QuizSession;
import main.java.com.quizpet.model.User;
import main.java.com.quizpet.repository.*;
import main.java.com.quizpet.service.*;
import main.java.com.quizpet.ui.component.AnswerFeedbackPanel;
import main.java.com.quizpet.ui.component.PetStatusPanel;
import main.java.com.quizpet.ui.component.TopBar;
import main.java.com.quizpet.ui.screen.*;
import main.java.com.quizpet.ui.screen.HistoryPanel.HistoryView;

// 화면의 사용자·분야·세션 상태와 서비스 호출을 연결.
public final class AppController {
  private final ScreenManager screens = new ScreenManager();
  private Consumer<MusicTrack> onMusic = track -> { };
  private MusicTrack currentMusic = MusicTrack.MENU;
  private final UserService users;
  private final PetService pets;
  private final ProfileService profiles;
  private final LearningService learning;
  private final QuizService quizzes;
  private final QuestionRepository questions;
  private final RecordService records;
  private final StatisticsService statistics;
  private final RecordQuestionLookup recordQuestions;
  private final WrongAnswerService wrongAnswers;
  private final ReviewPreparationService reviewPreparation;
  private final SubmissionService submissions;
  private final StartPanel start = new StartPanel(screens);
  private final PetCreatePanel petCreate = new PetCreatePanel(screens);
  private final HomePanel home = new HomePanel(screens);
  private final CategoryPanel categories = new CategoryPanel(screens);
  private final LearningPanel cards = new LearningPanel(screens);
  private final QuizPanel quiz = new QuizPanel(screens);
  private final AnswerFeedbackPanel feedback = new AnswerFeedbackPanel();
  private final QuizResultPanel result = new QuizResultPanel();
  private final HistoryPanel history = new HistoryPanel();
  private final PetStatusPanel recordStatus = new PetStatusPanel();
  private final PetStatusPanel learningStatus = new PetStatusPanel();
  private String learningStatusUserId;
  private final BattleService battles = new BattleService();
  private final BossBattlePanel bossBattle = new BossBattlePanel();
  private final TopBar topBar = new TopBar();
  private final JPanel window = new JPanel(new BorderLayout());
  private final JTextArea queryMessage = new JTextArea();
  private final JButton queryRetry = UiStyle.button("다시 불러오기");
  private SwingWorker<?, ?> screenQuery;
  private long queryVersion;
  private String queryTarget;
  private Runnable retryQuery = () -> { };
  private User currentUser;
  private Category currentCategory;
  private QuizSession session;
  private int levelBefore;
  /** 퀴즈 시작 시점의 능력치입니다. 결과 화면 비교와 홈 성장 강조에 씁니다. */
  private Map<String, Integer> statsBefore;
  /** 결과 화면을 본 뒤 홈에서 한 번 보여 줄 성장 정보입니다(없으면 null). */
  private Growth pendingGrowth;
  private boolean feedbackCard;
  private boolean viewingWrongNote;
  private String pendingAnswer;
  private String wrongNoteUserId;
  private String reviewCategoryId;
  private boolean reviewNeedsReviewOnly;

  public AppController(Path saveDirectory) throws IOException {
    this(saveDirectory, Path.of("data/content"));
  }

  public AppController(Path saveDirectory, Path contentDirectory) throws IOException {
    UserRepository userRepository = new UserRepository(saveDirectory.resolve("user.txt"));
    PetRepository petRepository = new PetRepository(saveDirectory.resolve("pet.txt"));
    users = new UserService(userRepository);
    pets = new PetService(petRepository, userRepository);
    profiles = new ProfileService(userRepository, petRepository);
    ContentRepository contents = new ContentRepository(contentDirectory.resolve("content.txt"));
    learning = new LearningService(new CategoryRepository(contentDirectory.resolve("category.txt")), contents);
    questions = new QuestionRepository(contentDirectory.resolve("question.txt"));
    quizzes = new QuizService(questions);
    records = new RecordService(new RecordRepository(saveDirectory.resolve("record.txt")));
    recordQuestions = new RecordQuestionLookup(questions, contentDirectory.resolve("question-legacy.txt"));
    statistics = new StatisticsService(records, id -> recordQuestions.findById(id).map(Question::getCategory));
    wrongAnswers = new WrongAnswerService(records, recordQuestions);
    reviewPreparation = new ReviewPreparationService(wrongAnswers, questions);
    submissions = new SubmissionService(saveDirectory);
    registerScreens();
    connectActions();
    connectTopBar();
    showStart();
  }

  public void setOnMusic(Consumer<MusicTrack> action) {
    onMusic = Objects.requireNonNull(action);
    onMusic.accept(currentMusic);
  }

  private void updateMusic(MusicTrack track) {
    if (track == null || track == currentMusic) return;
    currentMusic = track;
    onMusic.accept(track);
  }

  public JPanel getView() {
    return screens.getContainer();
  }

  public JPanel getWindowContent() {
    return window;
  }

  public TopBar getTopBar() {
    return topBar;
  }

  private void connectTopBar() {
    window.add(topBar, BorderLayout.NORTH);
    learningStatus.setVisible(false);
    window.add(learningStatus, BorderLayout.WEST);
    window.add(screens.getContainer(), BorderLayout.CENTER);
    topBar.setOnChangeUser(() -> {
      run(() -> { if (confirmLeaveQuiz()) showStart(); });
    });
    topBar.setOnTab(tab -> {
      run(() -> {
        if (!confirmLeaveQuiz()) return;
        switch (tab) {
          case TopBar.TAB_HOME -> requestHome();
          case TopBar.TAB_LEARN -> showCategories();
          case TopBar.TAB_HISTORY -> requestHistory(null);
          case TopBar.TAB_WRONG_NOTE -> showWrongNote(null, false);
          case TopBar.TAB_BATTLE -> showBossBattle();
          default -> { }
        }
      });
      selectCurrentTab();
    });
    bossBattle.setOnMusic(this::updateMusic);
    screens.setOnShow(name -> {
      updateMusic(MusicTrack.forScreen(name));
      queryVersion++;
      if (screenQuery != null) {
        screenQuery.cancel(true);
        screenQuery = null;
      }
      if (!ScreenManager.BOSS_BATTLE.equals(name)) bossBattle.stopBattle();
      String target = ScreenManager.LOADING.equals(name) ? queryTarget : name;
      topBar.setVisible(!ScreenManager.START.equals(target) && !ScreenManager.PET_CREATE.equals(target));
      if (ScreenManager.CATEGORY.equals(name) || ScreenManager.LEARNING.equals(name)
          || ScreenManager.QUIZ.equals(name) || ScreenManager.QUIZ_RESULT.equals(name)) refreshLearningStatus(name);
      else learningStatus.setVisible(false);
      selectCurrentTab();
    });
  }

  /** FE2 전환에서도 같은 사이드바를 유지합니다. 조회 실패 시 이전 사용자 상태는 숨깁니다. */
  private void refreshLearningStatus(String screen) {
    try {
      requireUser();
      Pet pet = currentPet();
      if (!currentUser.getUserId().equals(learningStatusUserId)) {
        learningStatus.setMood(PetMood.IDLE, null);
        learningStatusUserId = currentUser.getUserId();
      }
      learningStatus.showPet(pet.getName(), pet.getSpriteKey(), pet.getLevel(), pet.getXpInLevel(),
          Pet.XP_PER_LEVEL, pet.getStats().getStrength(), pet.getStats().getIntelligence(),
          pet.getStats().getFocus(), pet.getStats().getWisdom());
      if (ScreenManager.QUIZ.equals(screen) && session != null) learningStatus.showSessionSummary(session);
      else {
        try {
          var overall = statistics.getOverallStatistics(currentUser.getUserId());
          learningStatus.showSummary(overall.getAccuracy(), overall.getTotalAttempts());
        } catch (IOException | RuntimeException unavailable) {
          learningStatus.hideSummary();
        }
      }
      learningStatus.showSituation(switch (screen) {
        case ScreenManager.CATEGORY -> PetStatusPanel.Situation.CATEGORY;
        case ScreenManager.LEARNING -> PetStatusPanel.Situation.LEARNING;
        case ScreenManager.QUIZ_RESULT -> pet.getLevel() > levelBefore
            ? PetStatusPanel.Situation.LEVEL_UP : PetStatusPanel.Situation.QUIZ_RESULT;
        default -> PetStatusPanel.Situation.QUIZ;
      });
      learningStatus.setVisible(true);
    } catch (IOException | RuntimeException unavailable) {
      learningStatus.setVisible(false);
      System.getLogger(AppController.class.getName()).log(System.Logger.Level.WARNING,
          "학습 사이드바를 불러오지 못했습니다: " + unavailable.getMessage());
    }
  }

  private void selectCurrentTab() {
    String screen = screens.getCurrent();
    if (ScreenManager.LOADING.equals(screen)) screen = queryTarget;
    boolean reviewing = session != null && session.isReview()
        && (ScreenManager.QUIZ.equals(screen) || ScreenManager.ANSWER_FEEDBACK.equals(screen)
            || ScreenManager.QUIZ_RESULT.equals(screen) || feedbackCard);
    topBar.select((ScreenManager.HISTORY.equals(screen) && viewingWrongNote) || reviewing
        ? TopBar.TAB_WRONG_NOTE : tabOf(screen));
  }

  static String tabOf(String screen) {
    if (screen == null) return null;
    return switch (screen) {
      case ScreenManager.HOME -> TopBar.TAB_HOME;
      case ScreenManager.CATEGORY, ScreenManager.LEARNING, ScreenManager.QUIZ,
          ScreenManager.ANSWER_FEEDBACK, ScreenManager.QUIZ_RESULT -> TopBar.TAB_LEARN;
      case ScreenManager.HISTORY -> TopBar.TAB_HISTORY;
      case ScreenManager.BOSS_BATTLE -> TopBar.TAB_BATTLE;
      default -> null;
    };
  }

  private boolean confirmLeaveQuiz() throws IOException {
    String current = screens.getCurrent();
    boolean inQuiz = session != null && !session.isFinished()
        && (ScreenManager.QUIZ.equals(current) || ScreenManager.ANSWER_FEEDBACK.equals(current)
            || feedbackCard);
    if (!inQuiz) return true;
    int answer = JOptionPane.showConfirmDialog(getView(), "진행 중인 퀴즈를 종료할까요?",
        "퀴즈 종료", JOptionPane.YES_NO_OPTION);
    if (answer != JOptionPane.YES_OPTION) return false;
    endQuizSession();
    return true;
  }

  private void registerScreens() {
    JPanel loading = new JPanel(new BorderLayout(0, 20));
    loading.setBackground(UiStyle.BACKGROUND);
    loading.setBorder(BorderFactory.createEmptyBorder(30, 25, 30, 25));
    queryMessage.setEditable(false);
    queryMessage.setFocusable(false);
    queryMessage.setLineWrap(true);
    queryMessage.setWrapStyleWord(true);
    queryMessage.setOpaque(false);
    queryMessage.setFont(UiStyle.BODY_FONT);
    loading.add(queryMessage, BorderLayout.CENTER);
    JPanel actions = new JPanel();
    actions.setOpaque(false);
    queryRetry.addActionListener(event -> retryQuery.run());
    actions.add(queryRetry);
    JButton back = UiStyle.button("사용자 선택으로");
    back.addActionListener(event -> run(this::showStart));
    actions.add(back);
    loading.add(actions, BorderLayout.SOUTH);
    screens.addScreen(ScreenManager.LOADING, loading);
    screens.addScreen(ScreenManager.START, start);
    screens.addScreen(ScreenManager.PET_CREATE, petCreate);
    screens.addScreen(ScreenManager.HOME, home);
    screens.addScreen(ScreenManager.CATEGORY, categories);
    screens.addScreen(ScreenManager.LEARNING, cards);
    screens.addScreen(ScreenManager.QUIZ, quiz);
    screens.addScreen(ScreenManager.ANSWER_FEEDBACK, feedback);
    screens.addScreen(ScreenManager.QUIZ_RESULT, result);
    JPanel recordScreen = new JPanel(new BorderLayout());
    recordScreen.add(recordStatus, BorderLayout.WEST);
    recordScreen.add(history, BorderLayout.CENTER);
    screens.addScreen(ScreenManager.HISTORY, recordScreen);
    screens.addScreen(ScreenManager.BOSS_BATTLE, bossBattle);
  }

  private void connectActions() {
    start.setOnSelect(id -> run(() -> requestSelectUser(id)));
    start.setOnCreate(nickname -> run(() -> {
      ready();
      requestSelectUser(users.createUser(nickname).getUserId());
    }));
    petCreate.setOnBack(() -> run(this::showStart));
    petCreate.setOnCreate((name, appearance) -> run(() -> {
      requireUser();
      ready();
      Pet pet = pets.createPet(currentUser.getUserId(), name, appearance);
      loadScreen(ScreenManager.HOME, () -> loadHome(pet), this::displayHome);
    }));
    home.setOnLearn(() -> run(this::showCategories));
    home.setOnHistory(() -> run(() -> requestHistory(null)));
    home.setOnCategory(id -> run(() -> selectCategory(id)));
    home.setOnWrongNote(() -> run(() -> showWrongNote(null, true)));
    categories.setOnSelect(id -> run(() -> selectCategory(id)));
    cards.setOnQuiz(() -> run(this::startQuiz));
    cards.setOnBack(this::backFromLearning);
    quiz.setOnSubmit(answer -> run(() -> submitAnswer(answer)));
    quiz.setOnEnd(() -> run(this::endQuiz));
    feedback.setOnNext(() -> run(this::nextQuestion));
    feedback.setOnViewCard(() -> run(this::showFeedbackCard));
    result.setOnGoHistory(() -> run(() -> {
      if (session != null && session.isReview()) showWrongNote(reviewCategoryId, reviewNeedsReviewOnly);
      else requestHistory(null);
    }));
    history.setOnCategoryChanged(id -> run(() -> requestHistory(id)));
    history.setWrongNoteEnabled(true);
    history.setReviewEnabled(true);
    history.setOnReview(ids -> run(() -> startReview(new ReviewPreparationService.ReviewRequest(wrongNoteUserId, ids))));
    history.setOnOpenWrongNote(id -> run(() -> showWrongNote(id, false)));
    history.setOnWrongNoteCategoryChanged(id -> run(() -> showWrongNote(id, history.isNeedsReviewOnly())));
    history.setOnWrongNoteRefresh(
        () -> run(() -> showWrongNote(history.getWrongCategoryId(), history.isNeedsReviewOnly())));
    history.setOnWrongNoteBack(() -> run(() -> requestHistory(null)));
  }

  public void showStart() throws IOException {
    ready();
    start.showProfiles(profiles.getProfiles());
    history.clearWrongNote();
    wrongNoteUserId = null;
    currentUser = null;
    currentCategory = null;
    session = null;
    feedbackCard = false;
    screens.show(ScreenManager.START);
  }

  public User createUser(String nickname) throws IOException {
    ready();
    User created = users.createUser(nickname);
    selectUser(created.getUserId());
    return created;
  }

  public void selectUser(String userId) throws IOException {
    ready();
    User selected = users.getUser(userId);
    Pet pet = pets.findPetByUserId(userId).orElse(null);
    useUser(selected);
    if (pet == null) {
      petCreate.prepare(selected.getNickname());
      screens.show(ScreenManager.PET_CREATE);
    } else {
      displayHome(pet);
    }
  }

  private void useUser(User selected) {
    history.clearWrongNote();
    wrongNoteUserId = null;
    currentUser = selected;
    currentCategory = null;
    session = null;
    feedbackCard = false;
  }

  public Pet createPet(String name, String appearance) throws IOException {
    requireUser();
    ready();
    Pet pet = pets.createPet(currentUser.getUserId(), name, appearance);
    displayHome(pet);
    return pet;
  }

  public void showHome() throws IOException {
    requireUser();
    ready();
    displayHome(currentPet());
  }

  public void showBossBattle() throws IOException {
    requireUser();
    ready();
    bossBattle.showBattle(currentPet());
    screens.show(ScreenManager.BOSS_BATTLE);
  }

  private void displayHome(Pet pet) throws IOException {
    displayHome(loadHome(pet));
  }

  private void displayHome(HomeData data) {
    Pet pet = data.pet();
    home.setGreeting(currentUser.getNickname());
    topBar.setUser(currentUser.getNickname(), pet.getSpriteKey());
    home.showSummary(data.overall().getAccuracy(), data.overall().getTotalAttempts());
    home.showPet(pet.getName(), pet.getSpriteKey(), pet.getLevel(), pet.getXpInLevel(),
        pet.getStats().getStrength(), pet.getStats().getIntelligence(),
        pet.getStats().getFocus(), pet.getStats().getWisdom());
    for (Category category : Category.values()) {
      var rate = data.rates().get(category);
      if (rate == null) home.showCategoryProgressUnavailable(category);
      else home.showCategoryProgress(category, rate.getTotalAttempts(), rate.getAccuracy());
    }
    home.showRecent(data.recent());
    home.showWrongCounts(data.wrongCounts(), data.unclassified());
    if (pendingGrowth != null && pendingGrowth.userId().equals(pet.getUserId())) {
      home.showGrowth(pendingGrowth.statsBefore(), pendingGrowth.gainedXp(), pendingGrowth.leveledUp());
    }
    pendingGrowth = null;
    screens.show(ScreenManager.HOME);
  }

  private HomeData loadHome(Pet pet) throws IOException {
    List<LearningRecord> all = records.getRecords(pet.getUserId());
    StatisticsService.Statistics overall = statistics.summarize(all);
    boolean unresolved = all.stream()
        .anyMatch(record -> recordQuestions.findById(record.getQuestionId()).isEmpty());
    Map<Category, StatisticsService.Statistics> rates = new EnumMap<>(Category.class);
    if (!unresolved) {
      for (Category category : Category.values()) rates.put(category, statistics.summarizeCategory(category, all));
    }

    List<HomePanel.RecentItem> recent = new ArrayList<>();
    for (LearningRecord record : RecordService.sortRecentRecords(all, HomePanel.RECENT_MAX)) {
      Question question = recordQuestions.findById(record.getQuestionId()).orElse(null);
      recent.add(new HomePanel.RecentItem(question == null ? null : question.getCategory(),
          question == null ? "문제 정보 없음" : question.getPrompt(),
          record.isCorrect(), record.getEarnedXp()));
    }
    Map<Category, Integer> wrongCounts = new EnumMap<>(Category.class);
    int unclassified = 0;
    for (var wrong : wrongAnswers.summarize(all, null,
        WrongAnswerService.ListPolicy.NEEDS_REVIEW_ONLY)) {
      if (wrong.category().isPresent()) {
        wrongCounts.merge(wrong.category().get(), 1, Integer::sum);
      } else {
        unclassified++;
      }
    }
    return new HomeData(pet, overall, rates, List.copyOf(recent), wrongCounts, unclassified);
  }

  private record HomeData(Pet pet, StatisticsService.Statistics overall,
      Map<Category, StatisticsService.Statistics> rates, List<HomePanel.RecentItem> recent,
      Map<Category, Integer> wrongCounts, int unclassified) { }

  private void requestHome() throws IOException {
    requireUser();
    ready();
    String userId = currentUser.getUserId();
    loadScreen(ScreenManager.HOME, () -> loadHome(petFor(userId)), this::displayHome);
  }

  private void requestSelectUser(String userId) throws IOException {
    ready();
    loadScreen(ScreenManager.START, () -> {
      User selected = users.getUser(userId);
      Pet pet = pets.findPetByUserId(userId).orElse(null);
      return new UserData(selected, pet == null ? null : loadHome(pet));
    }, data -> {
      useUser(data.user());
      if (data.home() == null) {
        petCreate.prepare(data.user().getNickname());
        screens.show(ScreenManager.PET_CREATE);
      } else displayHome(data.home());
    });
  }

  private record UserData(User user, HomeData home) { }

  private static Map<String, Integer> statMap(PetStats stats) {
    return Map.of("STR", stats.getStrength(), "INT", stats.getIntelligence(),
        "FOC", stats.getFocus(), "WIS", stats.getWisdom());
  }

  private record Growth(String userId, Map<String, Integer> statsBefore, int gainedXp, boolean leveledUp) {
  }

  public void showCategories() throws IOException {
    requireUser();
    ready();
    currentPet();
    currentCategory = null;
    session = null;
    categories.showCategories(learning.getCategories());
    for (Category category : learning.getCategories()) {
      categories.setCategoryAvailable(category, !learning.getContents(category.getCategoryId()).isEmpty());
    }
    try {
      Map<Category, StatisticsService.Statistics> rates = new EnumMap<>(Category.class);
      for (Category category : learning.getCategories()) {
        rates.put(category, statistics.getCategoryStatistics(currentUser.getUserId(), category.getCategoryId()));
      }
      rates.forEach((category, rate) -> categories.showCategoryProgress(category,
          rate.getTotalAttempts(), rate.getAccuracy()));
    } catch (IOException | RuntimeException unavailable) {
      for (Category category : learning.getCategories()) categories.showCategoryProgressUnavailable(category);
    }
    screens.show(ScreenManager.CATEGORY);
  }

  public void selectCategory(String categoryId) throws IOException {
    requireUser();
    ready();
    Category selected = Category.valueOf(categoryId);
    List<LearningContent> selectedCards = learning.getContents(categoryId);
    if (selectedCards.isEmpty()) {
      throw new IllegalStateException("선택한 분야에 학습 카드가 없습니다.");
    }
    currentCategory = selected;
    session = null;
    feedbackCard = false;
    cards.setQuizEnabled(!questions.findByCategory(selected).isEmpty());
    cards.showContents(selected, selectedCards, 0);
    screens.show(ScreenManager.LEARNING);
  }

  public QuizSession startQuiz() throws IOException {
    requireUser();
    if (currentCategory == null || feedbackCard) {
      throw new IllegalStateException("학습 분야를 먼저 선택해 주세요.");
    }
    ready();
    Pet pet = currentPet();
    QuizSession created = quizzes.startSession(currentUser.getUserId(), currentCategory.getCategoryId());
    levelBefore = pet.getLevel();
    statsBefore = statMap(pet.getStats());
    pendingGrowth = null;
    session = created;
    quiz.showSession(session);
    screens.show(ScreenManager.QUIZ);
    return session;
  }

  public QuizSession startReview(ReviewPreparationService.ReviewRequest request) throws IOException {
    requireUser();
    if (request == null) throw new IllegalArgumentException("복습 요청은 필수입니다.");
    if (session != null && !session.isFinished()) {
      throw new IllegalStateException("진행 중인 퀴즈를 먼저 종료해 주세요.");
    }
    ready();
    var preparation = reviewPreparation.revalidate(currentUser.getUserId(), request);
    if (!preparation.ready()) {
      throw new IllegalArgumentException("복습을 시작할 수 없습니다: " + preparation.rejections().stream()
          .map(r -> r.questionId() + " (" + reviewReason(r.reason()) + ")")
          .collect(java.util.stream.Collectors.joining(", ")));
    }
    var validated = preparation.request().orElseThrow();
    QuizSession created = quizzes.startReviewSession(validated.userId(), validated.questionIds());
    for (Question question : created.getQuestions()) {
      if (!hasLearningCard(question)) throw new IllegalStateException("연결된 현재 학습 카드가 없습니다: " + question.getQuestionId());
    }
    Pet pet = currentPet();
    reviewCategoryId = history.getWrongCategoryId();
    reviewNeedsReviewOnly = history.isNeedsReviewOnly();
    levelBefore = pet.getLevel();
    statsBefore = statMap(pet.getStats());
    pendingGrowth = null;
    feedbackCard = false;
    currentCategory = null;
    session = created;
    quiz.showSession(session);
    screens.show(ScreenManager.QUIZ);
    return session;
  }

  public LearningRecord submitAnswer(String answer) throws IOException {
    requireSession();
    if (pendingAnswer != null && !pendingAnswer.equals(answer)) {
      throw new IllegalStateException("저장하지 못한 답안을 먼저 재시도해 주세요.");
    }
    session.getCurrentQuestion().checkAnswer(answer);
    pendingAnswer = answer;
    LearningRecord record;
    try {
      record = submissions.submit(session, answer);
    } catch (SubmissionRejectedException e) {
      pendingAnswer = null;
      throw e;
    }
    pendingAnswer = null;
    showFeedback(record);
    return record;
  }

  private void showFeedback(LearningRecord record) throws IOException {
    Question question = session.getCurrentQuestion();
    Pet pet = currentPet();
    feedback.setPet(pet.getSpriteKey());
    feedback.setPetStatus(pet.getLevel(), pet.getXpInLevel(), Pet.XP_PER_LEVEL, statMap(pet.getStats()));
    feedback.showSession(session);
    feedback.showFeedback(question, record.getSelectedAnswer(), record.isCorrect(),
        record.getEarnedXp() > 0 ? 1 : 0, record.getEarnedXp(),
        hasLearningCard(question), session.isFinished());
    screens.show(ScreenManager.ANSWER_FEEDBACK);
  }

  private boolean hasLearningCard(Question question) {
    return learning.getContents(question.getCategoryId()).stream()
        .anyMatch(content -> content.getContentId().equals(question.getContentId()));
  }

  public void showFeedbackCard() {
    requireSession();
    if (!session.isCurrentQuestionAnswered()) {
      throw new IllegalStateException("답안을 제출한 뒤 학습 카드를 확인할 수 있습니다.");
    }
    List<LearningContent> selectedCards = learning.getContents(session.getCurrentQuestion().getCategoryId());
    String contentId = session.getCurrentQuestion().getContentId();
    int index = -1;
    for (int i = 0; i < selectedCards.size(); i++) {
      if (selectedCards.get(i).getContentId().equals(contentId))
        index = i;
    }
    if (index < 0)
      throw new IllegalStateException("연결된 학습 카드를 찾을 수 없습니다.");
    feedbackCard = true;
    cards.setQuizEnabled(false);
    cards.showContents(session.getCurrentQuestion().getCategory(), selectedCards, index);
    screens.show(ScreenManager.LEARNING);
  }

  public void backFromLearning() {
    if (feedbackCard) {
      feedbackCard = false;
      screens.show(ScreenManager.ANSWER_FEEDBACK);
    } else {
      run(this::showCategories);
    }
  }

  public void nextQuestion() throws IOException {
    requireSession();
    ready();
    if (session.isFinished()) {
      showResult();
    } else {
      quizzes.nextQuestion(session);
      quiz.showSession(session);
      screens.show(ScreenManager.QUIZ);
    }
  }

  public void endQuiz() throws IOException {
    endQuizSession();
    showResult();
  }

  void endQuizSession() throws IOException {
    requireSession();
    ready();
    quizzes.endSession(session);
  }

  private void showResult() throws IOException {
    Pet pet = currentPet();
    List<LearningRecord> saved = records.getSessionRecords(currentUser.getUserId(), session.getSessionId());
    int gainedXp = saved.stream().mapToInt(LearningRecord::getEarnedXp).sum();
    int statGain = (int) saved.stream().filter(record -> record.getEarnedXp() > 0).count();
    if (session.isReview()) {
      result.showReviewResult(session.getResult(), gainedXp, statGain, levelBefore, pet.getLevel(), pet.getXpInLevel());
      Map<String, LearningRecord> byQuestion = new java.util.HashMap<>();
      for (LearningRecord record : saved) byQuestion.put(record.getQuestionId(), record);
      result.showQuestionResults(session.getQuestions().stream()
          .filter(q -> byQuestion.containsKey(q.getQuestionId()))
          .map(q -> new QuizResultPanel.QuestionResult(q.getCategory().getName() + " · " + q.getPrompt(),
              byQuestion.get(q.getQuestionId()).isCorrect(), byQuestion.get(q.getQuestionId()).getEarnedXp())).toList());
    } else {
      result.showResult(session.getCategory(), session.getResult(), gainedXp, statGain,
          levelBefore, pet.getLevel(), pet.getXpInLevel());
    }
    Map<String, Integer> statsAfter = statMap(pet.getStats());
    if (statsBefore != null) {
      result.showStatComparison(statsBefore, statsAfter);
      pendingGrowth = gainedXp > 0
          ? new Growth(pet.getUserId(), statsBefore, gainedXp, pet.getLevel() > levelBefore)
          : null;
    } else {
      result.hideStatComparison();
      pendingGrowth = null;
    }
    screens.show(ScreenManager.QUIZ_RESULT);
  }

  public void showHistory(String categoryId) throws IOException {
    requireUser();
    viewingWrongNote = false;
    history.showRecordPage();
    history.showHistoryError("기록을 불러오는 중입니다.");
    screens.show(ScreenManager.HISTORY);
    try {
      ready();
      displayHistory(loadHistory(currentUser.getUserId(), categoryId));
    } catch (IOException | RuntimeException e) {
      recordStatus.setVisible(false);
      history.showHistoryError("기록을 불러오지 못했습니다: " + e.getMessage());
      throw e;
    }
  }

  private HistoryData loadHistory(String userId, String categoryId) throws IOException {
    List<LearningRecord> all = records.getRecords(userId);
    boolean unresolved = all.stream()
        .anyMatch(record -> recordQuestions.findById(record.getQuestionId()).isEmpty());
    // 분야 집계 불가 시에도 계산 가능한 전체 통계와 기록은 유지.
    if (unresolved)
      categoryId = null;
    List<HistoryView.CategoryRate> rates = new ArrayList<>();
    for (Category category : unresolved ? List.<Category>of() : learning.getCategories()) {
      rates.add(HistoryView.CategoryRate.of(category,
          statistics.summarizeCategory(category, all)));
    }
    List<HistoryView.RecordRow> rows = new ArrayList<>();
    for (LearningRecord record : RecordService.sortRecentRecords(all, Integer.MAX_VALUE)) {
      Question question = recordQuestions.findById(record.getQuestionId()).orElse(null);
      if (categoryId == null || (question != null && question.getCategoryId().equals(categoryId))) {
        rows.add(question == null
            ? new HistoryView.RecordRow(record.getAnsweredAt(), "분야 확인 불가",
                "문제 정보 없음: " + record.getQuestionId(), record.getSelectedAnswer(),
                record.isCorrect(), record.getEarnedXp())
            : HistoryView.RecordRow.of(question, record));
        if (rows.size() == HistoryPanel.RECENT_LIMIT)
          break;
      }
    }
    var overall = statistics.summarize(all);
    var selected = categoryId == null ? overall
        : statistics.summarizeCategory(Category.valueOf(categoryId), all);
    Integer wrongCount = null;
    try {
      wrongCount = wrongAnswers.summarize(all, null, WrongAnswerService.ListPolicy.ALL_EVER_WRONG).size();
    } catch (RuntimeException unavailable) {
      // Keep valid statistics and records visible even when this independent query fails.
    }
    Pet pet = null;
    try {
      pet = petFor(userId);
    } catch (IOException | RuntimeException unavailable) {
      System.getLogger(AppController.class.getName()).log(System.Logger.Level.WARNING,
          "캐릭터 사이드바를 불러오지 못했습니다: " + unavailable.getMessage());
    }
    return new HistoryData(pet, overall, HistoryView.of(selected, rates, rows), wrongCount);
  }

  private void displayHistory(HistoryData data) {
    viewingWrongNote = false;
    displayRecordPet(data.pet(), data.overall());
    history.showHistory(data.view(), data.wrongCount());
    screens.show(ScreenManager.HISTORY);
  }

  private void requestHistory(String categoryId) throws IOException {
    requireUser();
    ready();
    String userId = currentUser.getUserId();
    viewingWrongNote = false;
    loadScreen(ScreenManager.HISTORY, () -> loadHistory(userId, categoryId), this::displayHistory);
  }

  private record HistoryData(Pet pet, StatisticsService.Statistics overall,
      HistoryView view, Integer wrongCount) { }

  public void showWrongNote(String categoryId, boolean needsReviewOnly) throws IOException {
    requireUser();
    viewingWrongNote = true;
    history.setWrongCategoryId(categoryId);
    history.setWrongNeedsReviewOnly(needsReviewOnly);
    history.showWrongNoteError("오답 기록을 불러오는 중입니다.");
    screens.show(ScreenManager.HISTORY);
    try {
      ready();
      showRecordPet(records.getRecords(currentUser.getUserId()));
      Category selectedCategory = categoryId == null || categoryId.equals("UNCLASSIFIED")
          ? null
          : Category.valueOf(categoryId);
      var candidates = reviewPreparation.getCandidates(currentUser.getUserId());
      var all = candidates.stream().map(ReviewPreparationService.Candidate::wrongAnswer).toList();
      Map<String, String> unavailable = new java.util.HashMap<>();
      for (var candidate : candidates) {
        if (!candidate.selectable()) {
          unavailable.put(candidate.wrongAnswer().questionId(), reviewReason(candidate.unavailableReason().orElseThrow()));
        } else if (!hasLearningCard(candidate.wrongAnswer().question().orElseThrow())) {
          unavailable.put(candidate.wrongAnswer().questionId(), "연결된 현재 학습 카드가 없습니다.");
        }
      }
      history.setReviewAvailability(unavailable);
      wrongNoteUserId = currentUser.getUserId();
      var selected = all.stream()
          .filter(item -> categoryId == null || (categoryId.equals("UNCLASSIFIED") ? item.category().isEmpty()
              : item.category().filter(selectedCategory::equals).isPresent()))
          .filter(item -> !needsReviewOnly || item.reviewStatus() != WrongAnswerService.ReviewStatus.COMPLETED)
          .toList();
      history.showWrongNote(WrongNotePresenter.toView(categoryId, all.size(), selected,
          categoryId != null || needsReviewOnly));
    } catch (IOException | RuntimeException e) {
      recordStatus.setVisible(false);
      history.showWrongNoteError("오답 기록을 불러오지 못했습니다: " + e.getMessage());
      throw e;
    }
  }

  private void showRecordPet(List<LearningRecord> all) {
    try {
      Pet pet = currentPet();
      var overall = statistics.summarize(all);
      displayRecordPet(pet, overall);
    } catch (IOException | RuntimeException unavailable) {
      recordStatus.setVisible(false);
      System.getLogger(AppController.class.getName()).log(System.Logger.Level.WARNING,
          "캐릭터 사이드바를 불러오지 못했습니다: " + unavailable.getMessage());
    }
  }

  private void displayRecordPet(Pet pet, StatisticsService.Statistics overall) {
    recordStatus.setVisible(pet != null);
    if (pet == null) return;
    recordStatus.showPet(pet.getName(), pet.getSpriteKey(), pet.getLevel(), pet.getXpInLevel(),
        Pet.XP_PER_LEVEL, pet.getStats().getStrength(), pet.getStats().getIntelligence(),
        pet.getStats().getFocus(), pet.getStats().getWisdom());
    recordStatus.showSummary(overall.getAccuracy(), overall.getTotalAttempts());
    recordStatus.showSituation(viewingWrongNote
        ? PetStatusPanel.Situation.WRONG_NOTE : PetStatusPanel.Situation.HISTORY);
  }

  private static String reviewReason(ReviewPreparationService.Reason reason) {
    return switch (reason) {
      case INVALID_ID -> "잘못된 문제 ID입니다.";
      case EMPTY_SELECTION -> "문제를 선택해 주세요.";
      case NOT_WRONG_FOR_USER -> "현재 사용자의 오답 기록이 아닙니다.";
      case ARCHIVED_ONLY -> "과거 문제로 현재 복습을 지원하지 않습니다.";
      case CURRENT_QUESTION_MISSING -> "현재 문제 원문이 없습니다.";
      case CONTENT_MISMATCH -> "현재 문제와 기록의 출제 정보가 다릅니다.";
      case UNSUPPORTED_TYPE -> "지원하지 않는 문제 유형입니다.";
      case INVALID_CONTENT -> "출제 정보가 올바르지 않습니다.";
    };
  }

  private Pet currentPet() throws IOException {
    return petFor(currentUser.getUserId());
  }

  private Pet petFor(String userId) throws IOException {
    return pets.findPetByUserId(userId).orElseThrow(
        () -> new IllegalStateException("캐릭터를 먼저 생성해 주세요."));
  }

  private <T> void loadScreen(String target, Query<T> query, Consumer<T> display) {
    queryTarget = target;
    queryMessage.setText("불러오는 중입니다.");
    queryRetry.setVisible(false);
    screens.show(ScreenManager.LOADING);
    long version = queryVersion;
    String userId = currentUser == null ? null : currentUser.getUserId();
    screenQuery = new SwingWorker<T, Void>() {
      @Override
      protected T doInBackground() throws IOException {
        return query.load();
      }

      @Override
      protected void done() {
        if (isCancelled() || version != queryVersion
            || !Objects.equals(userId, currentUser == null ? null : currentUser.getUserId())) return;
        screenQuery = null;
        try {
          display.accept(get());
        } catch (CancellationException ignored) {
          return;
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        } catch (ExecutionException | RuntimeException e) {
          Throwable cause = e instanceof ExecutionException ? e.getCause() : e;
          queryMessage.setText("불러오지 못했습니다: " + cause.getMessage());
          retryQuery = () -> loadScreen(target, query, display);
          queryRetry.setVisible(true);
          queryRetry.getParent().revalidate();
          queryRetry.getParent().repaint();
        }
      }
    };
    screenQuery.execute();
  }

  @FunctionalInterface
  private interface Query<T> {
    T load() throws IOException;
  }

  private void ready() throws IOException {
    if (pendingAnswer != null) {
      try {
        submissions.submit(session, pendingAnswer);
      } catch (SubmissionRejectedException e) {
        pendingAnswer = null;
        throw e;
      }
      pendingAnswer = null;
    }
    submissions.recover();
  }

  private void requireUser() {
    if (currentUser == null)
      throw new IllegalStateException("사용자를 먼저 선택해 주세요.");
  }

  private void requireSession() {
    requireUser();
    if (session == null)
      throw new IllegalStateException("퀴즈를 먼저 시작해 주세요.");
  }

  private void run(Action action) {
    try {
      action.run();
    } catch (IOException | IllegalArgumentException | IllegalStateException e) {
      JOptionPane.showMessageDialog(getView(), e.getMessage(), "처리할 수 없습니다", JOptionPane.ERROR_MESSAGE);
    }
  }

  @FunctionalInterface
  private interface Action {
    void run() throws IOException;
  }
}

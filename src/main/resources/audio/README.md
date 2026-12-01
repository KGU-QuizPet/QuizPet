# QuizPet 배경음악

외부 음원·샘플 없이 `scripts/generate_bgm.py`의 악보와 합성기로 제작한 원본 반복 음악입니다.
추가 설치나 네트워크 요청 없이 Java 표준 오디오 API로 재생합니다.

| 파일 | 상황 |
| --- | --- |
| menu.wav | 시작, 캐릭터 생성, 홈 |
| study.wav | 분야 선택, 학습 카드, 학습 기록, 오답노트 |
| quiz.wav | 일반·복습 퀴즈, 답안 피드백 |
| result.wav | 퀴즈 결과 |
| boss_select.wav | 보스 선택 |
| battle.wav | 전투, 재도전 |
| victory.wav | 전투 승리 |
| defeat.wav | 전투 패배 |

모든 파일은 22,050Hz / 16bit / mono PCM WAV입니다. 곡당 약 7~13초이며 반복 재생합니다.
합성 단계에서 음량을 낮춰 저장하며 파형의 양 끝을 0으로 만들어 반복 경계의 클릭을 줄였습니다.

프로젝트 루트에서 `python3 scripts/generate_bgm.py`로 동일 파일을 다시 생성할 수 있습니다.
다른 음악으로 교체하려면 같은 파일명과 PCM WAV 형식을 유지합니다.
외부 음원으로 교체할 때는 해당 음원의 배포 조건에 맞춰 출처와 라이선스를 기록합니다.

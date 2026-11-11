# 합성 일기 감정 모델 평가

- **모델**: `tojohere/goemotions-ko-xlm-roberta-base` (`emotion_engine.MODEL_ID`)
- **채점**: 70문항은 예측을 공통 **legacy 7**로 매핑해 KLUE v2 기록과 비교; `fine_grained_examples.json`으로 세부 28라벨 예문 별도 
- **예문**: 실제 사용자 일기 없음. `evaluation_set.json`에 점수용 70건 + 제외 14건.
- **추론**: 앱과 동일한 `predict_emotion()` (긴 본문 세그먼트 가중 평균 포함).

## 한 번에 실행

```powershell
Set-Location .\ai
py -3.12 eval\run_evaluation.py
```

결과: `eval/reports/latest_report.md` 및 stdout 요약.
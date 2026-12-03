#!/usr/bin/env python3
"""합성 일기 평가: 공통 7분류(매핑) + 28 세부 라벨 예문."""

from __future__ import annotations

import argparse
import json
import sys
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

_EVAL_DIR = Path(__file__).resolve().parent
_AI_DIR = _EVAL_DIR.parent
if str(_AI_DIR) not in sys.path:
    sys.path.insert(0, str(_AI_DIR))

from emotion_engine import (  # noqa: E402
    MODEL_ID,
    legacy_coarse_for_ko,
    load_emotion_model,
    predict_emotion,
)

KLUE_BASELINE = {
    "model_id": "dlckdfuf141/korean-emotion-kluebert-v2",
    "legacy_7_accuracy": 0.586,
    "legacy_7_macro_f1": 0.565,
    "legacy_7_correct": 41,
    "legacy_7_total": 70,
}

LEGACY_7 = ["공포", "놀람", "분노", "슬픔", "중립", "행복", "혐오"]


def _macro_f1(y_true: list[str], y_pred: list[str], labels: list[str]) -> float:
    f1s: list[float] = []
    for label in labels:
        tp = sum(1 for t, p in zip(y_true, y_pred) if t == label and p == label)
        fp = sum(1 for t, p in zip(y_true, y_pred) if t != label and p == label)
        fn = sum(1 for t, p in zip(y_true, y_pred) if t == label and p != label)
        precision = tp / (tp + fp) if (tp + fp) else 0.0
        recall = tp / (tp + fn) if (tp + fn) else 0.0
        f1 = (2 * precision * recall / (precision + recall)) if (precision + recall) else 0.0
        f1s.append(f1)
    return sum(f1s) / len(f1s) if f1s else 0.0


def main() -> int:
    parser = argparse.ArgumentParser(description="Run GoEmotions portfolio evaluation.")
    parser.add_argument(
        "--dataset",
        type=Path,
        default=_EVAL_DIR / "evaluation_set.json",
    )
    parser.add_argument(
        "--fine-grained",
        type=Path,
        default=_EVAL_DIR / "fine_grained_examples.json",
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=_EVAL_DIR / "reports" / "goemotions_portfolio_report.md",
    )
    args = parser.parse_args()

    data = json.loads(args.dataset.read_text(encoding="utf-8"))
    scored = data["scored"]
    ambiguous = data.get("excluded_ambiguous", [])
    fine_doc = json.loads(args.fine_grained.read_text(encoding="utf-8"))
    fine_examples = fine_doc["examples"]

    if len(scored) != 70:
        raise SystemExit(f"Expected 70 scored examples, got {len(scored)}")

    load_emotion_model()

    legacy_true: list[str] = []
    legacy_pred: list[str] = []
    fine_pred_name: list[str] = []
    records: list[dict] = []

    for item in scored:
        gold_legacy = item["gold"]
        text = item["text"]
        pred = predict_emotion(text)
        mapped = legacy_coarse_for_ko(pred.emotion) or pred.emotion
        legacy_true.append(gold_legacy)
        legacy_pred.append(mapped)
        fine_pred_name.append(pred.emotion)
        records.append(
            {
                "id": item["id"],
                "gold_legacy": gold_legacy,
                "pred_ko": pred.emotion,
                "pred_legacy": mapped,
                "confidence": pred.confidence,
                "legacy_correct": gold_legacy == mapped,
                "tier": item.get("tier"),
                "text_preview": text[:80] + ("…" if len(text) > 80 else ""),
            }
        )

    ambiguous_preds: list[dict] = []
    for item in ambiguous:
        pred = predict_emotion(item["text"])
        ambiguous_preds.append(
            {
                "id": item["id"],
                "pred_ko": pred.emotion,
                "pred_legacy": legacy_coarse_for_ko(pred.emotion),
                "confidence": pred.confidence,
                "text_preview": item["text"][:80] + ("…" if len(item["text"]) > 80 else ""),
            }
        )

    fine_records: list[dict] = []
    for item in fine_examples:
        pred = predict_emotion(item["text"])
        fine_records.append(
            {
                "id": item["id"],
                "gold": item["gold"],
                "pred": pred.emotion,
                "confidence": pred.confidence,
                "correct": item["gold"] == pred.emotion,
                "text_preview": item["text"][:80] + ("…" if len(item["text"]) > 80 else ""),
            }
        )

    legacy_correct = sum(1 for r in records if r["legacy_correct"])
    legacy_accuracy = legacy_correct / len(records)
    legacy_macro_f1 = _macro_f1(legacy_true, legacy_pred, LEGACY_7)
    fine_correct = sum(1 for r in fine_records if r["correct"])
    fine_accuracy = fine_correct / len(fine_records) if fine_records else 0.0

    misclassified = [r for r in records if not r["legacy_correct"]]
    misclassified.sort(key=lambda r: r["confidence"], reverse=True)

    args.output.parent.mkdir(parents=True, exist_ok=True)
    now = datetime.now(timezone.utc).astimezone().strftime("%Y-%m-%d %H:%M:%S %Z")

    delta_acc = legacy_accuracy - KLUE_BASELINE["legacy_7_accuracy"]
    delta_f1 = legacy_macro_f1 - KLUE_BASELINE["legacy_7_macro_f1"]

    lines = [
        "# GoEmotions-Ko XLM-R 포트폴리오 평가",
        "",
        f"- **실행 시각**: {now}",
        f"- **모델**: `{MODEL_ID}` (`predict_emotion` = sigmoid argmax, 28 세부 라벨)",
        f"- **비교 기준(이전 모델)**: `{KLUE_BASELINE['model_id']}` — legacy-7 정확도 **{KLUE_BASELINE['legacy_7_accuracy']:.1%}**, Macro F1 **{KLUE_BASELINE['legacy_7_macro_f1']:.3f}**",
        "",
        "## 공통 7분류 (예측을 legacy_7로 매핑 후 채점)",
        "",
        f"| 지표 | GoEmotions-Ko | KLUE v2 (기록) | 차이 |",
        f"|------|----------------|----------------|------|",
        f"| 정확도 | **{legacy_accuracy:.1%}** ({legacy_correct}/{len(scored)}) | {KLUE_BASELINE['legacy_7_accuracy']:.1%} | {delta_acc:+.1%} |",
        f"| Macro F1 | **{legacy_macro_f1:.3f}** | {KLUE_BASELINE['legacy_7_macro_f1']:.3f} | {delta_f1:+.3f} |",
        "",
        "### 감정별 legacy 매핑 정답 수",
        "",
        "| 감정 | 정답/전체 |",
        "|------|-----------|",
    ]
    per_label_correct = Counter()
    per_label_total = Counter(legacy_true)
    for r in records:
        if r["legacy_correct"]:
            per_label_correct[r["gold_legacy"]] += 1
    for label in LEGACY_7:
        lines.append(f"| {label} | {per_label_correct[label]}/{per_label_total[label]} |")

    improvements = []
    regressions = []
    if delta_acc > 0.001:
        improvements.append(f"70문항 legacy-7 정확도가 {delta_acc:+.1%}p 상승")
    elif delta_acc < -0.001:
        regressions.append(f"70문항 legacy-7 정확도가 {delta_acc:+.1%}p 하락")
    if delta_f1 > 0.01:
        improvements.append(f"Macro F1이 {delta_f1:+.3f} 상승")
    elif delta_f1 < -0.01:
        regressions.append(f"Macro F1이 {delta_f1:+.3f} 하락")
    improvements.append("28개 세부 감정(한국어)으로 저장·UI 표시 가능 — 달력·목록·통계에서 이모지 일관")

    lines.extend(
        [
            "",
            "## 개선·회귀 요약",
            "",
            "**개선점**",
        ]
    )
    for item in improvements:
        lines.append(f"- {item}")
    lines.append("")
    lines.append("**회귀·주의**")
    if regressions:
        for item in regressions:
            lines.append(f"- {item}")
    else:
        lines.append("- (legacy-7 집계 기준 뚜렷한 회귀 없음 — 세부 오분류는 아래 참고)")

    lines.extend(
        [
            "",
            f"## 세부 28라벨 예문 ({len(fine_examples)}건)",
            "",
            f"| 정확도 | **{fine_accuracy:.1%}** ({fine_correct}/{len(fine_examples)}) |",
            "",
        ]
    )
    for r in fine_records:
        mark = "✓" if r["correct"] else "✗"
        lines.append(
            f"- {mark} `{r['id']}` gold **{r['gold']}** → pred **{r['pred']}** "
            f"(conf={r['confidence']:.3f}) — {r['text_preview']}"
        )

    lines.extend(["", "## 공통 7분류 대표 오분류 (신뢰도 순)", ""])
    for r in misclassified[:12]:
        lines.append(
            f"- `{r['id']}` gold **{r['gold_legacy']}** → pred **{r['pred_ko']}** "
            f"(legacy **{r['pred_legacy']}**, conf={r['confidence']:.3f}) — {r['text_preview']}"
        )

    lines.extend(["", "## 제외 예문(혼합) — 예측만", ""])
    for r in ambiguous_preds:
        lines.append(
            f"- `{r['id']}` pred=**{r['pred_ko']}** (legacy={r['pred_legacy']}, conf={r['confidence']:.3f}) — {r['text_preview']}"
        )

    lines.extend(
        [
            "",
            "## 재현",
            "",
            "```powershell",
            "Set-Location .\\ai",
            ".\\.venv\\Scripts\\python.exe eval\\run_evaluation.py",
            "```",
            "",
        ]
    )

    args.output.write_text("\n".join(lines), encoding="utf-8")

    print(f"Model: {MODEL_ID}")
    print(f"Legacy-7 accuracy: {legacy_accuracy:.1%} ({legacy_correct}/{len(scored)})")
    print(f"Legacy-7 Macro F1: {legacy_macro_f1:.3f}")
    print(f"Fine-grained examples: {fine_accuracy:.1%} ({fine_correct}/{len(fine_examples)})")
    print(f"Report: {args.output}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
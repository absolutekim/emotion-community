"""Shared Korean emotion model loading and inference (CPU)."""

from __future__ import annotations

import json
import os
from dataclasses import dataclass
from pathlib import Path
from typing import TYPE_CHECKING

if TYPE_CHECKING:
    import torch
    from transformers import AutoModelForSequenceClassification, AutoTokenizer

_AI_DIR = Path(__file__).resolve().parent
os.environ.setdefault("HF_HOME", str(_AI_DIR / ".hf_cache"))

MODEL_ID = "tojohere/goemotions-ko-xlm-roberta-base"
MAX_SEQ_LEN = 512
SPECIAL_TOKEN_SLOTS = 2

_LABELS_PATH = _AI_DIR / "emotion_labels.json"
with _LABELS_PATH.open(encoding="utf-8") as f:
    _LABELS_DOC = json.load(f)

_LABEL_ROWS = _LABELS_DOC["labels"]
NUM_LABELS = len(_LABEL_ROWS)

LABEL_ID_TO_KO: dict[int, str] = {row["id"]: row["ko"] for row in _LABEL_ROWS}
KO_TO_LABEL_ID: dict[str, int] = {row["ko"]: row["id"] for row in _LABEL_ROWS}
LEGACY_7 = {row["ko"] for row in _LABELS_DOC["legacy_labels_7"]}
ID_TO_LEGACY_7: dict[int, str] = {row["id"]: row["legacy_7"] for row in _LABEL_ROWS}


@dataclass(frozen=True)
class EmotionPrediction:
    """API returns Korean display name (fine-grained or legacy-compatible)."""

    emotion: str
    confidence: float


_model: "AutoModelForSequenceClassification | None" = None
_tokenizer: "AutoTokenizer | None" = None
_device: "torch.device | None" = None


def load_emotion_model() -> None:
    """Load tokenizer and model once (idempotent)."""
    global _model, _tokenizer, _device

    if _model is not None and _tokenizer is not None:
        return

    import torch
    from transformers import AutoModelForSequenceClassification, AutoTokenizer

    _device = torch.device("cpu")
    _tokenizer = AutoTokenizer.from_pretrained(MODEL_ID)
    _model = AutoModelForSequenceClassification.from_pretrained(MODEL_ID)
    _model.to(_device)
    _model.eval()


def _require_loaded() -> tuple["AutoTokenizer", "AutoModelForSequenceClassification", "torch.device"]:
    if _tokenizer is None or _model is None or _device is None:
        raise RuntimeError("Emotion model is not loaded. Call load_emotion_model() first.")
    return _tokenizer, _model, _device


def _segment_token_ids(token_ids: list[int]) -> list[list[int]]:
    max_body = MAX_SEQ_LEN - SPECIAL_TOKEN_SLOTS
    segments: list[list[int]] = []
    for start in range(0, len(token_ids), max_body):
        segments.append(token_ids[start : start + max_body])
    return segments


def _forward_probs(text: str) -> "torch.Tensor":
    import torch

    tokenizer, model, device = _require_loaded()
    encoded = tokenizer(
        text,
        return_tensors="pt",
        truncation=True,
        max_length=MAX_SEQ_LEN,
    )
    encoded = {k: v.to(device) for k, v in encoded.items()}

    with torch.no_grad():
        logits = model(**encoded).logits
        return torch.sigmoid(logits).squeeze(0)


def predict_emotion(text: str) -> EmotionPrediction:
    """Pick one representative fine-grained label (highest sigmoid score)."""
    import torch

    load_emotion_model()
    tokenizer, _, _ = _require_loaded()

    token_ids = tokenizer.encode(text, add_special_tokens=False)
    max_body = MAX_SEQ_LEN - SPECIAL_TOKEN_SLOTS

    if len(token_ids) <= max_body:
        probs = _forward_probs(text)
    else:
        weighted_sum = torch.zeros(NUM_LABELS)
        total_weight = 0
        for segment_ids in _segment_token_ids(token_ids):
            segment_text = tokenizer.decode(segment_ids, skip_special_tokens=True)
            weight = len(segment_ids)
            probs = _forward_probs(segment_text)
            weighted_sum += probs * weight
            total_weight += weight
        probs = weighted_sum / total_weight

    idx = int(probs.argmax().item())
    return EmotionPrediction(
        emotion=LABEL_ID_TO_KO[idx],
        confidence=float(probs[idx].item()),
    )


def legacy_coarse_for_ko(ko: str) -> str | None:
    """Map stored Korean label to legacy 7-way bucket (for eval only)."""
    if ko in LEGACY_7:
        return ko
    label_id = KO_TO_LABEL_ID.get(ko)
    if label_id is None:
        return None
    return ID_TO_LEGACY_7.get(label_id)
from __future__ import annotations

import hashlib
import json
import re
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path
from typing import Any

import pdfplumber
from pypdf import PdfReader

try:
    import fitz  # PyMuPDF
except Exception:  # pragma: no cover - optional at runtime
    fitz = None


APP_DIR = Path(__file__).resolve().parent
WORKSPACE_ROOT = APP_DIR.parent
DATA_DIR = APP_DIR / "data"
IMAGE_DIR = DATA_DIR / "page_images"
CONFIG_DIR = APP_DIR / "config"
CONFIG_PATH = CONFIG_DIR / "project_config.json"
ITEMS_PATH = DATA_DIR / "items.json"
MANUAL_ITEMS_PATH = DATA_DIR / "manual_items.json"


DEFAULT_CONFIG: dict[str, Any] = {
    "version": 1,
    "project_name": "Story Vocabulary Review",
    "episode_titles": {},
    "context_overrides": {},
    "word_aliases": {},
}


PHRASE_RULES: list[tuple[re.Pattern[str], str, str]] = [
    (re.compile(r"\bclear away\b", re.I), "清理掉；收走", "看它后面接的是要拿走的东西"),
    (re.compile(r"\bfallen asleep\b", re.I), "睡着了", "asleep 是睡着，fallen asleep 是已经睡着"),
    (re.compile(r"\bi['’]?m afraid\b", re.I), "恐怕", "这里是礼貌地说一个不太好的消息"),
    (re.compile(r"\bopen wide\b", re.I), "张大嘴", "医生让病人张大嘴"),
    (re.compile(r"\bas standard\b", re.I), "标配；原本就有", "说的是自带的功能"),
    (re.compile(r"\bearned it\b", re.I), "应得；辛苦后该得到", "做完事后得到奖励或休息"),
    (re.compile(r"\btasting\b", re.I), "品尝", "参观或活动结束后尝一尝"),
    (re.compile(r"\bcurrent road\b", re.I), "当前这条路", "导航说现在正在走的路"),
    (re.compile(r"\bstraight line\b", re.I), "直线；笔直地", "沿着同一个方向往前"),
]


@dataclass
class ScriptContext:
    pdf_path: Path
    book_no: int | None
    episode: str
    page: int
    speaker: str
    text: str

    @property
    def label(self) -> str:
        if self.book_no:
            return f"p{self.book_no} {self.episode}"
        return self.episode


def load_config() -> dict[str, Any]:
    config = dict(DEFAULT_CONFIG)
    if CONFIG_PATH.exists():
        try:
            loaded = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
            if isinstance(loaded, dict):
                config.update(loaded)
        except Exception:
            pass
    config.setdefault("episode_titles", {})
    config.setdefault("context_overrides", {})
    config.setdefault("word_aliases", {})
    return config


def normalize_word(word: str) -> str:
    return re.sub(r"[^a-z'-]", "", word.lower()).strip("-'")


def sha1_text(text: str) -> str:
    return hashlib.sha1(text.encode("utf-8")).hexdigest()


def sha1_file(path: Path) -> str:
    digest = hashlib.sha1()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def file_record(path: Path) -> dict[str, Any]:
    stat = path.stat()
    return {
        "path": str(path.relative_to(WORKSPACE_ROOT)),
        "size": stat.st_size,
        "mtime": stat.st_mtime,
        "sha1": sha1_file(path),
    }


def read_json(path: Path, fallback: dict) -> dict:
    if not path.exists():
        return fallback
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
        return data if isinstance(data, dict) else fallback
    except Exception:
        return fallback


def write_json(path: Path, payload: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")


def read_pypdf_pages(path: Path) -> list[tuple[int, str]]:
    reader = PdfReader(str(path))
    pages = []
    for idx, page in enumerate(reader.pages, 1):
        try:
            pages.append((idx, page.extract_text() or ""))
        except Exception:
            pages.append((idx, ""))
    return pages


def read_pdfplumber_text(path: Path, max_pages: int | None = None) -> str:
    chunks: list[str] = []
    with pdfplumber.open(path) as doc:
        pages = doc.pages if max_pages is None else doc.pages[:max_pages]
        for page in pages:
            chunks.append(page.extract_text() or "")
    return "\n".join(chunks)


def looks_like_vocab_text(text: str) -> bool:
    lower = text.lower()
    signals = [
        "classic vocabulary list",
        "word meaning",
        "vocabulary",
        "生词",
        "单词",
    ]
    if any(signal in lower for signal in signals):
        return True
    return bool(re.search(r"\bno\.\s+word\b", lower))


def looks_like_script_text(text: str) -> bool:
    speaker_lines = 0
    for line in text.splitlines():
        stripped = line.strip()
        if re.match(r"^[A-Z][A-Za-z .&'-]{1,40}:\s+\S+", stripped):
            speaker_lines += 1
    return speaker_lines >= 2


def classify_pdf(path: Path) -> str:
    lower_name = path.name.lower()
    if any(token in lower_name for token in ("vocab", "vocabulary", "words", "word-list")) or "生词" in path.name:
        return "vocab"
    try:
        first_text = read_pdfplumber_text(path, max_pages=2)
    except Exception:
        first_text = ""
    if looks_like_vocab_text(first_text):
        return "vocab"
    if looks_like_script_text(first_text):
        return "script"
    try:
        pypdf_text = "\n".join(text for _, text in read_pypdf_pages(path)[:5])
    except Exception:
        pypdf_text = ""
    if looks_like_vocab_text(pypdf_text):
        return "vocab"
    if looks_like_script_text(pypdf_text) or re.search(r"\bSeason\s+\d+\s+Book\s+\d+\b", pypdf_text, re.I):
        return "script"
    return "unknown"


def parse_book_no(path: Path, first_page_text: str) -> int | None:
    patterns = [
        r"Season\s+\d+\s+Book\s+(\d+)",
        r"\bBook\s+(\d+)\b",
        r"\bp(\d+)\b",
    ]
    for pattern in patterns:
        match = re.search(pattern, first_page_text, re.I) or re.search(pattern, path.stem, re.I)
        if match:
            return int(match.group(1))
    return None


def episode_for(path: Path, book_no: int | None, config: dict[str, Any]) -> str:
    titles = config.get("episode_titles", {})
    if book_no is not None:
        title = titles.get(str(book_no)) or titles.get(book_no)
        if title:
            return str(title)
    return path.stem


def parse_script_contexts(path: Path, config: dict[str, Any]) -> list[ScriptContext]:
    pages = read_pypdf_pages(path)
    first_page_text = pages[0][1] if pages else ""
    book_no = parse_book_no(path, first_page_text)
    episode = episode_for(path, book_no, config)
    contexts: list[ScriptContext] = []

    for page_no, text in pages:
        if not text.strip():
            continue
        if "Find these words in this book" in text:
            continue
        current: dict[str, Any] | None = None
        for raw_line in text.splitlines():
            line = raw_line.strip()
            if not line or re.fullmatch(r"\d+", line):
                continue
            speaker_match = re.match(r"^([^:]{1,45}):\s*(.*)$", line)
            if speaker_match:
                if current and current["text"].strip():
                    contexts.append(
                        ScriptContext(
                            pdf_path=path,
                            book_no=book_no,
                            episode=episode,
                            page=page_no,
                            speaker=current["speaker"],
                            text=clean_text(current["text"]),
                        )
                    )
                current = {
                    "speaker": clean_text(speaker_match.group(1)),
                    "text": speaker_match.group(2),
                }
            elif current:
                current["text"] += " " + line
        if current and current["text"].strip():
            contexts.append(
                ScriptContext(
                    pdf_path=path,
                    book_no=book_no,
                    episode=episode,
                    page=page_no,
                    speaker=current["speaker"],
                    text=clean_text(current["text"]),
                )
            )
    return contexts


def clean_text(text: str) -> str:
    text = text.replace("’", "'").replace("‘", "'").replace("“", '"').replace("”", '"')
    return re.sub(r"\s+", " ", text).strip()


def parse_vocab_words(path: Path) -> list[dict[str, Any]]:
    candidates: dict[int, dict[str, Any]] = {}
    # Baicizhan exports place two independent vocabulary tables side by side.
    # Plain-text extraction joins the two columns and can assign the wrong meaning.
    with pdfplumber.open(path) as document:
        for page in document.pages:
            for table in page.extract_tables():
                last_no = [None, None]
                for row in table:
                    if not row:
                        continue
                    for column, start in enumerate((0, 4)):
                        cells = list(row[start : start + 3])
                        if len(cells) < 3:
                            continue
                        raw_no, raw_word, raw_meaning = (clean_text(str(cell or "")) for cell in cells)
                        word = raw_word.strip()
                        if not re.fullmatch(r"[A-Za-z][A-Za-z'-]{1,30}", word):
                            continue
                        try:
                            no = int(raw_no)
                            last_no[column] = no
                        except ValueError:
                            if last_no[column] is None:
                                continue
                            no = last_no[column] + 1
                            last_no[column] = no
                        if not (1 <= no <= 500) or word.lower() in {"word", "meaning", "date", "title"}:
                            continue
                        meaning = clean_text(raw_meaning)
                        candidates.setdefault(
                            no,
                            {
                                "no": no,
                                "word": word,
                                "source_vocab_pdf": path.name,
                                "dictionary_meaning": meaning,
                                "original_fragment": clean_text(f"{no} {word} {meaning}"),
                            },
                        )

    if candidates:
        return [candidates[key] for key in sorted(candidates)]

    text = read_pdfplumber_text(path)
    for match in re.finditer(r"(?<![\w.])(\d{1,3})\s+([A-Za-z][A-Za-z'-]{1,30})(?=\s)", text):
        no = int(match.group(1))
        word = match.group(2).strip()
        if not (1 <= no <= 500) or word.lower() in {"word", "meaning", "date", "title"}:
            continue
        line_start = text.rfind("\n", 0, match.start()) + 1
        line_end = text.find("\n", match.end())
        if line_end == -1:
            line_end = min(len(text), match.end() + 160)
        fragment = clean_text(text[line_start:line_end])
        candidates.setdefault(
            no,
            {
                "no": no,
                "word": word,
                "source_vocab_pdf": path.name,
                "dictionary_meaning": clean_text(text[match.end() : line_end]),
                "original_fragment": fragment,
            },
        )
    return [candidates[key] for key in sorted(candidates)]


def match_forms(word: str, config: dict[str, Any]) -> list[str]:
    norm = normalize_word(word)
    forms = {norm}
    aliases = config.get("word_aliases", {}).get(norm, [])
    if isinstance(aliases, str):
        aliases = [aliases]
    for alias in aliases:
        forms.add(normalize_word(str(alias)))
    if norm.endswith("y") and len(norm) > 2:
        forms.add(norm[:-1] + "ies")
    if norm.endswith("e"):
        forms.add(norm + "d")
    if not norm.endswith("s"):
        forms.add(norm + "s")
    if not norm.endswith("ed"):
        forms.add(norm + "ed")
    if not norm.endswith("ing"):
        forms.add(norm + "ing")
    return sorted({form for form in forms if form}, key=len, reverse=True)


def context_record(context: ScriptContext, index: int, contexts: list[ScriptContext], pattern: re.Pattern[str]) -> dict[str, Any]:
    sentence = sentence_containing(context.text, pattern) or context.text
    nearby = contexts[max(0, index - 2) : index + 3]
    return {
        "episode": context.label,
        "book_no": context.book_no,
        "speaker": context.speaker,
        "page": context.page,
        "sentence": clean_text(sentence),
        "script_pdf": context.pdf_path.name,
        "script_pdf_path": str(context.pdf_path.relative_to(WORKSPACE_ROOT)),
        "context_lines": [
            {"speaker": line.speaker, "text": line.text}
            for line in nearby
            if line.pdf_path == context.pdf_path
        ],
    }


def find_matching_contexts(word: str, contexts: list[ScriptContext], config: dict[str, Any]) -> list[dict[str, Any]]:
    forms = match_forms(word, config)
    pattern = re.compile(r"(?<![A-Za-z])(" + "|".join(re.escape(form) for form in forms) + r")(?![A-Za-z])", re.I)
    matches = [
        context_record(context, index, contexts, pattern)
        for index, context in enumerate(contexts)
        if pattern.search(context.text)
    ]
    if matches:
        return matches

    override = config.get("context_overrides", {}).get(normalize_word(word), {})
    related_scene = override.get("context_match", "") if isinstance(override, dict) else ""
    if not related_scene:
        return matches
    related_pattern = re.compile(re.escape(str(related_scene)), re.I)
    for index, context in enumerate(contexts):
        if related_pattern.search(context.text):
            return [context_record(context, index, contexts, related_pattern)]
    return matches


def sentence_containing(text: str, pattern: re.Pattern[str]) -> str | None:
    parts = re.split(r"(?<=[.!?])\s+", text)
    for part in parts:
        if pattern.search(part):
            return part
    return text if pattern.search(text) else None


def choose_primary_context(word: str, contexts: list[dict[str, Any]], config: dict[str, Any]) -> dict[str, Any] | None:
    if not contexts:
        return None
    override = config.get("context_overrides", {}).get(normalize_word(word), {})
    preferred_context = override.get("context_match", "") if isinstance(override, dict) else ""
    if preferred_context:
        for context in contexts:
            if str(preferred_context).lower() in context["sentence"].lower():
                return context
    known_hint = override.get("hint", "") if isinstance(override, dict) else ""
    if known_hint:
        hint_tokens = [token.lower() for token in re.findall(r"[A-Za-z]+", known_hint)]
        for context in contexts:
            sentence_lower = context["sentence"].lower()
            if any(token in sentence_lower for token in hint_tokens):
                return context
    return contexts[0]


def dictionary_answer(meaning: str) -> str:
    answer = re.sub(r"\b(?:adj|adv|det|n|num|prep|pron|v|vi|vt)\.\s*", "", meaning, flags=re.I)
    answer = re.sub(r"\[[^\]]+\]", "", answer)
    return clean_text(answer).strip("；，。 ")


def infer_story_answer(word: str, sentence: str, dictionary_meaning: str, config: dict[str, Any]) -> tuple[str, bool]:
    norm = normalize_word(word)
    override = config.get("context_overrides", {}).get(norm)
    if isinstance(override, dict) and override.get("answer"):
        return str(override["answer"]), False

    for pattern, answer, _hint in PHRASE_RULES:
        if pattern.search(sentence):
            return answer, False

    fallback = dictionary_answer(dictionary_meaning)
    if fallback:
        return fallback, False

    return "请补充这个词在故事里的意思", True


def word_pattern(word: str, config: dict[str, Any]) -> re.Pattern[str]:
    forms = match_forms(word, config)
    return re.compile(r"(?<![A-Za-z])(" + "|".join(re.escape(form) for form in forms) + r")(?![A-Za-z])", re.I)


def english_sentence_clue(word: str, sentence: str, config: dict[str, Any]) -> tuple[str, str]:
    pattern = word_pattern(word, config)
    match = pattern.search(sentence)
    if not match:
        return (
            sentence,
            f"词表词是 {word}，但这句用了相近说法。先连着读这句，再看画面：它是在说东西、动作，还是感觉？",
        )

    actual = match.group(0)
    marked = sentence[: match.start()] + f"[{actual}]" + sentence[match.end() :]
    before = sentence[: match.start()].rstrip()
    after = sentence[match.end() :].lstrip()
    before_lower = before.lower()
    next_word = re.match(r"[A-Za-z']+", after)
    previous_word = re.search(r"([A-Za-z']+)\s*$", before)

    if actual.lower().endswith("ly"):
        phrase = f"[{actual}] {next_word.group(0)}" if next_word else f"{previous_word.group(1)} [{actual}]" if previous_word else f"[{actual}]"
        return marked, f"把 `{phrase}` 连着读。先问：这句是在说哪件事做得多、少或怎么样？再看画面选最合适的感觉。"
    if re.search(r"\bthe\s*$", before_lower) and "the more" in sentence.lower():
        return marked, f"把 `the more ... the [{actual}] ...` 连着读。前半句变多时，后半句会怎样变？看画面找答案。"
    if re.search(r"\bnot\s*$", before_lower):
        return marked, f"把 `not [{actual}]` 连着读。`not` 表示不要；这个词是在说前面那个东西什么样？"
    if actual.lower() in {"through", "away", "up", "down", "out", "off", "on"} and re.search(
        r"\b(?:look|looks|looking|go|goes|run|runs|drive|drives|turn|turns|switch|switches)\s*$", before_lower
    ):
        return marked, f"把前面的动词和 `[{actual}]` 连着读，不要拆开。看画面猜：这个动作是往哪里、怎么进行，还是结果怎样？"
    if actual.lower() not in {"through", "away", "up", "down", "out", "off", "on"} and re.search(
        r"\b(?:looks?|seems?|feels?)\s*$", before_lower
    ):
        return marked, f"把前面的人或东西和 `looks [{actual}]` 连着读。指着画面说：它看起来是什么样？"
    if re.search(r"\b(?:am|is|are|was|were|be|been|being)\s*$", before_lower):
        return marked, f"把 `is / are [{actual}]` 连着读。前面的人或东西现在是什么样，还是在做什么？"
    if re.search(r"\b(?:to|can|could|will|would|should|must|may|might)\s*$", before_lower):
        return marked, f"把前面的 `to / can / must` 和 `[{actual}]` 连着读。句中是谁要做这件事？"
    if re.search(r"\b(?:a|an|the|this|that|my|your|his|her|our|their)\s*$", before_lower) and next_word:
        return marked, f"把 `[{actual}] {next_word.group(0)}` 连着读。后一个词说主要的东西；前一个词是在说多少、哪一个，还是它什么样？"
    if re.search(r"\b(?:a|an|the|this|that|my|your|his|her|our|their)\s*$", before_lower):
        return marked, f"把前面的 `a / the` 和 `[{actual}]` 连着读。看画面：这个词在叫哪一个人、东西或地方？"
    if actual.lower().endswith("ing"):
        return marked, f"把 `[{actual}]` 和前后英文一起读。看画面判断：这里是在说正在发生的事，还是一个活动或东西？"
    if actual.lower().endswith("ed"):
        return marked, f"先看这句里是谁，再看 `[{actual}]`。画面里刚刚发生了什么？"
    if next_word:
        return marked, f"把 `[{actual}] {next_word.group(0)}` 连着读。看画面：这两个词是在说东西、动作，还是感觉？"
    return marked, f"把 `[{actual}]` 放回原句读一遍，再指着画面说：它是在说东西、动作，还是感觉？"


def english_inference_prompt(word: str, primary: dict[str, Any] | None, config: dict[str, Any]) -> str:
    override = config.get("context_overrides", {}).get(normalize_word(word), {})
    custom_hint = override.get("inference_hint", "") if isinstance(override, dict) else ""
    if not primary:
        return str(custom_hint).strip() or f"先在点读材料里找 {word}，听它前后连着的英文，再看对应画面。"

    marked_sentence, generated_hint = english_sentence_clue(word, primary["sentence"], config)
    hint = str(custom_hint).strip() or generated_hint
    speaker = primary.get("speaker") or "Speaker"
    return f"英文原句：\n{speaker}: {marked_sentence}\n\n连着读：{hint}"


def is_stale_generated_answer(answer: Any) -> bool:
    text = clean_text(str(answer or ""))
    return text in {"", "卡片", "请补充这个词在故事里的意思"} or text.startswith(("待确认：", "先按词表理解："))


def item_id_for(word: str, primary: dict[str, Any] | None, vocab_pdf: str, no: int) -> str:
    key = "|".join(
        [
            normalize_word(word),
            primary.get("episode", "") if primary else "",
            str(primary.get("page", "")) if primary else "",
            primary.get("sentence", "") if primary else "",
            vocab_pdf,
            str(no),
        ]
    )
    return sha1_text(key)[:16]


def review_key_for(word: str, primary: dict[str, Any] | None) -> str:
    if primary:
        return "|".join(
            [
                normalize_word(word),
                primary.get("episode", ""),
                primary.get("sentence", ""),
            ]
        )
    return "|".join([normalize_word(word), "NO_CONTEXT"])


def review_key_for_item(item: dict[str, Any]) -> str:
    if item.get("sentence"):
        return "|".join(
            [
                normalize_word(str(item.get("word", ""))),
                str(item.get("episode", "")),
                str(item.get("sentence", "")),
            ]
        )
    return "|".join([normalize_word(str(item.get("word", ""))), "NO_CONTEXT"])


def merge_source_info(item: dict[str, Any], vocab_pdf: Path, vocab: dict[str, Any]) -> None:
    source_name = vocab_pdf.name
    sources = item.setdefault("source_vocab_pdfs", [])
    if item.get("source_vocab_pdf") and item["source_vocab_pdf"] not in sources:
        sources.append(item["source_vocab_pdf"])
    if source_name not in sources:
        sources.append(source_name)

    fragments = item.setdefault("original_fragments", [])
    if item.get("original_fragment") and item["original_fragment"] not in fragments:
        fragments.append(item["original_fragment"])
    fragment = vocab.get("original_fragment")
    if fragment and fragment not in fragments:
        fragments.append(fragment)


def render_page_image(pdf_path: Path, page_no: int) -> str | None:
    if fitz is None:
        return None
    IMAGE_DIR.mkdir(parents=True, exist_ok=True)
    safe_name = sha1_text(str(pdf_path.resolve()))[:10]
    output = IMAGE_DIR / f"{safe_name}_p{page_no:03d}.png"
    if output.exists():
        return str(output.relative_to(APP_DIR)).replace("\\", "/")
    try:
        doc = fitz.open(str(pdf_path))
        page = doc.load_page(page_no - 1)
        pix = page.get_pixmap(matrix=fitz.Matrix(1.45, 1.45), alpha=False)
        pix.save(str(output))
        doc.close()
        return str(output.relative_to(APP_DIR)).replace("\\", "/")
    except Exception:
        return None


def load_existing_items() -> dict[str, dict[str, Any]]:
    if not ITEMS_PATH.exists():
        return {}
    data = read_json(ITEMS_PATH, {"items": []})
    return {item["id"]: item for item in data.get("items", []) if "id" in item}


def load_manual_items() -> list[dict[str, Any]]:
    data = read_json(MANUAL_ITEMS_PATH, {"version": 1, "items": []})
    return [item for item in data.get("items", []) if isinstance(item, dict) and item.get("id")]


def save_manual_items(items: list[dict[str, Any]]) -> None:
    write_json(MANUAL_ITEMS_PATH, {"version": 1, "items": items})


def manual_item_from_payload(payload: dict[str, Any]) -> dict[str, Any]:
    word = clean_text(str(payload.get("word", "")))
    if not normalize_word(word):
        raise ValueError("word is required")
    sentence = clean_text(str(payload.get("sentence", "")))
    answer = clean_text(str(payload.get("story_answer", "")))
    hint = clean_text(str(payload.get("scene_hint", "")))
    episode = clean_text(str(payload.get("episode", ""))) or "Manual"
    speaker = clean_text(str(payload.get("speaker", "")))
    item_id = "manual_" + sha1_text("|".join([normalize_word(word), sentence, answer, episode]))[:16]
    return {
        "id": item_id,
        "no": int(payload.get("no") or 0),
        "word": word,
        "normalized_word": normalize_word(word),
        "question": f"{word} 在这个故事里是什么意思？",
        "story_answer": answer or "请补充这个词在故事里的意思",
        "scene_hint": hint or "先读包含目标词的英文原句，再看画面说：它是在说东西、动作，还是感觉？",
        "needs_review": not bool(answer and hint),
        "confidence": "manual",
        "source_vocab_pdf": "manual",
        "original_fragment": "manual entry",
        "episode": episode,
        "speaker": speaker,
        "page": None,
        "sentence": sentence,
        "script_pdf": "",
        "image_path": None,
        "contexts": [],
        "guide": [
            "先指着目标词读完整英文句。",
            "卡住时先看英文结构和英文上下句，不翻中文剧情。",
            "先用画面说它像在讲东西、动作还是感觉，最后再说中文。",
        ],
        "manual": True,
        "user_edited": True,
        "custom_inference_hint": bool(hint),
        "created_at": datetime.now().isoformat(timespec="seconds"),
    }


def create_manual_item(payload: dict[str, Any]) -> dict[str, Any]:
    item = manual_item_from_payload(payload)
    manual_items = load_manual_items()
    manual_items = [existing for existing in manual_items if existing.get("id") != item["id"]]
    manual_items.append(item)
    save_manual_items(sorted(manual_items, key=lambda value: (value.get("episode", ""), value.get("word", ""))))

    data = load_items()
    items = [existing for existing in data.get("items", []) if existing.get("id") != item["id"]]
    items.append(item)
    data["items"] = sorted(items, key=lambda value: (value.get("source_vocab_pdf", ""), value.get("no", 0), value.get("word", "")))
    data.setdefault("stats", {})["manual_items"] = len(manual_items)
    data.setdefault("stats", {})["items"] = len(data["items"])
    data["generated_at"] = datetime.now().isoformat(timespec="seconds")
    write_json(ITEMS_PATH, data)
    return item


def scan_workspace() -> dict[str, Any]:
    DATA_DIR.mkdir(parents=True, exist_ok=True)
    existing_items = load_existing_items()
    existing_review_keys = {review_key_for_item(item): item for item in existing_items.values()}
    existing_source_keys = {
        (normalize_word(str(item.get("word", ""))), str(item.get("source_vocab_pdf", "")), item.get("no")): item
        for item in existing_items.values()
        if item.get("source_vocab_pdf") and item.get("no")
    }
    existing_number_keys: dict[tuple[str, Any], list[dict[str, Any]]] = {}
    for item in existing_items.values():
        if item.get("no"):
            existing_number_keys.setdefault((normalize_word(str(item.get("word", ""))), item["no"]), []).append(item)
    config = load_config()

    pdfs = [
        path
        for path in WORKSPACE_ROOT.rglob("*.pdf")
        if "review_system" not in path.parts and "tmp" not in path.parts
    ]
    classifications = {str(path): classify_pdf(path) for path in pdfs}

    script_contexts: list[ScriptContext] = []
    script_files: list[Path] = []
    vocab_files: list[Path] = []
    for path in sorted(pdfs, key=lambda p: p.name.lower()):
        kind = classifications[str(path)]
        if kind == "script":
            script_files.append(path)
            script_contexts.extend(parse_script_contexts(path, config))
        elif kind == "vocab":
            vocab_files.append(path)

    items: list[dict[str, Any]] = []
    seen_review_keys: dict[str, dict[str, Any]] = {}
    for vocab_pdf in sorted(vocab_files, key=lambda p: p.name.lower()):
        for vocab in parse_vocab_words(vocab_pdf):
            word = vocab["word"]
            contexts = find_matching_contexts(word, script_contexts, config)
            primary = choose_primary_context(word, contexts, config)
            sentence = primary["sentence"] if primary else ""
            story_answer, needs_review = infer_story_answer(word, sentence, vocab.get("dictionary_meaning", ""), config)
            scene_hint = english_inference_prompt(word, primary, config)
            review_key = review_key_for(word, primary)
            duplicate = seen_review_keys.get(review_key)
            if duplicate:
                merge_source_info(duplicate, vocab_pdf, vocab)
                continue

            number_matches = existing_number_keys.get((normalize_word(word), vocab["no"]), [])
            existing_item = (
                existing_review_keys.get(review_key)
                or existing_source_keys.get((normalize_word(word), vocab_pdf.name, vocab["no"]))
                or (number_matches[0] if len(number_matches) == 1 else None)
            )
            item_id = existing_item.get("id") if existing_item else item_id_for(word, primary, vocab_pdf.name, vocab["no"])

            image_path = None
            if primary:
                image_path = render_page_image(WORKSPACE_ROOT / primary["script_pdf_path"], primary["page"])

            item = {
                "id": item_id,
                "no": vocab["no"],
                "word": word,
                "normalized_word": normalize_word(word),
                "question": f"{word} 在这个故事里是什么意思？",
                "story_answer": story_answer,
                "scene_hint": scene_hint,
                "needs_review": needs_review,
                "confidence": "needs_check" if needs_review else "checked",
                "source_vocab_pdf": existing_item.get("source_vocab_pdf", vocab_pdf.name) if existing_item else vocab_pdf.name,
                "source_vocab_pdfs": [existing_item.get("source_vocab_pdf", vocab_pdf.name)] if existing_item else [vocab_pdf.name],
                "original_fragment": vocab["original_fragment"],
                "original_fragments": [vocab["original_fragment"]],
                "episode": primary["episode"] if primary else "未匹配到台词",
                "speaker": primary["speaker"] if primary else "",
                "page": primary["page"] if primary else None,
                "sentence": sentence,
                "script_pdf": primary["script_pdf"] if primary else "",
                "image_path": image_path,
                "contexts": contexts[:5],
                "context_lines": primary.get("context_lines", []) if primary else [],
                "guide": [
                    "先指着目标词读完整英文句。",
                    "卡住时先看英文结构和英文上下句，不翻中文剧情。",
                    "先用画面说它像在讲东西、动作还是感觉，最后再说中文。",
                ],
            }

            old = existing_items.get(item_id)
            if old and old.get("user_edited"):
                if not is_stale_generated_answer(old.get("story_answer")):
                    for key in ("story_answer", "needs_review", "confidence"):
                        if key in old:
                            item[key] = old[key]
                if old.get("custom_inference_hint") and old.get("scene_hint"):
                    item["scene_hint"] = old["scene_hint"]
                for key in ("guide",):
                    if key in old:
                        item[key] = old[key]
                item["user_edited"] = True
            merge_source_info(item, vocab_pdf, vocab)
            items.append(item)
            seen_review_keys[review_key] = item

    manual_items = load_manual_items()
    items.extend(manual_items)

    payload = {
        "version": 1,
        "generated_at": datetime.now().isoformat(timespec="seconds"),
        "workspace": str(WORKSPACE_ROOT),
        "project_name": config.get("project_name", "Story Vocabulary Review"),
        "source_files": [file_record(path) for path in sorted(script_files + vocab_files, key=lambda p: p.name.lower())],
        "stats": {
            "scripts": len(script_files),
            "vocab_pdfs": len(vocab_files),
            "script_contexts": len(script_contexts),
            "items": len(items),
            "manual_items": len(manual_items),
            "needs_review": sum(1 for item in items if item["needs_review"]),
            "with_images": sum(1 for item in items if item.get("image_path")),
        },
        "items": sorted(items, key=lambda item: (item["source_vocab_pdf"], item.get("no", 0), item["word"].lower())),
    }
    write_json(ITEMS_PATH, payload)
    return payload


def load_items() -> dict[str, Any]:
    if not ITEMS_PATH.exists():
        return scan_workspace()
    data = read_json(ITEMS_PATH, {"version": 1, "items": []})
    manual_items = load_manual_items()
    if manual_items:
        existing_ids = {item.get("id") for item in data.get("items", [])}
        missing = [item for item in manual_items if item.get("id") not in existing_ids]
        if missing:
            data.setdefault("items", []).extend(missing)
            data.setdefault("stats", {})["manual_items"] = len(manual_items)
            data.setdefault("stats", {})["items"] = len(data["items"])
            write_json(ITEMS_PATH, data)
    return data


if __name__ == "__main__":
    result = scan_workspace()
    print(json.dumps(result["stats"], ensure_ascii=False, indent=2))

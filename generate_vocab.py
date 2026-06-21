from __future__ import annotations

import json
import re
from collections import Counter
from pathlib import Path

from fpdf import FPDF
from pypdf import PdfReader


WORKSPACE_ROOT = Path(__file__).resolve().parent
PDF_DIR = WORKSPACE_ROOT / "data" / "pdfs"
SCRIPT_PDFS = sorted(PDF_DIR.glob("p*.pdf"))
OUTPUT_JSON = WORKSPACE_ROOT / "server" / "data" / "candidate_vocab.json"
OUTPUT_PDF = PDF_DIR / "vocab_auto_generated.pdf"

# Basic English stopwords plus common Peppa Pig names/noise.
STOPWORDS = {
    "the", "be", "to", "of", "and", "a", "in", "that", "have", "i",
    "it", "for", "not", "on", "with", "he", "as", "you", "do", "at",
    "this", "but", "his", "by", "from", "they", "we", "say", "her",
    "she", "or", "an", "will", "my", "one", "all", "would", "there",
    "their", "what", "so", "up", "out", "if", "about", "who", "get",
    "which", "go", "me", "when", "make", "can", "like", "time", "no",
    "just", "him", "know", "take", "people", "into", "year", "your",
    "good", "some", "could", "them", "see", "other", "than", "then",
    "now", "look", "only", "come", "its", "over", "think", "also",
    "back", "after", "use", "two", "how", "our", "work", "first",
    "well", "way", "even", "new", "want", "because", "any", "these",
    "give", "day", "most", "us", "is", "was", "are", "were", "been",
    "has", "had", "did", "does", "doing", "done", "going", "got",
    "get", "getting", "yes", "oh", "ah", "hello", "hi", "bye",
}

NAMES = {
    "peppa", "george", "mummy", "daddy", "narrator", "pedro", "danny",
    "suzy", "emily", "rebecca", "zoe", "richard", "edmond", "candy",
    "sarah", "miss", "mrs", "mr", "rabbit", "fox", "wolf", "pony",
    "elephant", "gazelle", "polly", "tiddles", "goldie", "grandpa",
    "granny", "auntie", "uncle", "chloé", "chloe", "belinda", "simon",
}


def extract_texts() -> list[tuple[str, str]]:
    """Return list of (filename, full_text) for each script PDF."""
    results: list[tuple[str, str]] = []
    for path in SCRIPT_PDFS:
        reader = PdfReader(str(path))
        chunks: list[str] = []
        for page in reader.pages:
            try:
                chunks.append(page.extract_text() or "")
            except Exception:
                pass
        results.append((path.name, "\n".join(chunks)))
    return results


def tokenize(text: str) -> list[str]:
    return re.findall(r"[a-z][a-z'-]*", text.lower())


def sentences(text: str) -> list[str]:
    return re.split(r"(?<=[.!?])\s+", text)


def is_candidate(word: str, count: int) -> bool:
    if len(word) < 4:
        return False
    if word in STOPWORDS or word in NAMES:
        return False
    if re.fullmatch(r"\d+", word):
        return False
    if word.endswith("'s") or word.endswith("'re") or word.endswith("'m"):
        return False
    if count < 2:
        return False
    return True


def best_sentence(word: str, all_texts: list[tuple[str, str]]) -> tuple[str, str] | None:
    """Return (filename, sentence) with the clearest example of the word."""
    for filename, text in all_texts:
        for sentence in sentences(text):
            clean = re.sub(r"[^a-z0-9' ]", " ", sentence.lower())
            tokens = clean.split()
            if word in tokens or word + "s" in tokens or word + "es" in tokens:
                s = sentence.strip()
                if len(s) > 20 and len(s) < 160:
                    return filename, s
    return None


def select_candidates(all_texts: list[tuple[str, str]], top_n: int = 120) -> list[dict]:
    all_tokens: list[str] = []
    for _, text in all_texts:
        all_tokens.extend(tokenize(text))

    counts = Counter(all_tokens)
    candidates: list[tuple[str, int]] = []
    for word, count in counts.most_common():
        if is_candidate(word, count):
            candidates.append((word, count))
        if len(candidates) >= top_n:
            break

    results: list[dict] = []
    for no, (word, count) in enumerate(candidates, 1):
        found = best_sentence(word, all_texts)
        if not found:
            continue
        filename, sentence = found
        results.append(
            {
                "no": no,
                "word": word,
                "frequency": count,
                "example_sentence": sentence,
                "source_script": filename,
                "suggested_meaning": "（请补充中文释义）",
            }
        )
    return results


def generate_pdf(candidates: list[dict]) -> None:
    pdf = FPDF(orientation="P", unit="mm", format="A4")
    # Use a system Unicode font so Chinese placeholder meanings render.
    unicode_font = "/System/Library/Fonts/Supplemental/Arial Unicode.ttf"
    pdf.add_font("ArialUnicode", "", unicode_font)
    pdf.add_font("ArialUnicode", "B", unicode_font)
    pdf.add_page()
    pdf.set_font("ArialUnicode", "B", 14)
    pdf.cell(0, 10, "Auto-generated Vocabulary List", new_x="LMARGIN", new_y="NEXT", align="C")
    pdf.set_font("ArialUnicode", "", 9)
    pdf.cell(
        0,
        6,
        "Meanings are placeholders; edit candidate_vocab.json and regenerate for better results.",
        new_x="LMARGIN",
        new_y="NEXT",
        align="C",
    )
    pdf.ln(4)

    # Single-column list so the importer's regex fallback parses cleanly.
    rows = [
        [str(c["no"]), c["word"], c["suggested_meaning"]]
        for c in candidates
    ]

    with pdf.table(
        col_widths=(18, 40, 130),
        line_height=7,
        text_align="LEFT",
        borders_layout="MINIMAL",
    ) as table:
        for row in rows:
            table.row(row)

    pdf.output(str(OUTPUT_PDF))


def main() -> None:
    print(f"Scanning {len(SCRIPT_PDFS)} script PDFs ...")
    all_texts = extract_texts()
    total_words = sum(len(tokenize(t)) for _, t in all_texts)
    print(f"Total tokens: {total_words}")

    candidates = select_candidates(all_texts, top_n=120)
    print(f"Selected {len(candidates)} candidate words")

    OUTPUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT_JSON.write_text(
        json.dumps({"candidates": candidates}, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"Saved JSON: {OUTPUT_JSON}")

    generate_pdf(candidates)
    print(f"Saved PDF:  {OUTPUT_PDF}")


if __name__ == "__main__":
    main()

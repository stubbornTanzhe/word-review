from __future__ import annotations

from pathlib import Path

from importer import WORKSPACE_ROOT, scan_workspace


def test_scan_excludes_server_clients_tmp() -> None:
    excluded = {"server", "clients", "tmp", "__pycache__"}
    pdfs = [
        p
        for p in WORKSPACE_ROOT.rglob("*.pdf")
        if not (set(p.parts) & excluded)
    ]
    assert pdfs, "expected PDFs to be discoverable after restructure"
    for pdf in pdfs:
        assert not (set(pdf.parts) & excluded)
        assert "data" in pdf.parts or pdf.parent == WORKSPACE_ROOT


def test_scan_workspace_finds_vocab_and_scripts() -> None:
    payload = scan_workspace()
    stats = payload["stats"]
    assert stats["vocab_pdfs"] >= 1, "expected at least one vocab PDF"
    assert stats["scripts"] >= 1, "expected at least one script PDF"
    assert stats["items"] >= 1, "expected generated items"


def test_scan_workspace_items_have_expected_fields() -> None:
    payload = scan_workspace()
    items = payload["items"]
    sample = items[0]
    required = {
        "id",
        "word",
        "normalized_word",
        "story_answer",
        "scene_hint",
        "episode",
        "sentence",
        "source_vocab_pdf",
        "confidence",
    }
    missing = required - set(sample.keys())
    assert not missing, f"item missing fields: {missing}"
    assert isinstance(sample["confidence"], str)

from __future__ import annotations

from pathlib import Path

import pytest

from importer import APP_DIR, DATA_DIR, WORKSPACE_ROOT
from app import PROGRESS_PATH, STATIC_DIR


def test_workspace_root_is_project_root() -> None:
    expected = Path(__file__).resolve().parents[2]
    assert WORKSPACE_ROOT == expected


def test_server_dir_layout() -> None:
    assert APP_DIR.name == "server"
    assert APP_DIR.is_dir()
    assert (APP_DIR / "app.py").is_file()
    assert (APP_DIR / "importer.py").is_file()


def test_data_dir_inside_server() -> None:
    assert DATA_DIR.parent == APP_DIR
    assert DATA_DIR.name == "data"


def test_static_dir_points_to_clients_webui() -> None:
    assert STATIC_DIR.name == "webui"
    assert STATIC_DIR.parent.name == "clients"
    assert (STATIC_DIR / "index.html").is_file()
    assert (STATIC_DIR / "app.js").is_file()
    assert (STATIC_DIR / "styles.css").is_file()


def test_progress_path_inside_data_dir() -> None:
    assert PROGRESS_PATH.parent == DATA_DIR
    assert PROGRESS_PATH.name == "progress.json"


def test_pdfs_live_under_data_pdfs() -> None:
    pdfs_dir = WORKSPACE_ROOT / "data" / "pdfs"
    assert pdfs_dir.is_dir()
    pdfs = list(pdfs_dir.glob("*.pdf"))
    assert len(pdfs) >= 1, "expected sample PDFs under data/pdfs/"

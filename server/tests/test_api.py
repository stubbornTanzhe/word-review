from __future__ import annotations

import json
import socket
import threading
import urllib.error
from http.server import ThreadingHTTPServer
from typing import Any

import pytest
import urllib.request

from app import ReviewHandler


def find_free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


@pytest.fixture(scope="module")
def server_url() -> str:
    port = find_free_port()
    server = ThreadingHTTPServer(("127.0.0.1", port), ReviewHandler)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    yield f"http://127.0.0.1:{port}"
    server.shutdown()
    server.server_close()


def get_json(url: str) -> Any:
    with urllib.request.urlopen(url, timeout=5) as resp:
        return json.loads(resp.read().decode("utf-8"))


def test_root_serves_index_html(server_url: str) -> None:
    with urllib.request.urlopen(server_url + "/", timeout=5) as resp:
        body = resp.read().decode("utf-8")
    assert "<html" in body.lower()
    assert "static/app.js" in body


def test_static_app_js_served(server_url: str) -> None:
    with urllib.request.urlopen(server_url + "/static/app.js", timeout=5) as resp:
        body = resp.read().decode("utf-8")
    assert "fetch" in body or "addEventListener" in body


def test_api_state_returns_items_and_stats(server_url: str) -> None:
    data = get_json(server_url + "/api/state")
    assert "items" in data
    assert "stats" in data
    assert isinstance(data["items"], list)
    assert "today" in data


def test_api_session_returns_due_queue(server_url: str) -> None:
    data = get_json(server_url + "/api/session")
    assert "items" in data
    assert "today" in data
    assert "limit" in data
    assert data["limit"] == 12
    assert len(data["items"]) <= 12


def test_api_session_respects_limit(server_url: str) -> None:
    data = get_json(server_url + "/api/session?limit=3")
    assert data["limit"] == 3
    assert len(data["items"]) <= 3


def test_api_health_returns_ok(server_url: str) -> None:
    data = get_json(server_url + "/api/health")
    assert data["ok"] is True
    assert "today" in data
    assert data["version"] == 1


def test_api_review_round_trip(server_url: str) -> None:
    state = get_json(server_url + "/api/session")
    if not state["items"]:
        return
    item_id = state["items"][0]["id"]
    body = json.dumps({"item_id": item_id, "rating": "good", "retry_done": False}).encode("utf-8")
    req = urllib.request.Request(
        server_url + "/api/review",
        data=body,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=5) as resp:
        result = json.loads(resp.read().decode("utf-8"))
    assert result["item_id"] == item_id
    assert result["rating"] == "good"
    assert result["interval_days"] >= 1


def test_api_review_rejects_unknown_rating(server_url: str) -> None:
    state = get_json(server_url + "/api/session")
    if not state["items"]:
        return
    item_id = state["items"][0]["id"]
    body = json.dumps({"item_id": item_id, "rating": "bogus"}).encode("utf-8")
    req = urllib.request.Request(
        server_url + "/api/review",
        data=body,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        urllib.request.urlopen(req, timeout=5)
        assert False, "expected HTTP 400"
    except urllib.error.HTTPError as exc:
        assert exc.code == 400

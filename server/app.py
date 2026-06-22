from __future__ import annotations

import argparse
import json
import mimetypes
import socket
import threading
import webbrowser
from datetime import date, datetime, timedelta
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

from importer import (
    APP_DIR,
    DATA_DIR,
    ITEMS_PATH,
    create_manual_item,
    load_items,
    load_manual_items,
    save_manual_items,
    scan_workspace,
)


PROJECT_ROOT = APP_DIR.parent
STATIC_DIR = PROJECT_ROOT / "clients" / "webui"
PROGRESS_PATH = DATA_DIR / "progress.json"
EBBINGHAUS_INTERVALS = [1, 2, 4, 7, 15, 30, 60, 90]


def today_iso() -> str:
    return date.today().isoformat()


def parse_date(value: str | None) -> date:
    if not value:
        return date.today()
    try:
        return date.fromisoformat(value)
    except ValueError:
        return date.today()


def read_json(path: Path, fallback: dict) -> dict:
    if not path.exists():
        return fallback
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except Exception:
        return fallback


def write_json(path: Path, payload: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")


def load_progress(items: list[dict]) -> dict:
    progress = read_json(PROGRESS_PATH, {"version": 1, "items": {}})
    entries = progress.setdefault("items", {})
    today = today_iso()
    changed = False
    for item in items:
        if item["id"] not in entries:
            entries[item["id"]] = {
                "box": 0,
                "streak": 0,
                "due": today,
                "last_review": None,
                "last_rating": None,
                "reviews": [],
            }
            changed = True
    valid_ids = {item["id"] for item in items}
    for item_id in list(entries):
        if item_id not in valid_ids:
            entries[item_id]["archived"] = True
            changed = True
    if changed:
        write_json(PROGRESS_PATH, progress)
    return progress


def save_progress(progress: dict) -> None:
    write_json(PROGRESS_PATH, progress)


def item_strength(entry: dict) -> int:
    return int(entry.get("step", entry.get("box", 0))) * 10 + int(entry.get("streak", 0))


def interval_for_step(step: int) -> int:
    if step <= 0:
        return 0
    return EBBINGHAUS_INTERVALS[min(step - 1, len(EBBINGHAUS_INTERVALS) - 1)]


def decorated_items() -> tuple[list[dict], dict]:
    data = load_items()
    items = data.get("items", [])
    progress = load_progress(items)
    entries = progress["items"]
    merged = []
    for item in items:
        entry = entries.get(item["id"], {})
        merged.append({**item, "progress": entry})
    return merged, data


def due_session(limit: int = 12) -> dict:
    items, data = decorated_items()
    today = date.today()
    due = []
    later = []
    for item in items:
        entry = item.get("progress", {})
        due_date = parse_date(entry.get("due"))
        if due_date <= today:
            due.append(item)
        else:
            later.append(item)
    due.sort(
        key=lambda item: (
            parse_date(item["progress"].get("due")).isoformat(),
            item_strength(item["progress"]),
            item.get("no", 0),
        )
    )
    later.sort(key=lambda item: parse_date(item["progress"].get("due")).isoformat())
    selected = due[:limit]
    return {
        "today": today_iso(),
        "limit": limit,
        "items": selected,
        "stats": stats_for(items, data),
        "remaining_due": max(0, len(due) - len(selected)),
        "next_due": later[0]["progress"].get("due") if later else None,
    }


def stats_for(items: list[dict], data: dict) -> dict:
    today = date.today()
    total = len(items)
    due = 0
    learned = 0
    shaky = 0
    new = 0
    needs_review = 0
    for item in items:
        progress = item.get("progress", {})
        if parse_date(progress.get("due")) <= today:
            due += 1
        if not progress.get("reviews"):
            new += 1
        if progress.get("step", progress.get("box", 0)) >= 4:
            learned += 1
        if progress.get("last_rating") in {"again", "hard"} or progress.get("same_day_retry"):
            shaky += 1
        if item.get("needs_review"):
            needs_review += 1
    return {
        "total": total,
        "due": due,
        "new": new,
        "learned": learned,
        "shaky": shaky,
        "needs_review": needs_review,
        "sources": data.get("stats", {}),
        "generated_at": data.get("generated_at"),
    }


def update_review(item_id: str, rating: str, retry_done: bool = False) -> dict:
    items, data = decorated_items()
    item_ids = {item["id"] for item in items}
    if item_id not in item_ids:
        raise KeyError("item not found")
    if rating not in {"again", "hard", "good", "easy"}:
        raise ValueError("bad rating")

    progress = read_json(PROGRESS_PATH, {"version": 1, "items": {}})
    progress.setdefault("items", {})
    entry = progress["items"].setdefault(
        item_id,
        {"box": 0, "streak": 0, "due": today_iso(), "last_review": None, "last_rating": None, "reviews": []},
    )
    now = datetime.now().isoformat(timespec="seconds")
    current_step = int(entry.get("step", entry.get("box", 0)))
    current_streak = int(entry.get("streak", 0))

    if rating == "again":
        next_step = 0
        next_streak = 0
        interval = 1 if retry_done else 0
        same_day_retry = not retry_done
    elif rating == "hard":
        next_step = max(1, min(current_step, 1))
        next_streak = 0
        interval = 1
        same_day_retry = False
    elif rating == "good":
        next_streak = current_streak + 1
        next_step = min(len(EBBINGHAUS_INTERVALS), max(1, current_step + 1))
        interval = interval_for_step(next_step)
        same_day_retry = False
    else:
        next_streak = current_streak + 1
        next_step = min(len(EBBINGHAUS_INTERVALS), max(2, current_step + 2))
        interval = interval_for_step(next_step)
        same_day_retry = False

    due_date = date.today() + timedelta(days=interval)
    entry.update(
        {
            "box": next_step,
            "step": next_step,
            "streak": next_streak,
            "due": due_date.isoformat(),
            "last_review": now,
            "last_rating": rating,
            "last_interval_days": interval,
            "same_day_retry": same_day_retry,
        }
    )
    entry.setdefault("reviews", []).append(
        {
            "time": now,
            "rating": rating,
            "retry_done": retry_done,
            "interval_days": interval,
            "next_due": due_date.isoformat(),
        }
    )
    entry["reviews"] = entry["reviews"][-80:]
    save_progress(progress)
    updated_items, updated_data = decorated_items()
    return {
        "item_id": item_id,
        "rating": rating,
        "next_due": due_date.isoformat(),
        "interval_days": interval,
        "progress": entry,
        "stats": stats_for(updated_items, updated_data),
    }


def update_item(payload: dict) -> dict:
    item_id = payload.get("id")
    data = load_items()
    for item in data.get("items", []):
        if item.get("id") == item_id:
            for key in ("story_answer", "scene_hint"):
                if key in payload and isinstance(payload[key], str):
                    item[key] = payload[key].strip()
            item["needs_review"] = False
            item["confidence"] = "parent_checked"
            item["user_edited"] = True
            write_json(ITEMS_PATH, data)
            if item.get("manual"):
                manual_items = load_manual_items()
                for index, manual_item in enumerate(manual_items):
                    if manual_item.get("id") == item_id:
                        manual_items[index] = item
                        save_manual_items(manual_items)
                        break
            return item
    raise KeyError("item not found")


def add_manual_item(payload: dict) -> dict:
    item = create_manual_item(payload)
    data = load_items()
    load_progress(data.get("items", []))
    return {"ok": True, "item": item, "stats": stats_for(*decorated_items())}


class ReviewHandler(BaseHTTPRequestHandler):
    server_version = "StoryVocabReview/1.0"

    def do_HEAD(self) -> None:
        parsed = urlparse(self.path)
        if parsed.path == "/":
            self.serve_file(STATIC_DIR / "index.html", head_only=True)
            return
        if parsed.path.startswith("/static/"):
            self.serve_file(STATIC_DIR / parsed.path.removeprefix("/static/"), head_only=True)
            return
        if parsed.path.startswith("/data/"):
            self.serve_file(APP_DIR / parsed.path.removeprefix("/"), head_only=True)
            return
        self.send_error(HTTPStatus.NOT_FOUND)

    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        if parsed.path == "/":
            self.serve_file(STATIC_DIR / "index.html")
            return
        if parsed.path.startswith("/static/"):
            self.serve_file(STATIC_DIR / parsed.path.removeprefix("/static/"))
            return
        if parsed.path.startswith("/data/"):
            self.serve_file(APP_DIR / parsed.path.removeprefix("/"))
            return
        if parsed.path == "/api/state":
            items, data = decorated_items()
            self.send_json({"today": today_iso(), "stats": stats_for(items, data), "items": items})
            return
        if parsed.path == "/api/session":
            query = parse_qs(parsed.query)
            limit = int(query.get("limit", ["12"])[0])
            self.send_json(due_session(limit=max(1, min(40, limit))))
            return
        if parsed.path == "/api/health":
            self.send_json({"ok": True, "version": 1, "today": today_iso()})
            return
        self.send_error(HTTPStatus.NOT_FOUND)

    def do_POST(self) -> None:
        parsed = urlparse(self.path)
        try:
            if parsed.path == "/api/scan":
                data = scan_workspace()
                items = data.get("items", [])
                load_progress(items)
                self.send_json({"ok": True, "stats": data.get("stats"), "generated_at": data.get("generated_at")})
                return
            if parsed.path == "/api/review":
                payload = self.read_json_body()
                self.send_json(
                    update_review(
                        str(payload.get("item_id", "")),
                        str(payload.get("rating", "")),
                        bool(payload.get("retry_done", False)),
                    )
                )
                return
            if parsed.path == "/api/item":
                payload = self.read_json_body()
                self.send_json(update_item(payload))
                return
            if parsed.path == "/api/manual-item":
                payload = self.read_json_body()
                self.send_json(add_manual_item(payload))
                return
            if parsed.path == "/api/reset-progress":
                write_json(PROGRESS_PATH, {"version": 1, "items": {}})
                items, data = decorated_items()
                self.send_json({"ok": True, "stats": stats_for(items, data)})
                return
        except Exception as exc:
            self.send_json({"ok": False, "error": str(exc)}, status=400)
            return
        self.send_error(HTTPStatus.NOT_FOUND)

    def read_json_body(self) -> dict:
        length = int(self.headers.get("Content-Length", "0"))
        if length <= 0:
            return {}
        raw = self.rfile.read(length).decode("utf-8")
        return json.loads(raw)

    def serve_file(self, path: Path, head_only: bool = False) -> None:
        try:
            resolved = path.resolve()
            if not resolved.exists() or not resolved.is_file():
                self.send_error(HTTPStatus.NOT_FOUND)
                return
            content = resolved.read_bytes()
            mime = mimetypes.guess_type(str(resolved))[0] or "application/octet-stream"
            self.send_response(HTTPStatus.OK)
            self.send_header("Content-Type", f"{mime}; charset=utf-8" if mime.startswith("text/") else mime)
            self.send_header("Content-Length", str(len(content)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            if not head_only:
                self.wfile.write(content)
        except OSError:
            self.send_error(HTTPStatus.INTERNAL_SERVER_ERROR)

    def send_json(self, payload: dict, status: int = 200) -> None:
        content = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(content)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(content)

    def log_message(self, format: str, *args: object) -> None:
        return


def port_available(host: str, port: int) -> bool:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.settimeout(0.2)
        return sock.connect_ex((host, port)) != 0


def choose_port(host: str, preferred: int) -> int:
    for port in range(preferred, preferred + 30):
        if port_available(host, port):
            return port
    raise RuntimeError("No free port found")


def detect_lan_addresses() -> list[str]:
    addresses: list[str] = []
    try:
        hostname = socket.gethostname()
        infos = socket.getaddrinfo(hostname, None, proto=socket.IPPROTO_TCP)
        for info in infos:
            ip = info[4][0]
            if ":" in ip:
                continue
            if ip.startswith("127.") or ip in addresses:
                continue
            addresses.append(ip)
    except Exception:
        pass
    return addresses


def main() -> None:
    parser = argparse.ArgumentParser(description="Story vocabulary review system")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", default=8765, type=int)
    parser.add_argument("--open", action="store_true")
    parser.add_argument("--no-scan", action="store_true")
    parser.add_argument(
        "--lan",
        action="store_true",
        help="Bind to 0.0.0.0 so tablets on the same Wi-Fi can reach the server",
    )
    args = parser.parse_args()

    host = "0.0.0.0" if args.lan else args.host

    if not args.no_scan:
        result = scan_workspace()
        load_progress(result.get("items", []))
        print(f"Loaded {result['stats']['items']} cards from {result['stats']['vocab_pdfs']} vocab PDF(s).")

    port = choose_port(host, args.port)
    url = f"http://{host}:{port}"
    server = ThreadingHTTPServer((host, port), ReviewHandler)
    print(f"Story vocabulary review is running at {url}")
    if host == "0.0.0.0":
        lan_ips = detect_lan_addresses()
        if lan_ips:
            print("Clients on the same Wi-Fi can use one of:")
            for ip in lan_ips:
                print(f"  http://{ip}:{port}")
            print("Tip: Android app's Settings -> Server URL should point there.")
        else:
            print("Could not detect a LAN address; clients may not reach this server.")
    if args.open:
        target = f"http://127.0.0.1:{port}"
        threading.Timer(0.8, lambda: webbrowser.open(target)).start()
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("Stopping review system.")
    finally:
        server.server_close()


if __name__ == "__main__":
    main()

"""Small shared demo API. Standard library only; not a production dating service."""
import argparse
import base64
import binascii
import hashlib
import json
import secrets
import sqlite3
from contextlib import contextmanager
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse, parse_qs

HERE = Path(__file__).resolve().parent
DATA = HERE / "data"
DB = DATA / "dating.sqlite3"
INVITES = DATA / "invites.json"

SEED = [
    ("you", "Участник 1", 25, "Книги, прогулки", "Переписка без спешки", "Тихое кафе", "Можно ответить позже", "Тихое место"),
    ("friend1", "Участник 2", 26, "Музыка, настольные игры", "Прямые вопросы", "Прогулка", "Договоримся заранее", "Прогулка без толпы"),
    ("friend2", "Участник 3", 24, "Кино, растения", "Можно отвечать позже", "Онлайн-звонок", "Можно ответить позже", "Онлайн"),
    ("mira", "Мира", 25, "Книги, коты", "Люблю ясные договорённости", "Тихое кафе", "В течение дня", "Без громкой музыки"),
    ("alex", "Алекс", 27, "Музеи, настолки", "Удобно назначить время ответа", "Парк", "Договоримся заранее", "Без толпы"),
    ("sasha", "Саша", 24, "Рисование, кино", "Предпочитаю прямые вопросы", "Онлайн-звонок", "Можно ответить позже", "Сначала онлайн"),
    ("lisa", "Лиза", 29, "Растения, прогулки, плёночная фотография", "Люблю обмениваться снимками и историями о них", "Ботанический сад", "Обычно после работы", "На улице или в оранжерее"),
    ("ilya", "Илья", 31, "Книги, настольные игры, история", "Начни с книги, которую хочется перечитать", "Книжный магазин и кофе", "Захожу раз в пару дней", "За столиком у окна"),
    ("aya", "Ая", 26, "Музеи, кино, коллажи", "Лучше один вопрос за раз", "Выставка на полчаса", "Чаще пишу утром", "Без вспышек и громких звуков"),
    ("timur", "Тимур", 28, "Прогулки, велосипеды, карты", "Мне проще разговаривать, когда идём рядом", "Прогулка у реки", "Можно написать в любое время", "Люблю знать маршрут заранее"),
    ("vera", "Вера", 32, "Керамика, коты, книги", "Можно вместе что-то делать и иногда молчать", "Мастерская керамики", "В будни отвечаю медленно", "Небольшая группа"),
    ("lev", "Лев", 25, "Музыка, кино, синтезаторы", "Предлагаю для начала обменяться треками", "Послушать альбом онлайн", "По вечерам", "В наушниках, со своей громкостью"),
]

DEMO_PURPOSES = {
    "lisa": "Ищу компанию для фотопрогулок",
    "ilya": "Хочу отношений, начнём с переписки",
    "aya": "Дружба и совместные походы в музеи",
    "timur": "Знакомства с перспективой отношений",
    "vera": "Ищу друзей для творческих выходных",
    "lev": "Пока просто общение",
}


def digest(code):
    return hashlib.sha256(code.encode("utf-8")).hexdigest()


@contextmanager
def connect(db=DB):
    con = sqlite3.connect(db, timeout=10)
    con.row_factory = sqlite3.Row
    con.execute("PRAGMA foreign_keys=ON")
    try:
        yield con
        con.commit()
    finally:
        con.close()


def init_db(db=DB, invites=INVITES):
    db.parent.mkdir(parents=True, exist_ok=True)
    with connect(db) as con:
        con.executescript("""
        CREATE TABLE IF NOT EXISTS profiles (
            id TEXT PRIMARY KEY, name TEXT NOT NULL, age INTEGER NOT NULL,
            interests TEXT NOT NULL, communication TEXT NOT NULL,
            first_meeting TEXT NOT NULL, invite_hash TEXT UNIQUE,
            reply_pace TEXT NOT NULL DEFAULT '', sensory_preferences TEXT NOT NULL DEFAULT ''
        );
        CREATE TABLE IF NOT EXISTS likes (
            from_id TEXT NOT NULL REFERENCES profiles(id),
            to_id TEXT NOT NULL REFERENCES profiles(id),
            PRIMARY KEY (from_id, to_id), CHECK (from_id <> to_id)
        );
        CREATE TABLE IF NOT EXISTS messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            sender_id TEXT NOT NULL REFERENCES profiles(id),
            recipient_id TEXT NOT NULL REFERENCES profiles(id),
            body TEXT NOT NULL,
            created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
            read_at TEXT,
            CHECK (sender_id <> recipient_id)
        );
        CREATE INDEX IF NOT EXISTS messages_pair_idx ON messages(sender_id, recipient_id, id);
        CREATE TABLE IF NOT EXISTS photos (
            profile_id TEXT PRIMARY KEY REFERENCES profiles(id),
            mime TEXT NOT NULL, data BLOB NOT NULL
        );
        """)
        if "share_read" not in {r[1] for r in con.execute("PRAGMA table_info(messages)")}:
            con.execute("ALTER TABLE messages ADD COLUMN share_read INTEGER NOT NULL DEFAULT 1")
        columns = {r[1] for r in con.execute("PRAGMA table_info(profiles)")}
        if "purpose" not in columns:
            con.execute("ALTER TABLE profiles ADD COLUMN purpose TEXT NOT NULL DEFAULT ''")
        if "reply_pace" not in columns:
            con.execute("ALTER TABLE profiles ADD COLUMN reply_pace TEXT NOT NULL DEFAULT ''")
        if "sensory_preferences" not in columns:
            con.execute("ALTER TABLE profiles ADD COLUMN sensory_preferences TEXT NOT NULL DEFAULT ''")
        if "reply_pace" not in columns or "sensory_preferences" not in columns:
            for row in SEED:
                con.execute("UPDATE profiles SET reply_pace=?, sensory_preferences=? WHERE id=?",
                            (row[6], row[7], row[0]))
        for row in SEED:
            con.execute("INSERT OR IGNORE INTO profiles (id,name,age,interests,communication,first_meeting,reply_pace,sensory_preferences,purpose) VALUES (?,?,?,?,?,?,?,?,?)",
                        (*row, DEMO_PURPOSES.get(row[0], "")))
        if not invites.exists():
            codes = {pid: secrets.token_urlsafe(18) for pid in ("you", "friend1", "friend2")}
            invites.write_text(json.dumps(codes, ensure_ascii=False, indent=2), encoding="utf-8")
            for pid, code in codes.items():
                con.execute("UPDATE profiles SET invite_hash=? WHERE id=?", (digest(code), pid))
            # One synthetic example makes the mutual-interest path easy to show.
            con.execute("INSERT OR IGNORE INTO likes VALUES ('mira','you')")
        else:
            codes = json.loads(invites.read_text(encoding="utf-8"))
            for pid, code in codes.items():
                con.execute("UPDATE profiles SET invite_hash=? WHERE id=?", (digest(code), pid))
    return codes


def profile(row):
    return {"id": row["id"], "name": row["name"], "age": row["age"],
            "interests": row["interests"], "communication": row["communication"],
            "firstMeeting": row["first_meeting"], "replyPace": row["reply_pace"],
            "purpose": row["purpose"], "sensoryPreferences": row["sensory_preferences"]}


def authenticate(con, code):
    if not code:
        return None
    row = con.execute("SELECT id FROM profiles WHERE invite_hash=?", (digest(code),)).fetchone()
    return row["id"] if row else None


def profiles_for(con, user):
    rows = con.execute("SELECT * FROM profiles WHERE id<>? ORDER BY id", (user,)).fetchall()
    outgoing = {r[0] for r in con.execute("SELECT to_id FROM likes WHERE from_id=?", (user,))}
    incoming = {r[0] for r in con.execute("SELECT from_id FROM likes WHERE to_id=?", (user,))}
    return [{**profile(r), "likedByMe": r["id"] in outgoing,
             "matched": r["id"] in outgoing and r["id"] in incoming} for r in rows]


def is_match(con, user, peer):
    return con.execute("""SELECT 1 FROM likes a JOIN likes b
        ON a.from_id=b.to_id AND a.to_id=b.from_id
        WHERE a.from_id=? AND a.to_id=?""", (user, peer)).fetchone() is not None


def message(row, viewer=None):
    return {"id": row["id"], "senderId": row["sender_id"],
            "recipientId": row["recipient_id"], "text": row["body"],
            "createdAt": row["created_at"], "read": row["read_at"] is not None and
            (viewer == row["recipient_id"] or bool(row["share_read"]))}


class Handler(BaseHTTPRequestHandler):
    db_path = DB

    def respond(self, status, value):
        body = json.dumps(value, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def respond_photo(self, mime, body):
        self.send_response(200)
        self.send_header("Content-Type", mime)
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def body_json(self, max_size=16384):
        size = int(self.headers.get("Content-Length", "0"))
        if size < 1 or size > max_size:
            raise ValueError("Invalid body size")
        value = json.loads(self.rfile.read(size))
        if not isinstance(value, dict):
            raise ValueError("Expected JSON object")
        return value

    def handle_api(self, method):
        path = urlparse(self.path).path
        if path == "/health" and method == "GET":
            return self.respond(200, {"status": "ok"})
        try:
            with connect(self.db_path) as con:
                if path == "/api/session" and method == "POST":
                    code = str(self.body_json().get("code", ""))
                    user = authenticate(con, code)
                    if not user:
                        return self.respond(401, {"error": "Неверный код приглашения"})
                    return self.respond(200, {"me": profile(con.execute("SELECT * FROM profiles WHERE id=?", (user,)).fetchone())})
                auth = self.headers.get("Authorization", "")
                code = auth[7:] if auth.startswith("Bearer ") else ""
                user = authenticate(con, code)
                if not user:
                    return self.respond(401, {"error": "Нужен код приглашения"})
                if path == "/api/me/photo" and method == "DELETE":
                    con.execute("DELETE FROM photos WHERE profile_id=?", (user,))
                    return self.respond(200, {"ok": True})
                if path == "/api/me/photo" and method == "POST":
                    payload = self.body_json(2_100_000)
                    try:
                        raw = base64.b64decode(payload.get("data", ""), validate=True)
                    except (ValueError, binascii.Error, TypeError):
                        return self.respond(400, {"error": "Некорректное фото"})
                    if not 100 <= len(raw) <= 1_500_000 or not (raw.startswith(b"\xff\xd8\xff") and raw.endswith(b"\xff\xd9")):
                        return self.respond(400, {"error": "Выберите фото JPEG до 1,5 МБ"})
                    con.execute("INSERT OR REPLACE INTO photos(profile_id,mime,data) VALUES (?,?,?)",
                                (user, "image/jpeg", raw))
                    return self.respond(200, {"ok": True})
                if path.startswith("/api/photos/") and method == "GET":
                    target = path.removeprefix("/api/photos/")
                    row = con.execute("SELECT mime,data FROM photos WHERE profile_id=?", (target,)).fetchone()
                    return self.respond_photo(row["mime"], row["data"]) if row else self.respond(404, {"error": "Фото не найдено"})
                if path == "/api/me" and method == "GET":
                    return self.respond(200, {"me": profile(con.execute("SELECT * FROM profiles WHERE id=?", (user,)).fetchone())})
                if path == "/api/me" and method == "PUT":
                    data = self.body_json()
                    name = str(data.get("name", "")).strip()
                    interests = str(data.get("interests", "")).strip()
                    communication = str(data.get("communication", "")).strip()
                    meeting = str(data.get("firstMeeting", "")).strip()
                    current = con.execute("SELECT * FROM profiles WHERE id=?", (user,)).fetchone()
                    pace = str(data.get("replyPace", current["reply_pace"])).strip()
                    sensory = str(data.get("sensoryPreferences", current["sensory_preferences"])).strip()
                    purpose = data.get("purpose", current["purpose"])
                    if not isinstance(purpose, str) or len(purpose.strip()) > 120:
                        raise ValueError("Invalid purpose")
                    age = data.get("age")
                    if not (1 <= len(name) <= 60 and 1 <= len(interests) <= 200 and
                            1 <= len(communication) <= 200 and 1 <= len(meeting) <= 200 and
                            len(pace) <= 120 and len(sensory) <= 120 and
                            type(age) is int and 18 <= age <= 100):
                        return self.respond(400, {"error": "Заполните все поля; возраст от 18 до 100 лет"})
                    con.execute("UPDATE profiles SET name=?,age=?,interests=?,communication=?,first_meeting=?,reply_pace=?,sensory_preferences=?,purpose=? WHERE id=?",
                                (name, age, interests, communication, meeting, pace, sensory, purpose.strip(), user))
                    return self.respond(200, {"me": profile(con.execute("SELECT * FROM profiles WHERE id=?", (user,)).fetchone())})
                if path == "/api/profiles" and method == "GET":
                    return self.respond(200, {"profiles": profiles_for(con, user)})
                if path == "/api/chats" and method == "GET":
                    chats = []
                    for peer in (p for p in profiles_for(con, user) if p["matched"]):
                        last = con.execute("""SELECT * FROM messages WHERE
                            (sender_id=? AND recipient_id=?) OR (sender_id=? AND recipient_id=?)
                            ORDER BY id DESC LIMIT 1""", (user, peer["id"], peer["id"], user)).fetchone()
                        unread = con.execute("""SELECT COUNT(*) FROM messages WHERE
                            sender_id=? AND recipient_id=? AND read_at IS NULL""", (peer["id"], user)).fetchone()[0]
                        chats.append({"profile": peer, "lastMessage": message(last) if last else None,
                                      "unreadCount": unread})
                    chats.sort(key=lambda c: c["lastMessage"]["id"] if c["lastMessage"] else 0, reverse=True)
                    return self.respond(200, {"chats": chats})
                if path.startswith("/api/chats/"):
                    parts = path.split("/")
                    if len(parts) not in (4, 5) or (len(parts) == 5 and parts[4] != "read"):
                        return self.respond(404, {"error": "Неизвестный адрес"})
                    peer = parts[3]
                    if not is_match(con, user, peer):
                        return self.respond(403, {"error": "Переписка доступна после взаимной симпатии"})
                    if len(parts) == 5 and method == "POST":
                        payload = self.body_json()
                        ids = payload.get("ids")
                        share = payload.get("share") is True
                        if (not isinstance(ids, list) or not 1 <= len(ids) <= 200 or
                                any(type(i) is not int or not 0 < i < 2**63 for i in ids)):
                            raise ValueError("Invalid message ids")
                        placeholders = ",".join("?" for _ in ids)
                        con.execute(f"""UPDATE messages SET share_read=?, read_at=strftime('%Y-%m-%dT%H:%M:%fZ','now')
                            WHERE sender_id=? AND recipient_id=? AND read_at IS NULL AND id IN ({placeholders})""", (share, peer, user, *ids))
                        return self.respond(200, {"ok": True})
                    if len(parts) == 4 and method == "GET":
                        before = int(parse_qs(urlparse(self.path).query).get("before", [2**63-1])[0])
                        if not 0 < before < 2**63:
                            raise ValueError("Invalid cursor")
                        rows = con.execute("""SELECT * FROM messages WHERE id < ? AND (
                            (sender_id=? AND recipient_id=?) OR (sender_id=? AND recipient_id=?)
                            ) ORDER BY id DESC LIMIT 200""", (before, user, peer, peer, user)).fetchall()
                        return self.respond(200, {"messages": [message(r, user) for r in reversed(rows)]})
                    if len(parts) == 4 and method == "POST":
                        content = str(self.body_json().get("text", "")).strip()
                        if not 1 <= len(content) <= 1000:
                            return self.respond(400, {"error": "Сообщение: от 1 до 1000 символов"})
                        cursor = con.execute("INSERT INTO messages(sender_id,recipient_id,body) VALUES (?,?,?)",
                                             (user, peer, content))
                        row = con.execute("SELECT * FROM messages WHERE id=?", (cursor.lastrowid,)).fetchone()
                        return self.respond(201, {"message": message(row)})
                    return self.respond(404, {"error": "Неизвестный адрес"})
                if path.startswith("/api/likes/") and method in ("POST", "DELETE"):
                    target = path.removeprefix("/api/likes/")
                    if target == user or not con.execute("SELECT 1 FROM profiles WHERE id=?", (target,)).fetchone():
                        return self.respond(400, {"error": "Профиль не найден"})
                    if method == "POST":
                        con.execute("INSERT OR IGNORE INTO likes VALUES (?,?)", (user, target))
                    else:
                        con.execute("DELETE FROM likes WHERE from_id=? AND to_id=?", (user, target))
                    item = next(p for p in profiles_for(con, user) if p["id"] == target)
                    return self.respond(200, {"profile": item})
                return self.respond(404, {"error": "Неизвестный адрес"})
        except (ValueError, json.JSONDecodeError):
            return self.respond(400, {"error": "Некорректный запрос"})

    def do_GET(self):
        self.handle_api("GET")

    def do_POST(self):
        self.handle_api("POST")

    def do_PUT(self):
        self.handle_api("PUT")

    def do_DELETE(self):
        self.handle_api("DELETE")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()
    codes = init_db()
    print("Demo invite codes (share each code privately):", flush=True)
    for pid, code in codes.items():
        print(f"  {pid}: {code}", flush=True)
    print(f"Server: http://{args.host}:{args.port}", flush=True)
    ThreadingHTTPServer((args.host, args.port), Handler).serve_forever()


if __name__ == "__main__":
    main()

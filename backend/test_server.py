import json
import base64
import sqlite3
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer
from pathlib import Path

from server import Handler, connect, init_db


class ServerTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        base = Path(self.tmp.name)
        self.db = base / "test.sqlite3"
        self.codes = init_db(self.db, base / "invites.json")
        class TestHandler(Handler):
            db_path = self.db
        self.httpd = ThreadingHTTPServer(("127.0.0.1", 0), TestHandler)
        self.thread = threading.Thread(target=self.httpd.serve_forever, daemon=True)
        self.thread.start()
        self.url = f"http://127.0.0.1:{self.httpd.server_port}"

    def tearDown(self):
        self.httpd.shutdown()
        self.httpd.server_close()
        self.thread.join()
        self.tmp.cleanup()

    def request(self, method, path, code=None, data=None):
        headers = {}
        if code:
            headers["Authorization"] = f"Bearer {code}"
        if data is not None:
            headers["Content-Type"] = "application/json"
            data = json.dumps(data).encode()
        req = urllib.request.Request(self.url + path, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req) as response:
                return response.status, json.load(response)
        except urllib.error.HTTPError as error:
            return error.code, json.load(error)

    def test_more_demo_profiles_on_existing_database(self):
        with connect(self.db) as con:
            con.execute("DELETE FROM profiles WHERE id='lisa'")
            con.execute("UPDATE profiles SET name='Test' WHERE id='you'")
        for _ in range(2):
            init_db(self.db, self.db.parent / "invites.json")
        profiles = self.request("GET", "/api/profiles", self.codes["you"])[1]["profiles"]
        self.assertEqual(len(profiles), 11)
        by_id = {p["id"]: p for p in profiles}
        for pid in ("lisa", "ilya", "aya", "timur", "vera", "lev"):
            self.assertTrue(by_id[pid]["purpose"])
        self.assertEqual(self.request("GET", "/api/me", self.codes["you"])[1]["me"]["name"], "Test")

    def matched_pair(self):
        a, b = self.codes["you"], self.codes["friend1"]
        self.request("POST", "/api/likes/friend1", a)
        self.request("POST", "/api/likes/you", b)
        self.request("POST", "/api/chats/friend1", a, {"text": "Hello"})
        return a, b

    def test_visibility(self):
        a, b = self.matched_pair()
        def peer():
            return self.request("GET", "/api/chats", b)[1]["chats"][0]["profile"]
        details = {"passport": {"calls": "Text first"}, "battery": "slow",
                   "topic": "Python", "story": "I make games"}
        self.assertEqual(self.request("PUT", "/api/me/details", a, details)[0], 200)
        self.assertNotIn("passport", peer())
        self.assertEqual(peer()["battery"], "slow")
        self.assertEqual(peer()["story"], "I make games")
        self.request("PUT", "/api/me/details", a, {"showPassport": True})
        self.assertEqual(peer()["passport"], details["passport"])
        feed = self.request("GET", "/api/profiles", b)[1]["profiles"]
        self.assertFalse(any("battery" in p for p in feed))
        for data in [{"battery": "xyz"}, {"paused": 1}, {"passport": {"calls": 1}}, {"story": ""}]:
            self.assertEqual(self.request("PUT", "/api/me/details", a, data)[0], 400)

    def test_battery_levels_are_private_and_can_be_hidden(self):
        a, b = self.matched_pair()
        for value in (0, 37, 100, ""):
            status, body = self.request("PUT", "/api/me/details", a, {"battery": value})
            self.assertEqual(status, 200)
            self.assertEqual(body["me"]["battery"], value)
            self.assertEqual(self.request("GET", "/api/chats", b)[1]["chats"][0]["profile"]["battery"], value)
            self.assertFalse(any("battery" in p for p in self.request("GET", "/api/profiles", b)[1]["profiles"]))
        for value in (-1, 101, 0.5, True, "37", None):
            self.assertEqual(self.request("PUT", "/api/me/details", a, {"battery": value})[0], 400)

    def test_chat_photo_visibility_and_cleanup(self):
        a, b = self.matched_pair()
        jpeg = b"\xff\xd8\xff" + b"0" * 200 + b"\xff\xd9"
        upload = {"photo": base64.b64encode(jpeg).decode()}
        self.assertEqual(self.request("POST", "/api/chats/friend1", a, {"photo": "bad"})[0], 400)
        self.assertEqual(self.request("POST", "/api/chats/friend2", a, upload)[0], 403)
        status, data = self.request("POST", "/api/chats/friend1", a, upload)
        self.assertEqual(status, 201)
        self.assertTrue(data["message"]["hasPhoto"])
        self.assertNotIn("photo", data["message"])
        path = "/api/attachments/" + str(data["message"]["id"])
        for code in (a, b):
            req = urllib.request.Request(self.url + path, headers={"Authorization": "Bearer " + code})
            with urllib.request.urlopen(req) as response:
                self.assertEqual(response.read(), jpeg)
        self.assertEqual(self.request("GET", path, self.codes["friend2"])[0], 404)
        self.request("POST", "/api/blocks/friend1", a)
        self.assertEqual(self.request("GET", path, b)[0], 404)
        self.request("DELETE", "/api/me", a)
        with connect(self.db) as con:
            self.assertEqual(con.execute("SELECT COUNT(*) FROM attachments").fetchone()[0], 0)

    def test_pause_keeps_chat(self):
        a, b = self.matched_pair()
        self.request("PUT", "/api/me/details", a, {"paused": True})
        self.assertEqual(self.request("GET", "/api/profiles", a)[1]["profiles"], [])
        self.assertFalse(any(p["id"] == "you" for p in self.request("GET", "/api/profiles", b)[1]["profiles"]))
        self.assertEqual(self.request("POST", "/api/likes/you", self.codes["friend2"])[0], 403)
        self.assertEqual(self.request("GET", "/api/chats/you", b)[0], 200)
        self.assertEqual(len(self.request("GET", "/api/chats", b)[1]["chats"]), 1)
        self.request("PUT", "/api/me/details", a, {"paused": False})
        self.assertTrue(self.request("GET", "/api/profiles", a)[1]["profiles"])

    def test_block_and_unblock(self):
        a, b = self.matched_pair()
        self.request("POST", "/api/blocks/friend1", a)
        self.assertIn("friend1", self.request("GET", "/api/blocks", a)[1]["names"])
        for code, pid in ((a, "friend1"), (b, "you")):
            self.assertEqual(self.request("GET", "/api/chats", code)[1]["chats"], [])
            self.assertEqual(self.request("GET", "/api/chats/"+pid, code)[0], 403)
            self.assertEqual(self.request("POST", "/api/chats/"+pid, code, {"text":"hi"})[0], 403)
            self.assertEqual(self.request("POST", "/api/likes/"+pid, code)[0], 403)
            self.assertFalse(any(p["id"] == pid for p in self.request("GET", "/api/profiles", code)[1]["profiles"]))
        self.request("DELETE", "/api/blocks/friend1", a)
        self.assertEqual(self.request("GET", "/api/chats/you", b)[0], 403)
        self.assertEqual(self.request("POST", "/api/likes/you", b)[0], 200)

    def test_deleted_account_stays_deleted(self):
        a, b = self.matched_pair()
        self.request("POST", "/api/blocks/lev", a)
        self.assertEqual(self.request("DELETE", "/api/me", a)[0], 200)
        codes = init_db(self.db, self.db.parent / "invites.json")
        self.assertNotIn("you", codes)
        self.assertEqual(self.request("GET", "/api/me", a)[0], 401)
        self.assertEqual(self.request("GET", "/api/me", b)[0], 200)
        with connect(self.db) as con:
            self.assertEqual(con.execute("SELECT count(*) FROM messages").fetchone()[0], 0)
            self.assertEqual(con.execute("SELECT count(*) FROM blocks").fetchone()[0], 0)

    def test_login_and_mutual_interest(self):
        code = self.codes["you"]
        status, response = self.request("POST", "/api/session", data={"code": code})
        self.assertEqual(status, 200)
        self.assertEqual(response["me"]["id"], "you")
        status, response = self.request("POST", "/api/likes/mira", code)
        self.assertEqual(status, 200)
        self.assertTrue(response["profile"]["matched"])
        status, response = self.request("DELETE", "/api/likes/mira", code)
        self.assertEqual(status, 200)
        self.assertFalse(response["profile"]["matched"])

    def test_friends_share_persistent_state_and_invalid_code_fails(self):
        self.assertEqual(self.request("GET", "/api/profiles", "wrong")[0], 401)
        self.request("POST", "/api/likes/friend2", self.codes["friend1"])
        status, response = self.request("POST", "/api/likes/friend1", self.codes["friend2"])
        self.assertEqual(status, 200)
        self.assertTrue(response["profile"]["matched"])
        with connect(self.db) as con:
            count = con.execute("SELECT COUNT(*) FROM likes WHERE from_id='friend1' AND to_id='friend2'").fetchone()[0]
        self.assertEqual(count, 1)

    def test_chat_requires_match_and_persists_messages(self):
        you = self.codes["you"]
        friend = self.codes["friend1"]
        self.assertEqual(self.request("POST", "/api/chats/friend1", you, {"text": "Привет"})[0], 403)
        self.request("POST", "/api/likes/friend1", you)
        self.request("POST", "/api/likes/you", friend)
        self.assertEqual(self.request("POST", "/api/chats/friend1", you, {"text": "  "})[0], 400)
        status, response = self.request("POST", "/api/chats/friend1", you, {"text": "Привет!"})
        self.assertEqual(status, 201)
        self.assertEqual(response["message"]["text"], "Привет!")
        status, response = self.request("GET", "/api/chats/you", friend)
        self.assertEqual(status, 200)
        self.assertEqual(response["messages"][0]["text"], "Привет!")
        self.assertEqual(self.request("GET", "/api/chats", friend)[1]["chats"][0]["unreadCount"], 1)
        self.request("POST", "/api/chats/you/read", friend, {"ids": [response["messages"][0]["id"]]})
        self.assertEqual(self.request("GET", "/api/chats", friend)[1]["chats"][0]["unreadCount"], 0)
        with connect(self.db) as con:
            self.assertEqual(con.execute("SELECT COUNT(*) FROM messages").fetchone()[0], 1)
        self.request("DELETE", "/api/likes/you", friend)
        self.assertEqual(self.request("GET", "/api/chats/you", friend)[0], 403)

    def test_history_and_partial_receipts(self):
        me, peer = self.codes["you"], self.codes["friend1"]
        self.request("POST", "/api/likes/friend1", me)
        self.request("POST", "/api/likes/you", peer)
        with connect(self.db) as con:
            con.executemany("INSERT INTO messages(sender_id,recipient_id,body) VALUES ('you','friend1',?)",
                            [(str(i),) for i in range(201)])
        path = "/api/chats/you"
        page = self.request("GET", path, peer)[1]["messages"]
        self.assertEqual(len(page), 200)
        first = page[0]["id"]
        older = self.request("GET", f"{path}?before={first}", peer)[1]["messages"]
        self.assertEqual([m["text"] for m in older], ["0"])
        self.assertEqual(self.request("GET", path+"?before=-1", peer)[0], 400)
        self.assertEqual(self.request("POST", path+"/read", peer, {"ids": []})[0], 400)
        self.request("POST", path+"/read", peer, {"ids": [first]})
        self.assertEqual(self.request("GET", "/api/chats", peer)[1]["chats"][0]["unreadCount"], 200)

        self.assertFalse(self.request("GET", "/api/chats/friend1", me)[1]["messages"][0]["read"])
        self.request("POST", path+"/read", peer, {"ids": [page[1]["id"]], "share": True})
        self.assertTrue(self.request("GET", "/api/chats/friend1", me)[1]["messages"][1]["read"])

    def test_delete_photo(self):
        me = self.codes["you"]
        data = base64.b64encode(b"\xff\xd8\xff" + b"0" * 100 + b"\xff\xd9").decode()
        self.assertEqual(self.request("POST", "/api/me/photo", me, {"data": data})[0], 200)
        self.assertEqual(self.request("DELETE", "/api/me/photo", me)[0], 200)
        self.assertEqual(self.request("GET", "/api/photos/you", me)[0], 404)

    def test_photo_upload_and_authenticated_read(self):
        photo = b"\xff\xd8\xff" + b"0" * 100 + b"\xff\xd9"
        encoded = base64.b64encode(photo).decode()
        self.assertEqual(self.request("POST", "/api/me/photo", self.codes["you"], {"data": encoded})[0], 200)
        self.assertEqual(self.request("POST", "/api/me/photo", self.codes["friend1"], {"data": "bad"})[0], 400)
        req = urllib.request.Request(self.url + "/api/photos/you", headers={"Authorization": "Bearer " + self.codes["friend1"]})
        with urllib.request.urlopen(req) as response:
            self.assertEqual(response.read(), photo)

    def test_profile_validation(self):
        code = self.codes["you"]
        status, _ = self.request("PUT", "/api/me", code, {"name": "", "age": 17,
            "interests": "Книги", "communication": "Текст", "firstMeeting": "Кафе"})
        self.assertEqual(status, 400)
        status, response = self.request("PUT", "/api/me", code, {"name": "Новый участник", "age": 23,
            "interests": "Книги", "communication": "Текст", "firstMeeting": "Кафе",
            "replyPace": "Отвечаю вечером", "sensoryPreferences": "Без музыки"})
        self.assertEqual(status, 200)
        self.assertEqual(response["me"]["name"], "Новый участник")
        self.assertEqual(self.request("GET", "/api/me", code)[1]["me"]["name"], "Новый участник")
        self.assertEqual(self.request("GET", "/api/me", code)[1]["me"]["replyPace"], "Отвечаю вечером")

    def test_optional_purpose(self):
        user = self.codes["you"]
        data = self.request("GET", "/api/me", user)[1]["me"]
        self.assertEqual(data["purpose"], "")
        data["purpose"] = "Дружба"
        self.assertEqual(self.request("PUT", "/api/me", user, data)[0], 200)
        profiles = self.request("GET", "/api/profiles", self.codes["friend1"])[1]["profiles"]
        self.assertEqual(next(p for p in profiles if p["id"] == "you")["purpose"], "Дружба")
        data["purpose"] = "x" * 121
        self.assertEqual(self.request("PUT", "/api/me", user, data)[0], 400)

    def test_existing_database_is_migrated(self):
        old = Path(self.tmp.name) / "old.sqlite3"
        con = sqlite3.connect(old)
        try:
            con.execute("CREATE TABLE profiles (id TEXT PRIMARY KEY, name TEXT NOT NULL, age INTEGER NOT NULL, interests TEXT NOT NULL, communication TEXT NOT NULL, first_meeting TEXT NOT NULL, invite_hash TEXT UNIQUE)")
            con.commit()
        finally:
            con.close()
        init_db(old, Path(self.tmp.name) / "old-invites.json")
        with connect(old) as con:
            names = {r[1] for r in con.execute("PRAGMA table_info(profiles)")}
            mira = con.execute("SELECT reply_pace, sensory_preferences FROM profiles WHERE id='mira'").fetchone()
        self.assertIn("reply_pace", names)
        self.assertIn("sensory_preferences", names)
        self.assertEqual(mira[0], "В течение дня")
        self.assertEqual(mira[1], "Без громкой музыки")


if __name__ == "__main__":
    unittest.main()

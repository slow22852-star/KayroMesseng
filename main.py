from __future__ import annotations

import base64
import hashlib
import hmac
import json
import os
import re
import secrets
import smtplib
import sqlite3
import time
import uuid
from contextlib import contextmanager
from email.message import EmailMessage
from pathlib import Path
from typing import Any

from dotenv import load_dotenv
from fastapi import Depends, FastAPI, Header, HTTPException, Request, UploadFile, File
from fastapi.staticfiles import StaticFiles
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, EmailStr, Field

load_dotenv()

SECRET_KEY = os.getenv("SECRET_KEY") or os.getenv("SECRET", "")
ADMIN_EMAIL = os.getenv("ADMIN_EMAIL", "").strip().lower()
SMTP_HOST = os.getenv("SMTP_HOST", "smtp.gmail.com")
SMTP_PORT = int(os.getenv("SMTP_PORT", "587"))
SMTP_USER = os.getenv("SMTP_USER", "")
SMTP_PASS = os.getenv("SMTP_PASS", "")
SMTP_FROM = os.getenv("SMTP_FROM", SMTP_USER)
DB_PATH = os.getenv("DB_PATH", "./data/kayromess.sqlite3")
MEDIA_DIR = Path(os.getenv("MEDIA_DIR", "./uploads"))
MEDIA_DIR.mkdir(parents=True, exist_ok=True)
CODE_TTL = 600
SESSION_TTL = 60 * 60 * 24 * 30

if not SECRET_KEY:
    raise RuntimeError("SECRET_KEY is required. Set it in the hosting environment.")
if not ADMIN_EMAIL:
    raise RuntimeError("ADMIN_EMAIL is required. Set the owner's email in the hosting environment.")

app = FastAPI(title="KayroMess API", version="1.0.0")
app.mount("/media", StaticFiles(directory=str(MEDIA_DIR)), name="media")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["Authorization", "Content-Type"],
)


@contextmanager
def db():
    path = Path(DB_PATH)
    path.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(path, timeout=20)
    conn.row_factory = sqlite3.Row
    try:
        conn.execute("PRAGMA journal_mode=WAL")
        yield conn
        conn.commit()
    finally:
        conn.close()


def init_db() -> None:
    with db() as conn:
        conn.executescript("""
        CREATE TABLE IF NOT EXISTS users (
            id TEXT PRIMARY KEY,
            email TEXT NOT NULL UNIQUE,
            name TEXT NOT NULL,
            surname TEXT NOT NULL DEFAULT '',
            username TEXT NOT NULL UNIQUE COLLATE NOCASE,
            avatar TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            last_seen INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE IF NOT EXISTS email_codes (
            email TEXT PRIMARY KEY,
            code_hash TEXT NOT NULL,
            expires_at INTEGER NOT NULL,
            sent_at INTEGER NOT NULL,
            attempts INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE IF NOT EXISTS service_messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            body TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            author_email TEXT NOT NULL
        );
        CREATE TABLE IF NOT EXISTS messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            sender_id TEXT NOT NULL REFERENCES users(id),
            recipient_id TEXT NOT NULL REFERENCES users(id),
            text TEXT NOT NULL,
            created_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS appeals (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id TEXT NOT NULL REFERENCES users(id),
            message TEXT NOT NULL,
            status TEXT NOT NULL DEFAULT 'pending',
            admin_reply TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            resolved_at INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE IF NOT EXISTS typing_status (
            user_id TEXT NOT NULL,
            peer_id TEXT NOT NULL,
            updated_at INTEGER NOT NULL,
            PRIMARY KEY(user_id, peer_id)
        );
        CREATE INDEX IF NOT EXISTS idx_messages_pair ON messages(sender_id, recipient_id, id);
        """)
        for statement in (
            "ALTER TABLE messages ADD COLUMN reaction TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE messages ADD COLUMN caption TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE messages ADD COLUMN read_at INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE messages ADD COLUMN reply_to_id INTEGER",
            "ALTER TABLE messages ADD COLUMN media_url TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE messages ADD COLUMN media_type TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE users ADD COLUMN internal_number TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE users ADD COLUMN subscription_until INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE users ADD COLUMN developer_badge INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE users ADD COLUMN partner_badge INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE users ADD COLUMN bio TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE users ADD COLUMN nickname_photo TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE users ADD COLUMN banner_url TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE users ADD COLUMN banner_type TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE users ADD COLUMN is_banned INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE users ADD COLUMN ban_reason TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE users ADD COLUMN ban_at INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE users ADD COLUMN grims INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE messages ADD COLUMN gift_id INTEGER",
            "ALTER TABLE messages ADD COLUMN gift_key TEXT NOT NULL DEFAULT ''",
        ):
            try:
                conn.execute(statement)
            except sqlite3.OperationalError:
                pass
        rows = conn.execute("SELECT id FROM users WHERE internal_number='' OR internal_number IS NULL").fetchall()
        for row in rows:
            while True:
                number = str(secrets.randbelow(900000000) + 100000000)
                exists = conn.execute("SELECT 1 FROM users WHERE internal_number=?", (number,)).fetchone()
                if not exists:
                    conn.execute("UPDATE users SET internal_number=? WHERE id=?", (number, row["id"]))
                    break
        conn.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_internal_number ON users(internal_number)")
        conn.executescript("""
        CREATE TABLE IF NOT EXISTS gift_catalog (gift_key TEXT PRIMARY KEY,title TEXT NOT NULL,description TEXT NOT NULL,price INTEGER NOT NULL,art_key TEXT NOT NULL,animation_key TEXT NOT NULL,active INTEGER NOT NULL DEFAULT 1);
        CREATE TABLE IF NOT EXISTS user_gifts (id INTEGER PRIMARY KEY AUTOINCREMENT,owner_id TEXT NOT NULL,sender_id TEXT NOT NULL,gift_key TEXT NOT NULL,paid_price INTEGER NOT NULL,hidden INTEGER NOT NULL DEFAULT 0,status TEXT NOT NULL DEFAULT 'owned',created_at INTEGER NOT NULL,sold_at INTEGER NOT NULL DEFAULT 0);
        CREATE TABLE IF NOT EXISTS grims_transactions (id INTEGER PRIMARY KEY AUTOINCREMENT,user_id TEXT NOT NULL,delta INTEGER NOT NULL,reason TEXT NOT NULL,reference_id INTEGER NOT NULL DEFAULT 0,created_at INTEGER NOT NULL);
        CREATE TABLE IF NOT EXISTS collectible_usernames (id INTEGER PRIMARY KEY AUTOINCREMENT,user_id TEXT NOT NULL,username TEXT NOT NULL COLLATE NOCASE UNIQUE,purchased_at INTEGER NOT NULL,price INTEGER NOT NULL DEFAULT 100);
        CREATE TABLE IF NOT EXISTS notifications (id INTEGER PRIMARY KEY AUTOINCREMENT,user_id TEXT NOT NULL,kind TEXT NOT NULL,title TEXT NOT NULL,body TEXT NOT NULL,payload TEXT NOT NULL DEFAULT '{}',created_at INTEGER NOT NULL,read_at INTEGER NOT NULL DEFAULT 0);
        CREATE TABLE IF NOT EXISTS km_groups (id TEXT PRIMARY KEY,title TEXT NOT NULL,owner_id TEXT NOT NULL,invite_code TEXT NOT NULL UNIQUE,created_at INTEGER NOT NULL);
        CREATE TABLE IF NOT EXISTS km_group_members (group_id TEXT NOT NULL,user_id TEXT NOT NULL,joined_at INTEGER NOT NULL,role TEXT NOT NULL DEFAULT 'member',PRIMARY KEY(group_id,user_id));
        CREATE TABLE IF NOT EXISTS message_reads (
            message_id INTEGER NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
            user_id TEXT NOT NULL REFERENCES users(id),
            read_at INTEGER NOT NULL,
            PRIMARY KEY(message_id,user_id)
        );
        CREATE INDEX IF NOT EXISTS idx_message_reads_message ON message_reads(message_id,read_at);
        CREATE INDEX IF NOT EXISTS idx_group_members_user ON km_group_members(user_id);
        CREATE INDEX IF NOT EXISTS idx_user_gifts_owner ON user_gifts(owner_id,status,hidden);
        CREATE INDEX IF NOT EXISTS idx_notifications_user ON notifications(user_id,id DESC);
        """)
        conn.execute("INSERT OR IGNORE INTO gift_catalog(gift_key,title,description,price,art_key,animation_key) VALUES(?,?,?,?,?,?)",("plush","Плюшевый","Коллекционный плюшевый персонаж KayroMess.",250,"plush","plush_unwrap"))
        conn.execute("INSERT OR IGNORE INTO gift_catalog(gift_key,title,description,price,art_key,animation_key) VALUES(?,?,?,?,?,?)",("flower","Цветок","Коллекционный цветок KayroMess с анимацией раскрытия.",450,"flower","flower_bloom"))
        # Migrate the former placeholder gift to the new Flower item without losing users' purchases.
        conn.execute("UPDATE user_gifts SET gift_key='flower' WHERE gift_key='cool'")
        conn.execute("UPDATE messages SET gift_key='flower' WHERE gift_key='cool'")
        conn.execute("UPDATE gift_catalog SET title='Плюшевый',description='Коллекционный плюшевый персонаж KayroMess.',price=250,art_key='plush',animation_key='plush_unwrap' WHERE gift_key='plush'")
        conn.execute("UPDATE gift_catalog SET title='Цветок',description='Коллекционный цветок KayroMess с анимацией раскрытия.',price=450,art_key='flower',animation_key='flower_bloom',active=1 WHERE gift_key='flower'")
        conn.execute("DELETE FROM gift_catalog WHERE gift_key='cool'")


@app.on_event("startup")
def startup() -> None:
    init_db()


def code_digest(email: str, code: str) -> str:
    return hmac.new(SECRET_KEY.encode(), f"{email}:{code}".encode(), hashlib.sha256).hexdigest()


def make_token(payload: dict[str, Any]) -> str:
    data = json.dumps(payload, separators=(",", ":"), ensure_ascii=False).encode()
    encoded = base64.urlsafe_b64encode(data).decode().rstrip("=")
    signature = hmac.new(SECRET_KEY.encode(), encoded.encode(), hashlib.sha256).hexdigest()
    return f"{encoded}.{signature}"


def read_token(token: str) -> dict[str, Any]:
    try:
        encoded, signature = token.split(".", 1)
        expected = hmac.new(SECRET_KEY.encode(), encoded.encode(), hashlib.sha256).hexdigest()
        if not hmac.compare_digest(signature, expected):
            raise ValueError("signature")
        padded = encoded + "=" * (-len(encoded) % 4)
        payload = json.loads(base64.urlsafe_b64decode(padded.encode()))
        if int(payload.get("exp", 0)) < int(time.time()):
            raise ValueError("expired")
        return payload
    except Exception:
        raise HTTPException(status_code=401, detail="Сессия недействительна или истекла")


def send_code(email: str, code: str) -> None:
    if not SMTP_USER or not SMTP_PASS:
        raise HTTPException(status_code=503, detail="Почтовый сервер ещё не настроен")
    message = EmailMessage()
    message["Subject"] = "Код входа в KayroMess"
    message["From"] = SMTP_FROM
    message["To"] = email
    message.set_content(
        f"Ваш код подтверждения KayroMess: {code}\n\n"
        f"Код действует 10 минут. Никому не сообщайте его. "
        f"Если вы не запрашивали вход, просто проигнорируйте письмо."
    )
    try:
        with smtplib.SMTP(SMTP_HOST, SMTP_PORT, timeout=20) as smtp:
            smtp.ehlo()
            smtp.starttls()
            smtp.ehlo()
            smtp.login(SMTP_USER, SMTP_PASS)
            smtp.send_message(message)
    except Exception as exc:
        print("KayroMess SMTP delivery error:", type(exc).__name__)
        raise HTTPException(status_code=502, detail="Почтовый сервер не принял письмо. Проверьте SMTP и журнал сервера.")


def current_user(authorization: str | None = Header(default=None)) -> sqlite3.Row:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="Требуется вход")
    payload = read_token(authorization[7:])
    if payload.get("type") != "session":
        raise HTTPException(status_code=401, detail="Неверный тип токена")
    with db() as conn:
        user = conn.execute("SELECT * FROM users WHERE id=?", (payload.get("sub"),)).fetchone()
    if not user:
        raise HTTPException(status_code=401, detail="Пользователь не найден")
    return user


def collectible_usernames_for(user_id: str) -> list[str]:
    with db() as conn:
        rows = conn.execute(
            "SELECT username FROM collectible_usernames WHERE user_id=? ORDER BY purchased_at",
            (user_id,),
        ).fetchall()
    return [str(row["username"]) for row in rows]


def user_json(user: sqlite3.Row) -> dict[str, Any]:
    return {
        "id": user["id"], "email": user["email"], "name": user["name"],
        "surname": user["surname"], "username": user["username"],
        "avatar": user["avatar"], "nickname_photo": user["nickname_photo"] if "nickname_photo" in user.keys() else "", "bio": user["bio"] if "bio" in user.keys() else "",
        "banner_url": user["banner_url"] if "banner_url" in user.keys() else "", "banner_type": user["banner_type"] if "banner_type" in user.keys() else "",
        "developer_badge": (bool(user["developer_badge"]) if "developer_badge" in user.keys() else False) or user["email"].lower() == ADMIN_EMAIL,
        "partner_badge": bool(user["partner_badge"]) if "partner_badge" in user.keys() else False,
        "internal_number": user["internal_number"] if "internal_number" in user.keys() else "",
        "subscription_until": int(user["subscription_until"] or 0) if "subscription_until" in user.keys() else 0,
        "has_subscription": user["email"].lower() == ADMIN_EMAIL or int(user["subscription_until"] or 0) > int(time.time()),
        "is_admin": user["email"].lower() == ADMIN_EMAIL,
        "is_banned": bool(user["is_banned"]) if "is_banned" in user.keys() else False,
        "ban_reason": user["ban_reason"] if "ban_reason" in user.keys() else "",
        "grims": int(user["grims"] or 0) if "grims" in user.keys() else 0,
        "collectible_usernames": collectible_usernames_for(user["id"]),
    }


def public_user_json(user: sqlite3.Row) -> dict[str, Any]:
    return {
        "id": user["id"], "name": user["name"], "surname": user["surname"],
        "username": user["username"], "avatar": user["avatar"],
        "nickname_photo": user["nickname_photo"] if "nickname_photo" in user.keys() else "",
        "bio": user["bio"] if "bio" in user.keys() else "",
        "banner_url": user["banner_url"] if "banner_url" in user.keys() else "",
        "banner_type": user["banner_type"] if "banner_type" in user.keys() else "",
        "developer_badge": (bool(user["developer_badge"]) if "developer_badge" in user.keys() else False) or user["email"].lower() == ADMIN_EMAIL,
        "partner_badge": bool(user["partner_badge"]) if "partner_badge" in user.keys() else False,
        "internal_number": user["internal_number"] if "internal_number" in user.keys() else "",
        "subscription_until": int(user["subscription_until"] or 0) if "subscription_until" in user.keys() else 0,
        "has_subscription": user["email"].lower() == ADMIN_EMAIL or int(user["subscription_until"] or 0) > int(time.time()),
        "is_banned": bool(user["is_banned"]) if "is_banned" in user.keys() else False,
        "ban_reason": user["ban_reason"] if "ban_reason" in user.keys() else "",
        "grims": int(user["grims"] or 0) if "grims" in user.keys() else 0,
        "collectible_usernames": collectible_usernames_for(user["id"]),
    }


def session_for(user: sqlite3.Row) -> str:
    return make_token({"type": "session", "sub": user["id"], "exp": int(time.time()) + SESSION_TTL})


class RequestCode(BaseModel):
    email: EmailStr


class VerifyCode(BaseModel):
    email: EmailStr
    code: str = Field(min_length=6, max_length=6, pattern=r"^\d{6}$")


class RegisterUser(BaseModel):
    verification_token: str
    name: str = Field(min_length=1, max_length=40)
    surname: str = Field(default="", max_length=50)
    username: str = Field(min_length=4, max_length=20, pattern=r"^[A-Za-z0-9_]+$")
    avatar: str = Field(default="", max_length=350000)


class UpdateProfile(BaseModel):
    name: str = Field(min_length=1, max_length=40)
    surname: str = Field(default="", max_length=50)
    username: str = Field(min_length=4, max_length=20, pattern=r"^[A-Za-z0-9_]+$")
    avatar: str = Field(default="", max_length=350000)
    nickname_photo: str = Field(default="", max_length=350000)
    banner_url: str = Field(default="", max_length=500)
    banner_type: str = Field(default="", max_length=10)


class NewsPost(BaseModel):
    title: str = Field(min_length=1, max_length=100)
    body: str = Field(min_length=1, max_length=5000)

class SendMessage(BaseModel):
    recipient_id: str = Field(min_length=3, max_length=20)
    text: str = Field(default="", max_length=4000)
    reply_to_id: int | None = Field(default=None, ge=1)
    media_url: str = Field(default="", max_length=500)
    media_type: str = Field(default="", max_length=12)
    caption: str = Field(default="", max_length=1000)


@app.get("/health")
def health():
    return {"ok": True, "service": "KayroMess API", "time": int(time.time())}


@app.post("/api/auth/request-code")
def request_code(data: RequestCode, request: Request):
    email = str(data.email).strip().lower()
    now = int(time.time())
    with db() as conn:
        previous = conn.execute("SELECT sent_at FROM email_codes WHERE email=?", (email,)).fetchone()
        if previous and now - previous["sent_at"] < 60:
            wait = 60 - (now - previous["sent_at"])
            raise HTTPException(status_code=429, detail=f"Повторить запрос можно через {wait} сек.")
        code = f"{secrets.randbelow(1_000_000):06d}"
        conn.execute(
            "INSERT INTO email_codes(email,code_hash,expires_at,sent_at,attempts) VALUES(?,?,?,?,0) "
            "ON CONFLICT(email) DO UPDATE SET code_hash=excluded.code_hash, expires_at=excluded.expires_at, sent_at=excluded.sent_at, attempts=0",
            (email, code_digest(email, code), now + CODE_TTL, now),
        )
    try:
        send_code(email, code)
    except HTTPException:
        with db() as conn:
            conn.execute("DELETE FROM email_codes WHERE email=? AND code_hash=?", (email, code_digest(email, code)))
        raise
    return {"ok": True, "message": "Код отправлен на почту", "expires_in": CODE_TTL}


@app.post("/api/auth/verify-code")
def verify_code(data: VerifyCode):
    email = str(data.email).strip().lower()
    now = int(time.time())
    with db() as conn:
        row = conn.execute("SELECT * FROM email_codes WHERE email=?", (email,)).fetchone()
        if not row or row["expires_at"] < now:
            raise HTTPException(status_code=400, detail="Код истёк. Запросите новый.")
        if row["attempts"] >= 5:
            raise HTTPException(status_code=429, detail="Слишком много попыток. Запросите новый код.")
        if not hmac.compare_digest(row["code_hash"], code_digest(email, data.code)):
            conn.execute("UPDATE email_codes SET attempts=attempts+1 WHERE email=?", (email,))
            invalid_code = True
            user = None
        else:
            conn.execute("DELETE FROM email_codes WHERE email=?", (email,))
            invalid_code = False
            user = conn.execute("SELECT * FROM users WHERE email=?", (email,)).fetchone()
    if invalid_code:
        raise HTTPException(status_code=400, detail="Неверный код")
    if user:
        return {"ok": True, "needs_profile": False, "token": session_for(user), "user": user_json(user)}
    verify_token = make_token({"type": "verified_email", "email": email, "exp": now + 900})
    return {"ok": True, "needs_profile": True, "verification_token": verify_token}


@app.post("/api/auth/register")
def register(data: RegisterUser):
    payload = read_token(data.verification_token)
    if payload.get("type") != "verified_email":
        raise HTTPException(status_code=401, detail="Сначала подтвердите почту")
    email = payload["email"].lower()
    username = data.username.strip()
    if not re.fullmatch(r"[A-Za-z0-9_]{4,20}", username):
        raise HTTPException(status_code=422, detail="Username: 4–20 символов, только латиница, цифры и _")
    user_id = "KM-" + secrets.token_hex(4).upper()
    now = int(time.time())
    with db() as conn:
        while True:
            internal_number = str(secrets.randbelow(900000000) + 100000000)
            if not conn.execute("SELECT 1 FROM users WHERE internal_number=?", (internal_number,)).fetchone():
                break
    try:
        with db() as conn:
            conn.execute(
                "INSERT INTO users(id,email,name,surname,username,avatar,created_at,last_seen,internal_number,subscription_until) VALUES(?,?,?,?,?,?,?,?,?,?)",
                (user_id, email, data.name.strip(), data.surname.strip(), username, data.avatar.strip(), now, now, internal_number, 0),
            )
            user = conn.execute("SELECT * FROM users WHERE id=?", (user_id,)).fetchone()
    except sqlite3.IntegrityError:
        with db() as conn:
            occupied = conn.execute("SELECT 1 FROM users WHERE username=? COLLATE NOCASE", (username,)).fetchone()
        if occupied:
            suggestions = []
            with db() as conn:
                for _ in range(30):
                    candidate = f"{username}{secrets.randbelow(90)+10}"
                    taken = conn.execute("SELECT 1 FROM users WHERE username=? COLLATE NOCASE", (candidate,)).fetchone()
                    if not taken and candidate not in suggestions:
                        suggestions.append(candidate)
                    if len(suggestions) == 5:
                        break
            raise HTTPException(status_code=409, detail={"message": "Имя пользователя занято", "suggestions": suggestions})
        raise HTTPException(status_code=409, detail="Эта почта уже зарегистрирована")
    return {"ok": True, "token": session_for(user), "user": user_json(user)}


@app.get("/api/profile/me")
def profile_me(user=Depends(current_user)):
    return {"ok": True, "user": user_json(user)}


@app.post("/api/profile/update")
def profile_update(data: UpdateProfile, user=Depends(current_user)):
    username = data.username.strip()
    if not re.fullmatch(r"[A-Za-z0-9_]{4,20}", username):
        raise HTTPException(status_code=422, detail="Username: 4–20 символов, только латиница, цифры и _")
    try:
        with db() as conn:
            conn.execute("UPDATE users SET name=?,surname=?,username=?,avatar=?,nickname_photo=?,banner_url=?,banner_type=? WHERE id=?",
                         (data.name.strip(), data.surname.strip(), username, data.avatar.strip(), data.nickname_photo.strip(), data.banner_url.strip(), data.banner_type.strip() if data.banner_url.strip() else "", user["id"]))
            updated = conn.execute("SELECT * FROM users WHERE id=?", (user["id"],)).fetchone()
    except sqlite3.IntegrityError:
        raise HTTPException(status_code=409, detail="Имя пользователя уже занято")
    return {"ok": True, "user": user_json(updated)}


@app.get("/api/users/by-id/{user_id}")
def user_by_id(user_id: str, user=Depends(current_user)):
    with db() as conn:
        found = conn.execute("SELECT * FROM users WHERE id=?", (user_id.upper(),)).fetchone()
    if not found:
        raise HTTPException(status_code=404, detail="Пользователь с таким ID не найден")
    return {"ok": True, "user": public_user_json(found)}

@app.post("/api/profile/number")
def choose_internal_number(data: dict, user=Depends(current_user)):
    # Only the project owner/developer may assign or change internal numbers.
    if user["email"].strip().lower() != ADMIN_EMAIL:
        raise HTTPException(status_code=403, detail="Изменять внутренние номера может только разработчик KayroMess")
    number = str(data.get("number", "")).strip()
    if not re.fullmatch(r"\+\d{10,15}", number):
        raise HTTPException(status_code=422, detail="Укажи номер в международном формате: +код страны и цифры номера")
    with db() as conn:
        occupied = conn.execute("SELECT id FROM users WHERE internal_number=? AND id<>?", (number, user["id"])).fetchone()
        if occupied:
            raise HTTPException(status_code=409, detail="Этот номер уже занят. Выбери другой.")
        conn.execute("UPDATE users SET internal_number=? WHERE id=?", (number, user["id"]))
        updated = conn.execute("SELECT * FROM users WHERE id=?", (user["id"],)).fetchone()
    return {"ok": True, "user": user_json(updated)}


@app.get("/api/users/by-number/{number}")
def user_by_number(number: str, user=Depends(current_user)):
    if not (re.fullmatch(r"\d{9}", number) or re.fullmatch(r"\+\d{10,12}", number)):
        raise HTTPException(status_code=422, detail="Неверный формат номера KayroMess")
    with db() as conn:
        found = conn.execute("SELECT * FROM users WHERE internal_number=?", (number,)).fetchone()
    if not found:
        raise HTTPException(status_code=404, detail="Аккаунт с таким внутренним номером не найден")
    result = public_user_json(found)
    with db() as conn:
        names = conn.execute("SELECT username FROM collectible_usernames WHERE user_id=? ORDER BY purchased_at", (found["id"],)).fetchall()
    result["collectible_usernames"] = [row["username"] for row in names]
    return {"ok": True, "user": result}

@app.get("/api/users/search")
def search_users(q: str, user=Depends(current_user)):
    query = q.strip().lstrip("@")
    if len(query) < 2:
        return {"ok": True, "items": []}
    with db() as conn:
        rows = conn.execute(
            "SELECT * FROM users WHERE username LIKE ? COLLATE NOCASE AND id<>? ORDER BY username LIMIT 30",
            (query + "%", user["id"]),
        ).fetchall()
    items = []
    with db() as conn:
        for row in rows:
            item = public_user_json(row)
            names = conn.execute("SELECT username FROM collectible_usernames WHERE user_id=? ORDER BY purchased_at", (row["id"],)).fetchall()
            item["collectible_usernames"] = [name["username"] for name in names]
            items.append(item)
    return {"ok": True, "items": items}


@app.get("/api/chats")
def list_chats(user=Depends(current_user)):
    with db() as conn:
        rows = conn.execute("""
            SELECT u.*, m.id AS last_id, m.text AS last_text, m.created_at AS last_at,
                   m.sender_id AS last_sender,
                   (SELECT COUNT(*) FROM messages unread
                    WHERE unread.sender_id=u.id AND unread.recipient_id=? AND unread.read_at=0) AS unread
            FROM users u
            JOIN (
                SELECT CASE WHEN sender_id=? THEN recipient_id ELSE sender_id END AS peer_id,
                       MAX(id) AS max_id
                FROM messages WHERE sender_id=? OR recipient_id=?
                GROUP BY peer_id
            ) pairs ON pairs.peer_id=u.id
            JOIN messages m ON m.id=pairs.max_id
            WHERE u.id<>?
            ORDER BY m.id DESC
        """, (user["id"], user["id"], user["id"], user["id"], user["id"])).fetchall()
    return {"ok": True, "items": [
        {"user": public_user_json(row), "last_message": row["last_text"],
         "last_at": row["last_at"], "last_sender": row["last_sender"],
         "unread": row["unread"]}
        for row in rows
    ]}


@app.post("/api/messages/{message_id}/reaction")
def set_reaction(message_id: int, data: dict, user=Depends(current_user)):
    reaction = str(data.get("reaction", ""))[:12]
    with db() as conn:
        row = conn.execute(
            "SELECT * FROM messages WHERE id=? AND (sender_id=? OR recipient_id=?)",
            (message_id, user["id"], user["id"]),
        ).fetchone()
        if not row:
            raise HTTPException(status_code=404, detail="Сообщение не найдено")
        conn.execute("UPDATE messages SET reaction=? WHERE id=?", (reaction, message_id))
    return {"ok": True, "id": message_id, "reaction": reaction}


@app.post("/api/messages/{peer_id}/read")
def mark_read(peer_id: str, user=Depends(current_user)):
    now = int(time.time())
    peer_id = peer_id.strip().upper()
    with db() as conn:
        group = conn.execute("SELECT id FROM km_groups WHERE id=?", (peer_id,)).fetchone() if peer_id.startswith("GR-") else None
        if group:
            member = conn.execute("SELECT 1 FROM km_group_members WHERE group_id=? AND user_id=?", (peer_id, user["id"])).fetchone()
            if not member:
                raise HTTPException(status_code=403, detail="Ты не состоишь в этой группе")
            conn.execute("""
                INSERT OR IGNORE INTO message_reads(message_id,user_id,read_at)
                SELECT id,?,? FROM messages
                WHERE recipient_id=? AND sender_id<>?
            """, (user["id"], now, peer_id, user["id"]))
        else:
            conn.execute(
                "UPDATE messages SET read_at=? WHERE sender_id=? AND recipient_id=? AND read_at=0",
                (now, peer_id, user["id"]),
            )
    return {"ok": True, "read_at": now}


@app.get("/api/users/{user_id}/presence")
def user_presence(user_id: str, user=Depends(current_user)):
    with db() as conn:
        found = conn.execute("SELECT last_seen FROM users WHERE id=?", (user_id.upper(),)).fetchone()
    if not found:
        raise HTTPException(status_code=404, detail="Пользователь не найден")
    last_seen = int(found["last_seen"] or 0)
    return {"ok": True, "online": last_seen >= int(time.time()) - 90, "last_seen": last_seen}


@app.post("/api/admin/badges/{user_id}")
def admin_badges(user_id: str, data: dict, user=Depends(current_user)):
    if user["email"].lower() != ADMIN_EMAIL:
        raise HTTPException(status_code=403, detail="Только разработчик может выдавать статусы")
    developer = bool(data.get("developer", False))
    partner = bool(data.get("partner", False))
    with db() as conn:
        cur = conn.execute("UPDATE users SET developer_badge=?, partner_badge=? WHERE id=?",
                           (int(developer), int(partner), user_id.upper()))
        if cur.rowcount == 0:
            raise HTTPException(status_code=404, detail="Пользователь не найден")
    return {"ok": True, "developer": developer, "partner": partner}


@app.post("/api/media/upload")
async def upload_media(file: UploadFile = File(...), user=Depends(current_user)):
    allowed = {
        "image/jpeg": ".jpg", "image/png": ".png", "image/webp": ".webp",
        "image/gif": ".gif", "video/mp4": ".mp4", "video/webm": ".webm",
        "video/quicktime": ".mov",
        "audio/mp4": ".m4a", "audio/aac": ".aac", "audio/3gpp": ".3gp",
        "audio/mpeg": ".mp3", "audio/ogg": ".ogg", "audio/webm": ".webm"
    }
    content_type = (file.content_type or "").lower()
    if content_type not in allowed:
        raise HTTPException(status_code=415, detail="Поддерживаются изображения, видео и аудио (M4A, AAC, 3GP, MP3, OGG, WEBM)")
    data = await file.read(12 * 1024 * 1024 + 1)
    if not data or len(data) > 12 * 1024 * 1024:
        raise HTTPException(status_code=413, detail="Файл пустой или больше 12 МБ")
    filename = uuid.uuid4().hex + allowed[content_type]
    (MEDIA_DIR / filename).write_bytes(data)
    return {"ok": True, "media_url": "/media/" + filename, "media_type": "audio" if content_type.startswith("audio/") else ("video" if content_type.startswith("video/") else ("gif" if content_type == "image/gif" else "image"))}


@app.post("/api/typing/{peer_id}")
def update_typing(peer_id: str, data: dict, user=Depends(current_user)):
    peer_id = peer_id.strip().upper()
    with db() as conn:
        conn.execute(
            "INSERT INTO typing_status(user_id,peer_id,updated_at) VALUES(?,?,?) "
            "ON CONFLICT(user_id,peer_id) DO UPDATE SET updated_at=excluded.updated_at",
            (user["id"], peer_id, int(time.time()) if data.get("typing", True) else 0),
        )
    return {"ok": True}


@app.get("/api/typing/{peer_id}")
def get_typing(peer_id: str, user=Depends(current_user)):
    with db() as conn:
        row = conn.execute(
            "SELECT updated_at FROM typing_status WHERE user_id=? AND peer_id=?",
            (peer_id.strip().upper(), user["id"]),
        ).fetchone()
    updated = int(row["updated_at"] or 0) if row else 0
    return {"ok": True, "typing": updated >= int(time.time()) - 5}


@app.post("/api/admin/subscription/{user_id}")
def admin_subscription(user_id: str, data: dict, user=Depends(current_user)):
    if user["email"].lower() != ADMIN_EMAIL:
        raise HTTPException(status_code=403, detail="Только разработчик может выдавать подписку")
    days = max(0, min(int(data.get("days", 0)), 3650))
    until = int(time.time()) + days * 86400 if days else 0
    with db() as conn:
        cur = conn.execute("UPDATE users SET subscription_until=? WHERE id=?", (until, user_id.upper()))
        if cur.rowcount == 0:
            raise HTTPException(status_code=404, detail="Пользователь не найден")
    return {"ok": True, "subscription_until": until}




@app.post("/api/appeals")
def submit_appeal(data: dict, user=Depends(current_user)):
    message = str(data.get("message", "")).strip()
    if not message or len(message) > 2000:
        raise HTTPException(status_code=422, detail="Апелляция должна содержать от 1 до 2000 символов")
    with db() as conn:
        pending = conn.execute("SELECT id FROM appeals WHERE user_id=? AND status='pending'", (user["id"],)).fetchone()
        if pending:
            raise HTTPException(status_code=409, detail="У тебя уже есть апелляция на рассмотрении")
        cur = conn.execute("INSERT INTO appeals(user_id,message,created_at) VALUES(?,?,?)",
                           (user["id"], message, int(time.time())))
    return {"ok": True, "appeal_id": cur.lastrowid}


@app.get("/api/admin/appeals")
def admin_appeals(user=Depends(current_user)):
    if user["email"].lower() != ADMIN_EMAIL:
        raise HTTPException(status_code=403, detail="Доступ только владельцу")
    with db() as conn:
        rows = conn.execute("""
            SELECT a.id,a.user_id,a.message,a.status,a.admin_reply,a.created_at,a.resolved_at,
                   u.name,u.surname,u.username,u.email
            FROM appeals a JOIN users u ON u.id=a.user_id
            ORDER BY CASE WHEN a.status='pending' THEN 0 ELSE 1 END,a.id DESC LIMIT 200
        """).fetchall()
    return {"ok": True, "items": [dict(row) for row in rows]}


@app.post("/api/admin/appeals/{appeal_id}/resolve")
def resolve_appeal(appeal_id: int, data: dict, user=Depends(current_user)):
    if user["email"].lower() != ADMIN_EMAIL:
        raise HTTPException(status_code=403, detail="Доступ только владельцу")
    decision = str(data.get("decision", "")).strip().lower()
    reply = str(data.get("reply", "")).strip()[:1000]
    if decision not in ("unban", "reject"):
        raise HTTPException(status_code=422, detail="Неизвестное решение")
    with db() as conn:
        appeal = conn.execute("SELECT * FROM appeals WHERE id=?", (appeal_id,)).fetchone()
        if not appeal:
            raise HTTPException(status_code=404, detail="Апелляция не найдена")
        status = "approved" if decision == "unban" else "rejected"
        conn.execute("UPDATE appeals SET status=?,admin_reply=?,resolved_at=? WHERE id=?",
                     (status, reply, int(time.time()), appeal_id))
        if decision == "unban":
            conn.execute("UPDATE users SET is_banned=0,ban_reason='',ban_at=0 WHERE id=?", (appeal["user_id"],))
    return {"ok": True, "status": status}


@app.post("/api/admin/users/{user_id}/ban")
def admin_ban_user(user_id: str, data: dict, user=Depends(current_user)):
    if user["email"].lower() != ADMIN_EMAIL:
        raise HTTPException(status_code=403, detail="Только владелец может блокировать аккаунты")
    reason = str(data.get("reason", "")).strip()
    banned = bool(data.get("banned", True))
    if banned and not reason:
        raise HTTPException(status_code=422, detail="Укажи причину блокировки")
    if len(reason) > 1000:
        raise HTTPException(status_code=422, detail="Причина слишком длинная")
    if user_id.upper() == user["id"]:
        raise HTTPException(status_code=400, detail="Нельзя заблокировать собственный аккаунт")
    with db() as conn:
        cur = conn.execute("UPDATE users SET is_banned=?,ban_reason=?,ban_at=? WHERE id=?",
                           (int(banned), reason if banned else "", int(time.time()) if banned else 0, user_id.upper()))
        if cur.rowcount == 0:
            raise HTTPException(status_code=404, detail="Пользователь не найден")
    return {"ok": True, "is_banned": banned}


@app.post("/api/messages/send")
def send_message(data: SendMessage, user=Depends(current_user)):
    recipient_id = data.recipient_id.strip().upper()
    message_text = data.text.strip()
    if not message_text and not data.media_url:
        raise HTTPException(status_code=422, detail="Сообщение не может быть пустым")
    if data.media_url and not data.media_url.startswith("/media/"):
        raise HTTPException(status_code=422, detail="Неверный адрес вложения")
    is_saved_messages = recipient_id == user["id"]
    with db() as conn:
        if bool(user["is_banned"]):
            raise HTTPException(status_code=403, detail="Аккаунт заблокирован. Подай апелляцию в приложении.")
        group = conn.execute("SELECT id,title FROM km_groups WHERE id=?", (recipient_id,)).fetchone() if recipient_id.startswith("GR-") else None
        if group:
            member = conn.execute("SELECT 1 FROM km_group_members WHERE group_id=? AND user_id=?", (recipient_id,user["id"])).fetchone()
            if not member:
                raise HTTPException(status_code=403, detail="Ты не состоишь в этой группе")
            recipients = conn.execute("SELECT user_id FROM km_group_members WHERE group_id=? AND user_id<>?", (recipient_id,user["id"])).fetchall()
        else:
            recipient = conn.execute("SELECT id,is_banned FROM users WHERE id=?", (recipient_id,)).fetchone()
            if not recipient:
                raise HTTPException(status_code=404, detail="Получатель не найден")
            if bool(recipient["is_banned"]):
                raise HTTPException(status_code=403, detail="Аккаунт получателя заблокирован")
            recipients = [recipient]
        reply_to_id = data.reply_to_id
        if reply_to_id is not None:
            reply = conn.execute("SELECT id FROM messages WHERE id=? AND recipient_id=?", (reply_to_id,recipient_id)).fetchone()
            if not reply:
                raise HTTPException(status_code=404, detail="Сообщение для ответа не найдено")
        cursor = conn.execute(
            "INSERT INTO messages(sender_id,recipient_id,text,created_at,reply_to_id,media_url,media_type,caption) VALUES(?,?,?,?,?,?,?,?)",
            (user["id"],recipient_id,message_text,int(time.time()),reply_to_id,data.media_url,data.media_type,data.caption.strip()),
        )
        row = conn.execute("SELECT * FROM messages WHERE id=?", (cursor.lastrowid,)).fetchone()
        if not is_saved_messages:
            for target in recipients:
                target_id = target["user_id"] if group else target["id"]
                body = "Новое сообщение в группе " + group["title"] if group else "Тебе пришло новое сообщение."
                add_notification(conn,target_id,"message","Новое сообщение",body,{"sender_id":user["id"],"message_id":int(cursor.lastrowid),"group_id":recipient_id if group else ""})
    return {"ok":True,"message":dict(row)}


@app.get("/api/messages/{message_id}/readers")
def message_readers(message_id: int, user=Depends(current_user)):
    with db() as conn:
        message = conn.execute("SELECT id,sender_id,recipient_id FROM messages WHERE id=?", (message_id,)).fetchone()
        if not message:
            raise HTTPException(status_code=404, detail="Сообщение не найдено")
        group = conn.execute("SELECT id FROM km_groups WHERE id=?", (message["recipient_id"],)).fetchone() if str(message["recipient_id"]).startswith("GR-") else None
        if group:
            member = conn.execute("SELECT 1 FROM km_group_members WHERE group_id=? AND user_id=?", (group["id"], user["id"])).fetchone()
            if not member:
                raise HTTPException(status_code=403, detail="Ты не состоишь в этой группе")
        elif user["id"] not in (message["sender_id"], message["recipient_id"]):
            raise HTTPException(status_code=403, detail="Нет доступа к информации о сообщении")
        rows = conn.execute("""
            SELECT mr.user_id,u.name,u.username,mr.read_at
            FROM message_reads mr JOIN users u ON u.id=mr.user_id
            WHERE mr.message_id=? ORDER BY mr.read_at ASC
        """, (message_id,)).fetchall()
    return {"ok": True, "items": [dict(row) for row in rows]}


@app.get("/api/messages/{peer_id}")
def get_messages(peer_id: str, after_id: int = 0, user=Depends(current_user)):
    peer_id = peer_id.strip().upper()
    with db() as conn:
        group = conn.execute("SELECT id FROM km_groups WHERE id=?", (peer_id,)).fetchone() if peer_id.startswith("GR-") else None
        if group:
            member = conn.execute("SELECT 1 FROM km_group_members WHERE group_id=? AND user_id=?", (peer_id,user["id"])).fetchone()
            if not member:
                raise HTTPException(status_code=403, detail="Ты не состоишь в этой группе")
            rows = conn.execute("""
                SELECT m.id,m.sender_id,m.recipient_id,m.text,m.created_at,m.reaction,m.caption,m.read_at,m.reply_to_id,m.media_url,m.media_type,m.gift_id,m.gift_key,
                       COALESCE((SELECT r.text FROM messages r WHERE r.id=m.reply_to_id),'') AS reply_preview,
                       COALESCE(u.name,'Участник') AS sender_name
                FROM messages m LEFT JOIN users u ON u.id=m.sender_id
                WHERE m.recipient_id=? AND m.id>? ORDER BY m.id ASC LIMIT 500
            """,(peer_id,max(0,after_id))).fetchall()
            result = []
            for row in rows:
                item = dict(row)
                readers = conn.execute("""
                    SELECT mr.user_id,u.name,u.username,mr.read_at
                    FROM message_reads mr JOIN users u ON u.id=mr.user_id
                    WHERE mr.message_id=? ORDER BY mr.read_at ASC
                """, (row["id"],)).fetchall()
                item["read_by"] = [dict(reader) for reader in readers]
                result.append(item)
        else:
            peer = conn.execute("SELECT id FROM users WHERE id=?", (peer_id,)).fetchone()
            if not peer:
                raise HTTPException(status_code=404, detail="Собеседник не найден")
            rows = conn.execute("""
                SELECT m.id,m.sender_id,m.recipient_id,m.text,m.created_at,m.reaction,m.caption,m.read_at,m.reply_to_id,m.media_url,m.media_type,m.gift_id,m.gift_key,
                       COALESCE((SELECT r.text FROM messages r WHERE r.id=m.reply_to_id),'') AS reply_preview
                FROM messages m
                WHERE ((m.sender_id=? AND m.recipient_id=?) OR (m.sender_id=? AND m.recipient_id=?)) AND m.id>?
                ORDER BY m.id ASC LIMIT 500
            """,(user["id"],peer_id,peer_id,user["id"],max(0,after_id))).fetchall()
            result = [dict(row) for row in rows]
    return {"ok":True,"items": result}


@app.post("/api/messages/{message_id}/delete")
def delete_message(message_id: int, user=Depends(current_user)):
    with db() as conn:
        row = conn.execute("SELECT sender_id FROM messages WHERE id=?", (message_id,)).fetchone()
        if not row:
            raise HTTPException(status_code=404, detail="Сообщение не найдено")
        if row["sender_id"] != user["id"]:
            raise HTTPException(status_code=403, detail="Удалить это сообщение может только автор")
        conn.execute("DELETE FROM messages WHERE id=?", (message_id,))
    return {"ok": True, "id": message_id}





@app.post("/api/groups")
def create_group(data: dict, user=Depends(current_user)):
    title = str(data.get("title", "")).strip()
    if not title or len(title) > 60:
        raise HTTPException(status_code=422, detail="Название группы: от 1 до 60 символов")
    group_id = "GR-" + secrets.token_hex(4).upper()
    invite = secrets.token_urlsafe(9)
    now = int(time.time())
    with db() as conn:
        conn.execute("INSERT INTO km_groups(id,title,owner_id,invite_code,created_at) VALUES(?,?,?,?,?)", (group_id,title,user["id"],invite,now))
        conn.execute("INSERT INTO km_group_members(group_id,user_id,joined_at,role) VALUES(?,?,?,'owner')", (group_id,user["id"],now))
    return {"ok":True,"group":{"id":group_id,"title":title,"invite_code":invite,"invite_url":"https://kayromesseng.freesrv.com/join/"+invite,"members":1}}


@app.get("/api/groups")
def list_groups(user=Depends(current_user)):
    with db() as conn:
        rows = conn.execute("""SELECT g.id,g.title,g.invite_code,g.created_at,
            (SELECT COUNT(*) FROM km_group_members m WHERE m.group_id=g.id) AS members
            FROM km_groups g JOIN km_group_members mine ON mine.group_id=g.id
            WHERE mine.user_id=? ORDER BY g.created_at DESC""", (user["id"],)).fetchall()
    return {"ok":True,"items":[dict(x) for x in rows]}


@app.get("/api/groups/invite/{invite_code}")
def preview_group(invite_code: str, user=Depends(current_user)):
    with db() as conn:
        row = conn.execute("""SELECT g.id,g.title,g.created_at,
            (SELECT COUNT(*) FROM km_group_members m WHERE m.group_id=g.id) AS members
            FROM km_groups g WHERE g.invite_code=?""", (invite_code,)).fetchone()
    if not row:
        raise HTTPException(status_code=404, detail="Приглашение не найдено или устарело")
    return {"ok":True,"group":dict(row)}


@app.post("/api/groups/join")
def join_group(data: dict, user=Depends(current_user)):
    invite = str(data.get("invite_code","")).strip()
    now = int(time.time())
    with db() as conn:
        group = conn.execute("SELECT id,title FROM km_groups WHERE invite_code=?", (invite,)).fetchone()
        if not group:
            raise HTTPException(status_code=404, detail="Приглашение не найдено или устарело")
        exists = conn.execute("SELECT 1 FROM km_group_members WHERE group_id=? AND user_id=?", (group["id"],user["id"])).fetchone()
        if exists:
            return {"ok":True,"already_member":True,"group":{"id":group["id"],"title":group["title"]}}
        conn.execute("INSERT INTO km_group_members(group_id,user_id,joined_at,role) VALUES(?,?,?,'member')", (group["id"],user["id"],now))
        event_text = user["name"] + " вступил(а) в группу · " + time.strftime("%d.%m.%Y %H:%M", time.localtime(now))
        conn.execute("INSERT INTO messages(sender_id,recipient_id,text,created_at,media_type) VALUES(?,?,?,?,?)", (user["id"],group["id"],event_text,now,"system"))
        members = conn.execute("SELECT user_id FROM km_group_members WHERE group_id=? AND user_id<>?", (group["id"],user["id"])).fetchall()
        for member in members:
            add_notification(conn,member["user_id"],"group","Новый участник",user["name"]+" вступил(а) в группу «"+group["title"]+"».",{"group_id":group["id"]})
    return {"ok":True,"group":{"id":group["id"],"title":group["title"]}}


def is_owner(user: sqlite3.Row) -> bool:
    return user["email"].strip().lower() == ADMIN_EMAIL


def add_notification(conn: sqlite3.Connection, user_id: str, kind: str, title: str, body: str, payload: dict | None = None) -> None:
    conn.execute("INSERT INTO notifications(user_id,kind,title,body,payload,created_at) VALUES(?,?,?,?,?,?)",
                 (user_id,kind,title,body,json.dumps(payload or {},ensure_ascii=False),int(time.time())))


@app.get("/api/economy")
def economy_me(user=Depends(current_user)):
    with db() as conn:
        catalog=conn.execute("SELECT gift_key,title,description,price,art_key,animation_key FROM gift_catalog WHERE active=1 ORDER BY price").fetchall()
        balance=conn.execute("SELECT grims FROM users WHERE id=?",(user["id"],)).fetchone()["grims"]
    return {"ok":True,"balance":int(balance or 0),"currency":"Grims","catalog":[dict(x) for x in catalog]}


@app.post("/api/admin/grims/{user_id}")
def admin_grims(user_id:str,data:dict,user=Depends(current_user)):
    if not is_owner(user): raise HTTPException(status_code=403,detail="Выдавать Grims может только владелец KayroMess")
    amount=int(data.get("amount",0))
    if amount<1 or amount>100000000: raise HTTPException(status_code=422,detail="Количество Grims должно быть от 1 до 100000000")
    with db() as conn:
        target=conn.execute("SELECT id FROM users WHERE id=?",(user_id.upper(),)).fetchone()
        if not target: raise HTTPException(status_code=404,detail="Пользователь не найден")
        conn.execute("UPDATE users SET grims=grims+? WHERE id=?",(amount,target["id"]))
        conn.execute("INSERT INTO grims_transactions(user_id,delta,reason,created_at) VALUES(?,?,?,?)",(target["id"],amount,"owner_grant",int(time.time())))
        balance=conn.execute("SELECT grims FROM users WHERE id=?",(target["id"],)).fetchone()["grims"]
        add_notification(conn,target["id"],"grims","Начисление Grims",f"Владелец начислил {amount} Grims.",{"amount":amount})
    return {"ok":True,"balance":int(balance)}


@app.get("/api/users/{user_id}/gifts")
def public_user_gifts(user_id:str,user=Depends(current_user)):
    with db() as conn:
        rows=conn.execute("""SELECT g.id,g.gift_key,g.paid_price,g.created_at,c.title,c.description,c.art_key,c.animation_key
        FROM user_gifts g JOIN gift_catalog c ON c.gift_key=g.gift_key
        WHERE g.owner_id=? AND g.status='owned' AND g.hidden=0 ORDER BY g.created_at DESC""",(user_id.upper(),)).fetchall()
    return {"ok":True,"items":[dict(x) for x in rows]}


@app.get("/api/gifts/mine")
def my_gifts(user=Depends(current_user)):
    with db() as conn:
        rows=conn.execute("""SELECT g.id,g.gift_key,g.paid_price,g.created_at,g.hidden,c.title,c.description,c.art_key,c.animation_key
        FROM user_gifts g JOIN gift_catalog c ON c.gift_key=g.gift_key
        WHERE g.owner_id=? AND g.status='owned' ORDER BY g.created_at DESC""",(user["id"],)).fetchall()
    return {"ok":True,"items":[dict(x) for x in rows]}


@app.post("/api/gifts/send")
def send_gift(data:dict,user=Depends(current_user)):
    recipient_id=str(data.get("recipient_id","")).strip().upper()
    gift_key=str(data.get("gift_key","")).strip()
    if recipient_id==user["id"]: raise HTTPException(status_code=400,detail="Нельзя отправить подарок самому себе")
    with db() as conn:
        conn.execute("BEGIN IMMEDIATE")
        recipient=conn.execute("SELECT id,is_banned FROM users WHERE id=?",(recipient_id,)).fetchone()
        gift=conn.execute("SELECT * FROM gift_catalog WHERE gift_key=? AND active=1",(gift_key,)).fetchone()
        if not recipient: raise HTTPException(status_code=404,detail="Получатель не найден")
        if recipient["is_banned"]: raise HTTPException(status_code=403,detail="Получатель заблокирован")
        if not gift: raise HTTPException(status_code=404,detail="Подарок не найден")
        price=int(gift["price"])
        balance=conn.execute("SELECT grims FROM users WHERE id=?",(user["id"],)).fetchone()["grims"]
        if int(balance or 0)<price: raise HTTPException(status_code=400,detail="Недостаточно Grims")
        conn.execute("UPDATE users SET grims=grims-? WHERE id=?",(price,user["id"]))
        cur=conn.execute("INSERT INTO user_gifts(owner_id,sender_id,gift_key,paid_price,created_at) VALUES(?,?,?,?,?)",(recipient_id,user["id"],gift_key,price,int(time.time())))
        gift_id=int(cur.lastrowid)
        conn.execute("INSERT INTO grims_transactions(user_id,delta,reason,reference_id,created_at) VALUES(?,?,?,?,?)",(user["id"],-price,"gift_sent",gift_id,int(time.time())))
        message=conn.execute("INSERT INTO messages(sender_id,recipient_id,text,created_at,gift_id,gift_key) VALUES(?,?,?,?,?,?)",(user["id"],recipient_id,"Подарок: "+gift["title"],int(time.time()),gift_id,gift_key))
        add_notification(conn,recipient_id,"gift","Новый подарок",f"Тебе отправили подарок «{gift['title']}».",{"gift_id":gift_id,"sender_id":user["id"]})
        balance=conn.execute("SELECT grims FROM users WHERE id=?",(user["id"],)).fetchone()["grims"]
    return {"ok":True,"gift_id":gift_id,"message_id":int(message.lastrowid),"balance":int(balance)}


@app.post("/api/gifts/{gift_id}/hide")
def hide_gift(gift_id:int,data:dict,user=Depends(current_user)):
    hidden=bool(data.get("hidden",True))
    with db() as conn:
        cur=conn.execute("UPDATE user_gifts SET hidden=? WHERE id=? AND owner_id=? AND status='owned'",(int(hidden),gift_id,user["id"]))
        if cur.rowcount==0: raise HTTPException(status_code=404,detail="Подарок не найден в твоей коллекции")
    return {"ok":True,"hidden":hidden}


@app.post("/api/gifts/{gift_id}/sell")
def sell_gift(gift_id:int,user=Depends(current_user)):
    with db() as conn:
        conn.execute("BEGIN IMMEDIATE")
        gift=conn.execute("SELECT * FROM user_gifts WHERE id=? AND owner_id=? AND status='owned'",(gift_id,user["id"])).fetchone()
        if not gift: raise HTTPException(status_code=404,detail="Подарок уже продан или не принадлежит тебе")
        paid=int(gift["paid_price"]); payout=paid*80//100; commission=paid-payout
        conn.execute("UPDATE user_gifts SET status='sold',sold_at=? WHERE id=?",(int(time.time()),gift_id))
        conn.execute("UPDATE users SET grims=grims+? WHERE id=?",(payout,user["id"]))
        conn.execute("INSERT INTO grims_transactions(user_id,delta,reason,reference_id,created_at) VALUES(?,?,?,?,?)",(user["id"],payout,"gift_sale",gift_id,int(time.time())))
        owner=conn.execute("SELECT id FROM users WHERE lower(email)=?",(ADMIN_EMAIL,)).fetchone()
        if owner and commission:
            conn.execute("UPDATE users SET grims=grims+? WHERE id=?",(commission,owner["id"]))
            conn.execute("INSERT INTO grims_transactions(user_id,delta,reason,reference_id,created_at) VALUES(?,?,?,?,?)",(owner["id"],commission,"gift_sale_commission",gift_id,int(time.time())))
        balance=conn.execute("SELECT grims FROM users WHERE id=?",(user["id"],)).fetchone()["grims"]
    return {"ok":True,"payout":payout,"commission":commission,"balance":int(balance)}


@app.get("/api/usernames/collectible")
def collectible_names(user=Depends(current_user)):
    with db() as conn:
        rows=conn.execute("SELECT username,purchased_at,price FROM collectible_usernames WHERE user_id=? ORDER BY purchased_at",(user["id"],)).fetchall()
        balance=conn.execute("SELECT grims FROM users WHERE id=?",(user["id"],)).fetchone()["grims"]
    return {"ok":True,"items":[dict(x) for x in rows],"balance":int(balance or 0),"price":100}


@app.post("/api/usernames/collectible")
def buy_collectible_username(data:dict,user=Depends(current_user)):
    username=str(data.get("username","")).strip().lstrip("@")
    if not re.fullmatch(r"[A-Za-z0-9_]{4,20}",username): raise HTTPException(status_code=422,detail="Username должен содержать 4–20 символов: латиница, цифры или _")
    price=100
    with db() as conn:
        taken=conn.execute("SELECT id FROM users WHERE username=? COLLATE NOCASE AND id<>?",(username,user["id"])).fetchone()
        owned=conn.execute("SELECT id FROM collectible_usernames WHERE username=? COLLATE NOCASE",(username,)).fetchone()
        if taken or owned: raise HTTPException(status_code=409,detail="Этот username уже занят")
        balance=conn.execute("SELECT grims FROM users WHERE id=?",(user["id"],)).fetchone()["grims"]
        if int(balance or 0)<price: raise HTTPException(status_code=400,detail="Для коллекционного username нужно 100 Grims")
        conn.execute("UPDATE users SET grims=grims-? WHERE id=?",(price,user["id"]))
        conn.execute("INSERT INTO collectible_usernames(user_id,username,purchased_at,price) VALUES(?,?,?,?)",(user["id"],username,int(time.time()),price))
        conn.execute("INSERT INTO grims_transactions(user_id,delta,reason,created_at) VALUES(?,?,?,?)",(user["id"],-price,"collectible_username",int(time.time())))
        balance=conn.execute("SELECT grims FROM users WHERE id=?",(user["id"],)).fetchone()["grims"]
    return {"ok":True,"username":username,"balance":int(balance)}


@app.get("/api/notifications")
def list_notifications(user=Depends(current_user)):
    with db() as conn:
        rows=conn.execute("SELECT id,kind,title,body,payload,created_at,read_at FROM notifications WHERE user_id=? ORDER BY id DESC LIMIT 100",(user["id"],)).fetchall()
    return {"ok":True,"items":[dict(x) for x in rows]}


@app.post("/api/notifications/read")
def mark_notifications_read(data:dict,user=Depends(current_user)):
    ids=data.get("ids",[])
    if not isinstance(ids,list): raise HTTPException(status_code=422,detail="ids должен быть списком")
    normalized=[int(x) for x in ids[:100] if str(x).isdigit()]
    with db() as conn:
        if normalized:
            placeholders=",".join("?" for _ in normalized)
            conn.execute(f"UPDATE notifications SET read_at=? WHERE user_id=? AND id IN ({placeholders})",[int(time.time()),user["id"],*normalized])
    return {"ok":True,"updated":len(normalized)}

@app.get("/api/news")
def get_news(user=Depends(current_user)):
    with db() as conn:
        rows = conn.execute("SELECT id,title,body,created_at FROM service_messages ORDER BY id DESC LIMIT 100").fetchall()
    return {"ok": True, "items": [dict(row) for row in rows]}


@app.post("/api/admin/news")
def publish_news(data: NewsPost, user=Depends(current_user)):
    if user["email"].lower() != ADMIN_EMAIL:
        raise HTTPException(status_code=403, detail="Публиковать новости может только владелец")
    with db() as conn:
        cursor = conn.execute("INSERT INTO service_messages(title,body,created_at,author_email) VALUES(?,?,?,?)",
                               (data.title.strip(), data.body.strip(), int(time.time()), user["email"]))
        item = conn.execute("SELECT id,title,body,created_at FROM service_messages WHERE id=?", (cursor.lastrowid,)).fetchone()
    return {"ok": True, "item": dict(item)}


@app.post("/api/presence/ping")
def presence_ping(user=Depends(current_user)):
    with db() as conn:
        conn.execute("UPDATE users SET last_seen=? WHERE id=?", (int(time.time()), user["id"]))
    return {"ok": True}


@app.get("/api/presence")
def presence(user=Depends(current_user)):
    cutoff = int(time.time()) - 90
    with db() as conn:
        count = conn.execute("SELECT COUNT(*) AS n FROM users WHERE last_seen>=?", (cutoff,)).fetchone()["n"]
    return {"ok": True, "online": count, "updated_at": int(time.time())}
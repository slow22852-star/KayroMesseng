# KayroMess API

Python/FastAPI backend for email-code sign-in, user profiles, ID lookup, the official service/news channel, and online presence.

## Wispbyte setup

Create a **separate Python service** for KayroMess (do not replace the AfinoAi service). Upload this `server/` directory as the service files.

Startup command:

```bash
pip install -r requirements.txt && uvicorn main:app --host 0.0.0.0 --port ${PORT:-8000}
```

Set these Environment variables in the hosting panel. Never commit a real `.env` file:

- `SECRET_KEY`: long random private value (at least 32 random characters)
- `ADMIN_EMAIL`: the owner's email; only this account can publish service news
- `SMTP_HOST`: for Gmail, `smtp.gmail.com`
- `SMTP_PORT`: `587`
- `SMTP_USER`: mailbox used to send sign-in codes
- `SMTP_PASS`: newly generated mail-provider app password
- `SMTP_FROM`: optional sender label, e.g. `KayroMess <mail@example.com>`
- `DB_PATH`: optional persistent path, e.g. `./data/kayromess.sqlite3`
- `PORT`: supplied by the host

After startup, open `https://YOUR-SERVICE-DOMAIN/health`. It should return JSON with `"ok": true`.

## API endpoints

- `POST /api/auth/request-code` — send a six-digit code; 60-second resend cooldown
- `POST /api/auth/verify-code` — verify code; existing users receive a session, new users receive a short-lived registration token
- `POST /api/auth/register` — create profile; username is 4–20 Latin letters, digits or underscore
- `GET /api/profile/me` — current profile
- `GET /api/users/by-id/{id}` — lookup by KayroMess ID
- `GET /api/news` — official service/news posts
- `POST /api/admin/news` — publish; owner email only
- `POST /api/presence/ping` and `GET /api/presence` — online presence (90-second heartbeat window)

Interactive API docs: `/docs`.

## Notes

SQLite is suitable for the first small test group. Ensure the hosting plan keeps the `DB_PATH` directory persistent across restarts. Use HTTPS for the Android app. This first backend does not yet implement person-to-person message delivery or push notifications; those need a separate messaging/WebSocket phase.

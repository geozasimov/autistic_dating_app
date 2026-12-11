# Сервер демо

Требуется Python 3.10+; внешние пакеты не нужны.

Windows: запустить `start-backend.bat`. В консоли появятся три разных кода: `you`, `friend1`, `friend2`. Файл `data/invites.json` с кодами и база `data/dating.sqlite3` создаются при первом запуске и не публикуются в Git.

Проверка: открыть `http://127.0.0.1:8765/health` — ответ `{"status":"ok"}`. Тесты: `python -m unittest discover -s backend -p test_server.py` из корня проекта.

Для друзей через интернет запустить `start-tunnel.bat` во втором окне. При первом запуске скрипт скачает [cloudflared с официального GitHub Cloudflare](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/downloads/) в игнорируемый Git каталог `tools/`. Он выдаст временный HTTPS-адрес `https://....trycloudflare.com`. Передать друзьям **адрес и каждому свой код**. Оба окна должны оставаться открытыми. При новом запуске туннеля адрес меняется; коды сохраняются. Quick Tunnel предназначен для тестов, не для постоянного сервиса.

Если все телефоны в одной Wi-Fi сети, сервер можно запустить `python server.py --host 0.0.0.0`, а в приложении указать `http://IP_КОМПЬЮТЕРА:8765`. Для этого Windows Firewall должен разрешить входящие подключения к Python на частной сети. HTTP подходит только для вымышленных демоданных: код передаётся без шифрования.

API: `POST /api/session`, `GET/PUT /api/me`, `GET /api/profiles`, `POST/DELETE /api/likes/{id}`, `GET /api/chats`, `GET/POST /api/chats/{id}`, `POST /api/chats/{id}/read`, `POST/DELETE /api/me/photo`, `GET /api/photos/{id}`. Для всех запросов кроме входа и health требуется `Authorization: Bearer <личный код>`. Чат доступен только при взаимной симпатии. Фото загружается как JPEG в JSON `{"data":"<base64>"}` (до 1,5 МБ), а сервер хранит его в SQLite.

В 0.7 GET /api/chats/{id}?before=123 возвращает до 200 сообщений с меньшими ID в хронологическом порядке. POST /api/chats/{id}/read принимает JSON {"ids":[121,122],"share":false}. Флаг определяет видимость отметки для отправителя при первом просмотре. Сервер обновляет только входящие сообщения этого диалога. Поле purpose в анкете необязательно, до 120 знаков.

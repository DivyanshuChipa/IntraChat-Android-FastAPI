# lan_server/users.py

# ===== File: users.py =====
import sqlite3
from passlib.hash import pbkdf2_sha256
import os
import sys
from paths import get_db_path

DATABASE_NAME = get_db_path()


def init_db():
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()

    # Users Table
    cursor.execute("""
        CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            username TEXT UNIQUE NOT NULL,
            password_hash TEXT NOT NULL,
            profile_photo TEXT DEFAULT NULL,
            is_approved INTEGER DEFAULT 1
        )
    """)

    # Config Table
    cursor.execute("""
        CREATE TABLE IF NOT EXISTS config (
            key TEXT PRIMARY KEY,
            value TEXT
        )
    """)
    cursor.execute(
        "INSERT OR IGNORE INTO config (key, value) VALUES ('require_approval', '0')"
    )
    cursor.execute(
        "INSERT OR IGNORE INTO config (key, value) VALUES ('discovery_enabled', '0')"
    )

    try:
        cursor.execute("ALTER TABLE users ADD COLUMN is_approved INTEGER DEFAULT 1")
    except sqlite3.OperationalError:
        pass

    # BYOK: Per-User Personal AI Keys
    try:
        cursor.execute("ALTER TABLE users ADD COLUMN custom_gemini_key TEXT DEFAULT NULL")
    except sqlite3.OperationalError:
        pass

    try:
        cursor.execute("ALTER TABLE users ADD COLUMN custom_sarvam_key TEXT DEFAULT NULL")
    except sqlite3.OperationalError:
        pass

    conn.commit()
    conn.close()


# --- Config Helpers ---
def set_config_value(key: str, value: str):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute("INSERT OR REPLACE INTO config (key, value) VALUES (?, ?)", (key, str(value)))
    conn.commit()
    conn.close()


def get_config_value(key: str) -> str:
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute("SELECT value FROM config WHERE key = ?", (key,))
    row = cursor.fetchone()
    conn.close()
    return row[0] if row else ""


# --- Weather Location Config Helpers ---
def get_default_location():
    """
    Fetch weather default location from config table.
    Falls back to Maheshpura coordinates when missing/invalid.
    """
    lat = 26.2183
    lon = 78.1828

    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "SELECT key, value FROM config WHERE key IN ('default_lat', 'default_lon')"
    )
    rows = cursor.fetchall()
    conn.close()

    for key, value in rows:
        try:
            if key == "default_lat":
                lat = float(value)
            elif key == "default_lon":
                lon = float(value)
        except (TypeError, ValueError):
            continue

    return lat, lon


def set_default_location(lat: float, lon: float):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('default_lat', ?)",
        (str(lat),),
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('default_lon', ?)",
        (str(lon),),
    )
    conn.commit()
    conn.close()


# --- Smart Environment Monitor Settings ---
def get_environment_settings():
    """
    Fetches the Smart Environment Monitor settings.
    Defaults: sentinel_enabled=1, mode=auto, temp=40.0, wind=40.0, rain=5.0
    """
    settings = {
        "sentinel_enabled": "1",
        "env_mode": "auto",
        "alert_temp": 40.0,
        "alert_cold_temp": 12.0,
        "alert_wind": 40.0,
        "alert_rain": 5.0,
    }

    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "SELECT key, value FROM config WHERE key IN ('sentinel_enabled', 'env_mode', 'alert_temp', 'alert_cold_temp', 'alert_wind', 'alert_rain')"
    )
    rows = cursor.fetchall()
    conn.close()

    for key, value in rows:
        try:
            if key in ("env_mode", "sentinel_enabled"):
                settings[key] = value
            else:
                settings[key] = float(value)
        except ValueError:
            pass

    return settings


def set_environment_settings(
    enabled: bool, mode: str, temp: float, wind: float, rain: float, cold_temp: float = 12.0
):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    enabled_val = "1" if enabled else "0"
    cursor.executemany(
        "INSERT OR REPLACE INTO config (key, value) VALUES (?, ?)",
        [
            ("sentinel_enabled", enabled_val),
            ("env_mode", mode),
            ("alert_temp", str(temp)),
            ("alert_cold_temp", str(cold_temp)),
            ("alert_wind", str(wind)),
            ("alert_rain", str(rain)),
        ],
    )
    conn.commit()
    conn.close()


def set_require_approval(enabled: bool):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    val = "1" if enabled else "0"
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('require_approval', ?)",
        (val,),
    )
    conn.commit()
    conn.close()


def get_require_approval():
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute("SELECT value FROM config WHERE key='require_approval'")
    row = cursor.fetchone()
    conn.close()
    return row[0] == "1" if row else False


def set_server_discovery(enabled: bool):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    val = "1" if enabled else "0"
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('discovery_enabled', ?)",
        (val,),
    )
    conn.commit()
    conn.close()


def get_server_discovery() -> bool:
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute("SELECT value FROM config WHERE key='discovery_enabled'")
    row = cursor.fetchone()
    conn.close()
    # Default is False (OFF) as requested
    return row[0] == "1" if row else False


def approve_user_db(username):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute("UPDATE users SET is_approved = 1 WHERE username = ?", (username,))
    conn.commit()
    conn.close()


# --- Security Check for WebSocket ---
def is_user_approved(username):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute("SELECT is_approved FROM users WHERE username=?", (username,))
    result = cursor.fetchone()
    conn.close()
    # Agar user exist karta hai aur approved (1) hai, tabhi True
    return result is not None and result[0] == 1


# --- Modified Registration ---
def register_user(username, password):
    approval_needed = get_require_approval()
    is_approved = 0 if approval_needed else 1

    hash = pbkdf2_sha256.hash(password)
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    try:
        cursor.execute(
            "INSERT INTO users (username, password_hash, is_approved) VALUES (?, ?, ?)",
            (username, hash, is_approved),
        )
        conn.commit()

        if approval_needed:
            return {
                "success": True,
                "message": "Registration successful! Wait for Admin approval.",
            }
        else:
            return {"success": True, "message": "User registered successfully"}

    except sqlite3.IntegrityError:
        return {"success": False, "message": "Username already taken"}
    except Exception as e:
        return {"success": False, "message": str(e)}
    finally:
        conn.close()


# --- 🔥 FINAL LOGIN LOGIC (PRO STYLE) ---


def verify_user(username, password):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "SELECT password_hash, is_approved FROM users WHERE username=?", (username,)
    )
    result = cursor.fetchone()
    conn.close()

    if result:
        password_hash = result[0]
        is_approved = result[1]

        if pbkdf2_sha256.verify(password, password_hash):
            if is_approved == 0:
                # ✅ Dictionary Return (ChatGPT recommended)
                return {"status": "PENDING"}
            return {"status": "OK"}

    return {"status": "INVALID"}


# (Baaki functions same rahenge: get_all_users, delete_user_data, etc...)
def get_all_users():
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    try:
        cursor.execute("SELECT id, username, profile_photo, is_approved FROM users")
        return [
            {
                "id": row[0],
                "username": row[1],
                "profile_photo": row[2],
                "is_approved": bool(row[3]),
            }
            for row in cursor
        ]
    except Exception:
        return []
    finally:
        conn.close()


def get_all_usernames_except(exclude_username: str):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    try:
        cursor.execute(
            "SELECT username FROM users WHERE username != ?", (exclude_username,)
        )
        return [row[0] for row in cursor]
    except Exception:
        return []
    finally:
        conn.close()


def delete_user_data(username):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    try:
        cursor.execute("SELECT profile_photo FROM users WHERE username=?", (username,))
        result = cursor.fetchone()
        if result and result[0]:
            photo_path = result[0]
            if photo_path.startswith("/"):
                photo_path = photo_path[1:]
            if os.path.exists(photo_path):
                os.remove(photo_path)
        cursor.execute("DELETE FROM users WHERE username=?", (username,))
        conn.commit()
        return {"success": True, "message": "Account deleted successfully"}
    except Exception as e:
        return {"success": False, "message": str(e)}
    finally:
        conn.close()


def reset_user_password(username, new_password):
    new_hash = pbkdf2_sha256.hash(new_password)
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "UPDATE users SET password_hash = ? WHERE username = ?", (new_hash, username)
    )
    conn.commit()
    conn.close()
    return {"success": True, "message": "Password reset successfully"}


def update_user_photo(username, file_path):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "UPDATE users SET profile_photo = ? WHERE username = ?", (file_path, username)
    )
    conn.commit()
    conn.close()


# --- AI Config Helpers ---
def get_ai_config():
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "SELECT key, value FROM config WHERE key IN ('ai_enabled', 'ai_model', 'ollama_url', 'ai_vision_model', 'ai_fallback', 'ai_smart_models', 'voice_node_url', 'voice_node_enabled', 'ai_provider', 'node2_llama_url', 'voice_provider', 'voice_speaker')"
    )
    rows = cursor.fetchall()
    conn.close()

    # 🌟 NEW DEFAULTS
    config = {
        "ai_enabled": False,
        "ai_model": "gpt-oss:20b-cloud",
        "ollama_url": "http://localhost:11434",
        "ai_provider": "auto",  # auto, ollama, llamacpp, gemini, sarvam
        "ai_vision_model": "gemma:27b-cloud",  # Naya Vision Model
        "ai_fallback": "gemma3:270m",  # Naya Fallback Model
        "ai_smart_models": "gpt-oss:20b-cloud, llama3:8b",  # Inko Vector DB milega
        "voice_node_url": "http://localhost:8005",  # 🎙️ Node 2 Voice Microservice
        "voice_node_enabled": False,
        "node2_llama_url": "",  # 🧠 Cognitive llama.cpp Worker URL (e.g. http://192.168.31.94:8080)
        "voice_provider": "auto",  # auto, sarvam, node2, local
        "voice_speaker": "simran_enhi_companion",  # Sarvam Bulbul v4-flash Indian female companion
    }

    for key, value in rows:
        if key in ("ai_enabled", "voice_node_enabled"):
            config[key] = value == "1"
        else:
            config[key] = value

    return config


def set_ai_config(
    enabled: bool,
    model: str,
    url: str,
    vision_model: str,
    fallback: str,
    smart_models: str,
    voice_node_url: str = "http://localhost:8005",
    voice_node_enabled: bool = False,
    ai_provider: str = "auto",
    node2_llama_url: str = "",
    voice_provider: str = "auto",
    voice_speaker: str = "simran_enhi_companion",
):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('ai_enabled', ?)",
        ("1" if enabled else "0",),
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('ai_model', ?)", (model,)
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('ollama_url', ?)", (url,)
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('ai_provider', ?)", (ai_provider,)
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('ai_vision_model', ?)",
        (vision_model,),
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('ai_fallback', ?)",
        (fallback,),
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('ai_smart_models', ?)",
        (smart_models,),
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('voice_node_url', ?)",
        (voice_node_url,),
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('voice_node_enabled', ?)",
        ("1" if voice_node_enabled else "0",),
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('node2_llama_url', ?)",
        (node2_llama_url or "",),
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('voice_provider', ?)",
        (voice_provider or "auto",),
    )
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('voice_speaker', ?)",
        (voice_speaker or "simran_enhi_companion",),
    )
    conn.commit()
    conn.close()


# --- Admin Key Persistence ---
def get_admin_key_db():
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute("SELECT value FROM config WHERE key='admin_key'")
    row = cursor.fetchone()
    conn.close()
    return row[0] if row else None


def set_admin_key_db(key: str):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('admin_key', ?)", (key,)
    )
    conn.commit()
    conn.close()


def get_rotate_admin_key_db() -> bool:
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute("SELECT value FROM config WHERE key='rotate_admin_key_on_restart'")
    row = cursor.fetchone()
    conn.close()
    return (row[0] == "true") if row else False


def set_rotate_admin_key_db(enabled: bool):
    conn = sqlite3.connect(DATABASE_NAME)
    cursor = conn.cursor()
    cursor.execute(
        "INSERT OR REPLACE INTO config (key, value) VALUES ('rotate_admin_key_on_restart', ?)",
        ("true" if enabled else "false",)
    )
    conn.commit()
    conn.close()

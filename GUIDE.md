# 🚀 IntraLAN (Intra 4) - Complete User & Setup Guide

Ye guide **IntraLAN** ke naye users aur developers dono ke liye hai. Ab aapko manual IP type karne ya complex setup karne ki zarurat nahi hai!

---

## ⚡ Quick Start (Easy Mode - Recommended)

1. **IntraServer Download & Run Karein:**
   - Apne **Windows PC (`.exe`)** ya **Android Device (`.apk`)** par **IntraServer** download karke start karein ([intralan.intratools.in](https://intralan.intratools.in)).
2. **Same Wi-Fi se Connect Karein:**
   - Ensure karein ki aapka phone aur server device **ek hi Wi-Fi router** (JioFiber, Airtel, BSNL, ya mobile hotspot) se connected hon.
3. **Intra App Open Karein:**
   - Pehli baar open karne par **Lumir** aapko Welcome Tour dikhayegi.
   - App **automatically** aapka local server discover kar lega (zero manual IP setup)!

---

## 🌟 Key Features (Intra 4)
- **Zero-Copy Media & Message Forwarding:** Images, videos aur text messages bina duplicate file banaye turant forward karein (Android + Web Chat).
- **Lumir AI Assistant:** Voice aur text chat ke sath aapka personal offline AI companion.
- **WebDrop & SMB Browser:** Browser se seedha phone/PC par high-speed file transfer.
- **IntraPlay (IPTV Hub):** Bring Your Own Playlist (BYOP) — apni `.m3u` playlist add karke local network par stream karein.
- **Auto-Start on Boot:** Phone restart hone par background service automatically reconnect ho jati hai.

---

# 🛠️ Developer / Manual Backend Guide (Windows + Linux)

Agar aap source code se backend run karna chahte hain, toh niche diye gaye steps follow karein:

## 📦 Required cheezein

1. **Python 3.x** installed ho (Windows ya Linux).
2. Phone + computer **same Wi-Fi/LAN** pe hon.
3. Repo ka folder open ho: `IntraChat-Android-FastAPI`.

---

## 🪟 Windows (easy mode)

### 1) Normal start
Root folder me `Start_Server.bat` par double-click karo.

Ye script automatically karegi:
- Python check,
- `backend/venv` create (agar nahi hai),
- `requirements.txt` se install/update,
- server run.

### 2) Background me start
CMD me root folder khol ke run karo:
```bat
Start_Server.bat --background
```
Isse server ek minimized background window me start ho jayega.

### 3) Stop kaise karein
- **Task Manager** open karo,
- `python.exe` process dhundo (jo backend run kar raha ho),
- **End Task** karo.

> Tip: Agar doubt ho, pehle app me connection check kar lo, phir wrong process mat kill karo.

---

## 🐧 Linux

### Option A: Manual start (terminal based)

```bash
chmod +x start_server.sh
./start_server.sh
```

Ye bhi Windows script jaisa hi kaam karta hai:
- venv create,
- dependencies install/update,
- backend run.

### Option B: systemd service (auto-start on boot)

- `run_server.py` default me auto-reload on rakhta hai (dev easy ho jata hai).
- systemd service ke liye script automatically `--no-reload` use karti hai (stable run ke liye).

#### Install service
```bash
chmod +x setup_systemd.sh
sudo ./setup_systemd.sh install
```

Useful commands:
```bash
sudo systemctl status intra_backend.service
sudo systemctl restart intra_backend.service
sudo journalctl -u intra_backend.service -f
```

#### Uninstall service (important)
Agar service hatani ho:
```bash
sudo ./setup_systemd.sh uninstall
```
Ye command:
- service stop karegi,
- disable karegi,
- service file remove karegi,
- daemon reload karegi.

---

## 📱 Android App me IP kaise daalein

1. Backend run hone ke baad terminal me IP dikhega (example: `192.168.1.10`).
2. Intra Android app open karo.
3. Server IP field me woh IP enter karo.
4. Connect karo.

---

## 🛠 Troubleshooting (common problems)

- **Connection fail:** Firewall me port `8000` allow karo.
- **Server nahi chal raha:** script dubara run karo aur errors check karo.
- **pip issue:** internet on rakho, fir script rerun karo.
- **Wrong IP:** ensure phone/computer same Wi-Fi pe ho.

---

## ✅ Quick command cheat sheet

### Linux
```bash
./start_server.sh
sudo ./setup_systemd.sh install
sudo ./setup_systemd.sh uninstall
```

### Windows
```bat
Start_Server.bat
Start_Server.bat --background
```

---

## 🛠️ Extra Tools (Important)

Intra Backend kuch advanced features ke liye system tools use karta hai. Agar script inko auto-install nahi kar pati, toh aap manually install kar sakte hain:

### 1. FFmpeg (Video Compression/Conversion)
- **Windows:** `winget install Gyan.FFmpeg` ya [ffmpeg.org](https://ffmpeg.org/download.html) se download karein.
- **Linux:** `sudo apt install ffmpeg`

### 2. Tesseract OCR (Image to Text)
- **Windows:** `winget install UB-Mannheim.TesseractOCR` ya [GitHub](https://github.com/UB-Mannheim/tesseract/wiki) se installer download karein.
- **Linux:** `sudo apt install tesseract-ocr tesseract-ocr-hin` (Hindi support ke liye).

### 3. Ghostscript (PDF Compression)
- **Windows:** `winget install ArtifexSoftware.Ghostscript` ya [ghostscript.com](https://ghostscript.com/releases/gsdnld.html) se download karein.
- **Linux:** `sudo apt install ghostscript`

### 4. ChromaDB (AI Memory)
- Ye `pip install -r requirements.txt` ke waqt install ho jayega.
- **Windows Tip:** Agar error aaye "C++ Build Tools missing", toh [Visual Studio Build Tools](https://visualstudio.microsoft.com/visual-cpp-build-tools/) install karein aur "Desktop development with C++" select karein.

---
Made with ❤️ for Intra users (especially beginners).

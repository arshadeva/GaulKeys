# GaulKeys — by Oscar Mandala

Keyboard Android: ketik bahasa Indonesia, translate ke English gaul US/UK.

## Build lewat GitHub Actions (bisa dari HP pakai Termux)
1. Buat repo kosong di GitHub (sebaiknya **private**).
2. Di Termux:

       pkg install git gh unzip
       termux-setup-storage
       unzip ~/storage/downloads/GaulKeys.zip -d ~
       cd ~/GaulKeys
       gh auth login -s workflow
       git init -b main && git add .
       git config user.name "Oscar Mandala"
       git config user.email "EMAIL-KAMU"
       git commit -m "GaulKeys v1"
       git remote add origin https://github.com/USERNAME/GaulKeys.git
       git push -u origin main

3. Buka tab **Actions**, tunggu "Build APK" hijau, unduh artifact **GaulKeys-APK**, ekstrak, install.

## Pakai
1. Buka GaulKeys → Aktifkan keyboard → Jadikan keyboard utama.
2. Isi API key Gemini (https://aistudio.google.com/apikey) → Simpan.
3. Di chat: ketik Indonesia → Translate → Pakai (atau Undo).
   Ikon semua vektor (sumber SVG di folder `svg/`). Tombol wajah membuka menu emoji.
   Tombol atas: US/UK, level (Santai/Gaul/Slang), tema, setting.

## Catatan
- Translate butuh internet; mengetik biasa bisa offline.
- Belum ada autocorrect/saran kata.
- `app/debug.keystore` hanya untuk pemakaian pribadi, bukan untuk rilis Play Store.

# UltraLauncher - MVVM Android Launcher with Room Database

UltraLauncher is a lightweight (<5MB), high-performance, feature-packed custom Android Launcher engineered with **Kotlin (100%)**, **Jetpack Compose**, and the modern **MVVM Architecture** with **Room Data Cache Synchronization**. 

---

## 🛠️ Arsitektur Teknik & Struktur
Aplikasi mengikuti pola clean MVVM dengan pemisahan dependensi:
- **`com.example.data.database`**: Menyimpan Room Entity (`AppEntity`, `TagEntity`, `LayoutEntity`, `GestureEntity`, `HapticPatternEntity`, `MoodRuleEntity`), DAO, dan database builder `AppDatabase`.
- **`com.example.data.repository`**: `LauncherRepository` mensinkronkan data aplikasi dari `PackageManager` lokal ke SQLite secara hemat performa (lazily caching drawables).
- **`com.example.ui`**: `LauncherViewModel` bertindak sebagai *single source of truth* untuk state navigasi, hitung mundur focus, eksekusi gesture, dan debug console.
- **`LauncherScreens.kt`**: Seluruh komponen UI ditenagai penuh oleh Jetpack Compose Material 3 modern demi rendering cepat 120 FPS.

---

## 🔥 Panduan Fitur & Cara Menjalankannya

### 1. Kustomisasi Grid & At a Glance Widget
- Di bagian atas layar utama, widget pintar **At a Glance** menampilkan real-time kalender tanggal, cuaca, dan status persentase baterai ponsel Anda.
- Grid utama disusun secara adaptif selebar **4 Kolom** yang dinamis sesuai data koordinat SQLite (`LayoutEntity`).

### 2. Double Mode App Drawer (Laci Aplikasi Ganda - Ruang Mur)
- Geser ke atas (**Swipe Up**) di area kosong layar utama untuk membuka laci aplikasi.
- Laci aplikasi mendukung **gaya laci ganda** Mur Launcher: tab **Drawer Utama** dan **Drawer Sekunder** dapat digeser secara horizontal untuk melihat daftar aplikasi yang terbagi rata.
- Filter cepat berdasarkan kategori tag ("Social", "Games", "Work", dll.) tersedia menggunakan chip navigasi di atas laci.

### 3. Coretan Gestur (Scribble Model - ReZ Style)
- Tulis pola coretan di area kosong layar utama:
  - Tarik coretan **vertikal dari atas ke bawah** mendeteksi huruf **S** (meluncurkan kategori Softwares).
  - Tarik coretan **vertikal ke atas** mendeteksi huruf **I** (meluncurkan Internet/Browser).
  - Hambatan coretan dihilangkan seketika saat jari terangkat dari layar.

### 4. Terminal Command Line (Retro Console - Yantra Mode)
- Geser ke bawah (**Swipe Down**) pada halaman utama untuk meluncurkan mode Terminal unix murni hitam-ijo.
- Masukkan perintah teks berikut untuk bereksperimen:
  - `help` : Menampilkan informasi daftar perintah.
  - `list` : Menampilkan seluruh daftar paket aplikasi di sistem.
  - `theme neon` / `theme dark` / `theme light` : Mengubah warna aksen visual secara instan.
  - `launch [nama_app]` : Membuka aplikasi secepat kilat (contoh: `launch settings`).
  - `exit` : Kembali ke desktop mode standar.

### 5. Mode Miss Minimal & Strict Breathe Focus
- Cari opsi **Miss Minimal** di laci aplikasi atau aktifkan **Breathe Focus** di layar minimal.
- Tombol **ACTIVATE 25-MIN BREATH FOCUS** mengunci ponsel dari distraksi. Animasi lingkaran bernafas mengembang-mengempis secara kontemplatif membantu relaksasi mindfulness.

### 6. Decoy Fake Calculator & Private Space
- Di sisi kanan Dock bawah, terdapat icon **Kalkulator Hijau**.
- **Tapping Biasa**: Membuka emulator terminal untuk komputasi cepat.
- **Tapping Lama (Long Press)**: Membuka dialog sidik jari **Biometric Security Simulator**. Masukkan PIN cadangan `0000` untuk menyelinap masuk ke Vault/Private Space dan melihat daftar aplikasi yang tersembunyi.

### 7. Nova Labs Hidden Experimental Menu
- Di halaman pengaturan (**Settings**), lakukan **Long Press selama 5 detik pada judul "NOVA LABS (EXPERIMENTAL REVEAL)"** untuk membongkar menu pengembang rahasia.
- Konsol debug eksperimental akan langsung meluncur ke bawah menampilkan status GPU rendering, layout seed yang teracak, dan pipeline memory caching.

---

## 🧪 Cara Menjalankan Tes Lokal
Untuk memverifikasi fungsionalitas unit, database stream, dan konsistensi render visual, jalankan perintah pengujian JVM berikut:
- **Unit & Robolectric Tests**:
  `gradle :app:testDebugUnitTest`
- **Roborazzi Screenshot Visual Verification**:
  `gradle :app:verifyRoborazziDebug`

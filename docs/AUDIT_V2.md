# MOTO ODO 2.0 - Audit Baseline

Tanggal audit: 2026-11-26  
Branch: `redesign-v2`  
Baseline commit: `b77d051`

## Arsitektur saat ini

- Kotlin + Jetpack Compose + Material 3, satu modul Android `app`.
- Application ID `com.aistudio.motoodo.vxkrmp`; harus dipertahankan agar update APK memakai data lama.
- Data permanen/trip aktif disimpan di Preferences DataStore.
- Riwayat disimpan di Room `moto_odo_trips.db`, schema version 1.
- GPS menggunakan Fused Location Provider dalam foreground service dengan partial wake lock dan pemulihan sesi aktif.
- Peta memakai renderer native Compose/Canvas dan tile OpenStreetMap; tidak ada alasan awal untuk migrasi MapLibre.
- Widget lama hanya satu provider/layout dan merender bitmap secara manual.
- Backup JSON schema version 1 menyertakan odometer, pengaturan inti, dan perjalanan.

## Risiko data dan kompatibilitas

1. Database memakai `fallbackToDestructiveMigration()`. Ini harus dihapus sebelum schema dinaikkan.
2. `RouteJsonCodec.encodeRoutePoints` mengurangi rute menjadi maksimal 350 titik sebelum disimpan. Versi 2 harus mempertahankan seluruh titik baru dan melakukan simplifikasi hanya saat rendering.
3. Kecepatan minimum bergerak tidak disimpan per perjalanan.
4. Exploration, milestone, maintenance, fuel config, dan riwayat maintenance belum memiliki penyimpanan permanen.
5. Backup v1 tidak memiliki field v2. Import v2 harus tetap menerima v1 tanpa menghapus data yang tidak disediakan.

## Baseline performa

- Renderer peta berukuran besar dan memiliki jalur tile/vector terpisah.
- Geometri route masih dibangun dari JSON perjalanan di lapisan UI.
- Tidak tersedia benchmark terotomasi untuk 20k/50k/100k titik.
- Target fase optimasi: simplifikasi RDP berbasis zoom, cache geometry, viewport culling, segment break antar-trip, marker decluttering, dan pekerjaan berat di `Dispatchers.Default/IO`.

## Build pipeline

- JDK 21 tersedia.
- `gradle-wrapper.properties` menunjuk Gradle 9.3.1, tetapi `gradlew` dan `gradle-wrapper.jar` tidak ada di repository.
- GitHub Actions memakai Gradle global dan hanya memicu `main/master`; workflow perlu menguji `redesign-v2` dan menjalankan unit test sebelum APK.
- Build perangkat fisik, battery profiling, dan FPS profiling belum dilakukan dan tidak boleh diklaim.

## Keputusan teknis

- Pertahankan Compose, Room, DataStore, Fused Location Provider, dan renderer OSM native.
- Naikkan Room dengan migration eksplisit dan tanpa destructive fallback.
- Simpan raw route baru tanpa sampling; tambahkan cache/simplifikasi hanya untuk rendering.
- Pisahkan data exploration dari penghapusan riwayat melalui tabel permanen.
- Gunakan satu GPS foreground service sebagai sumber dashboard dan widget.
- Gunakan cached bitmap snapshot untuk widget 4x2, bukan map engine hidup.

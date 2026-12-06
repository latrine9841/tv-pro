# TV PRO — Proje Devir ve Bağlam Dosyası / Project Handoff (`v2.6.8`)

> **Yeni Sohbet Talimatı / New Chat Instruction:** Herhangi bir değişiklik yapmadan önce bu dosyayı oku. Aşağıdaki tüm bilgiler `v2.6.8` (`versionCode = 38`) itibarıyla doğrulanmış proje durumudur.

---

## 🇹🇷 TÜRKÇE ÖZET (Kullanıcı & Ajan İçin)

### 1. Kimlik, Kurallar ve Derleme
- **Uygulama Adı:** `TV PRO` (`applicationId = "com.tvhelper.app"`)
- **Geliştirici:** `Efe` (uygulama içinde veya kodda hiçbir yapay zeka adı/referansı geçmez)
- **Dil:** Kullanıcıya her zaman **Türkçe** yanıt ver.
- **Kalıcı İmza Keystore:** `/Users/efe/Documents/projects/tvHelper/keystore/tvpro-release.jks` (`CN=Efe, OU=TV PRO, O=TV PRO, C=TR`). OTA güncellemelerinde ayarların ve YouTube çerezlerinin korunması için iki sürüm de bu keystore ile imzalanmalıdır.
- **Sürümler (Flavors):**
  - `tv` (`BuildConfig.IS_MOBILE = false`) → [TV-PRO.apk](file:///Users/efe/Documents/projects/tvHelper/TV-PRO.apk)
  - `mobile` (`BuildConfig.IS_MOBILE = true`) → [TV-PRO-Mobil.apk](file:///Users/efe/Documents/projects/tvHelper/TV-PRO-Mobil.apk)
- **Derleme Komutu:**
  ```bash
  JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home ./gradlew assembleTvRelease assembleMobileRelease
  cp app/build/outputs/apk/tv/release/app-tv-release.apk TV-PRO.apk
  cp app/build/outputs/apk/mobile/release/app-mobile-release.apk TV-PRO-Mobil.apk
  ```
- **GitHub & OTA:**
  - Repo: `latrine9841/tv-pro` (`gh` CLI: `/opt/homebrew/bin/gh`, hesap: `latrine9841`).
  - OTA dosyası: `main` dalındaki [update.json](file:///Users/efe/Documents/projects/tvHelper/update.json).
  - Mobil kısa indirme linki: `https://is.gd/Ned4qD` → `https://github.com/latrine9841/tv-pro/releases/latest/download/TV-PRO-Mobil.apk`.
- **TV vs Mobil Kuralı:** Mobil için yapılan arayüz/yönlendirme değişiklikleri **asla** TV sürümünü bozmamalıdır; tüm mobil-özel davranışlar `BuildConfig.IS_MOBILE` ile ayrılmalıdır.
- **ADB Kuralı:** Kullanıcı açıkça istemedikçe TV cihazlarına `adb` ile bağlanma.

### 2. Mevcut Kararlı Sürüm & Geri Dönüş (Backup)
- **Sürüm:** `2.6.8` (`versionCode = 38`), `main` dalında commit `e116e84`.
- **Kalıcı Yedek Dalı (Rollback Branch):** `backup/v2.6.7-stable` (GitHub `origin` üzerinde `7cc7a5d` noktasında saklı).
- **GitHub Release:** https://github.com/latrine9841/tv-pro/releases/tag/v2.6.8 (`TV-PRO.apk` ve `TV-PRO-Mobil.apk`).
- **Geri Dönüş Yöntemi:** İleride yeni bir özellik sistemi bozarsa `backup/v2.6.7-stable` dalına geçip sadece `versionCode` değerini +1 artırarak derleyip OTA yayınlamak yeterlidir; böylece TV'deki hiçbir ayar/kanal silinmez.

### 3. Mimari ve Önemli Kararlar
- **Canlı HLS Oynatma (`StreamResolver.kt`, `DualEnginePlayer.kt`):**
  - `SimpleCache` kaldırılmıştır (canlı `.m3u8` listelerini önbelleğe alıp döngüye/loop'a soktuğu için). Doğrudan `OkHttpDataSource.Factory(sharedClient)` + `ConnectionPool(12, 5, MINUTES)` + CDN `Referer` başlıkları kullanılır.
  - `DefaultLoadControl(6_000, 24_000, 1_200, 2_500)`, `HlsMediaSource.Factory` (`setAllowChunklessPreparation(true)`, `DefaultLoadErrorHandlingPolicy(4)`), 8 saniyelik takılma koruyucusu (otomatik yedek geçişi) ve yedek kaynak ön-ısıtma (`sourceIndex + 1`) aktiftir.
- **Hibrit Web & YouTube Oynatma (`Models.kt`, `DualEnginePlayer.kt`):**
  - `StreamType`: `HLS`, `YOUTUBE_LIVE`, `WEB_PAGE`.
  - **Resmi Web TV (`StreamType.WEB_PAGE` → `OfficialWebChannelPlayer`):** CNN Türk (`https://www.cnnturk.com/canli-yayin`) gibi `live.duhnet.tv` akışı doğrudan ExoPlayer'a `403` veren kanallar için kullanılır. `shouldInterceptRequest` ile reklam/takipçi script'lerini engeller, otomatik oynatır ve `WebChromeClient.onShowCustomView` tam ekran destekler.
  - **YouTube Canlı (`StreamType.YOUTUBE_LIVE` → `OfficialYouTubeIframePlayer`):** `https://m.youtube.com/watch?v=$videoId` açar (`youtube.com/tv` profil seçme ekranı ve `/embed/` `152-4` hatası olmaz). `WebChromeClient.onShowCustomView` + `TvProYtBridge.tapAt` gerçek `MotionEvent` dokunuşu ile ses açma ve tam ekran yapar.
  - **YouTube Girişi (`YouTubeLoginDialog.kt`, `WebAdminServer.kt`, `index.html`):** Varsayılan olarak **Klasik Google Girişi** (`accounts.google.com`) açılır; böylece `CookieManager` gerçek web çerezlerini (`SID`, `SAPISID`, `__Secure-3PSID`) alır ve Premium reklamsız çalışır. Telefon Web Panelinden (`:8080`, `/api/remote` `"text"`) TV'deki giriş kutusuna klavyeyle yazı gönderilebilir (`RemoteTextBus`).
- **TV ve Mobil Arayüz (`DashboardScreen.kt`, `SettingsScreen.kt`, `PlayerScreen.kt`, `MainActivity.kt`):**
  - Ana Ekran sağ üst bar: `"Uygulama Ayarları"` (`Tune` ikonu) → TV PRO ayarları; saat solunda canlı Wi-Fi/Ethernet durumu (`"Bağlı"` / `"Bağlı değil"`, basınca Ağ Ayarları); saat sağında `"Sistem"` çarkı → cihaz ayarları.
  - TV Ayarlar ekranı `BackHandler`, `KEYCODE_ESCAPE`, ilk odak `"Geri"` ve `Sol yön tuşu` (`left = backButtonFocus`) ile kolayca kapanır. `QuickControlsDialog` TV'de `Back` / `Escape` / `Sol yön` ile kapanır.
  - Mobilde (`BuildConfig.IS_MOBILE`): dikey uyumlu Ana Ekran ve Ayarlar, oynatıcıya girince otomatik yatay mod (`SENSOR_LANDSCAPE`), video üstü dokunma katmanı (4.5sn sonra gizlenen kontroller) ve kompakt alt bilgi çubuğu aktiftir.
- **Yayın Akışı Rehberi (`EpgManager.kt`, `EpgGuideScreen.kt`, `TvViewModel.kt`):**
  - XMLTV verisi `epg_cache.json` olarak diske önbelleklenir ve Türkçe karakter / `HD-FHD-SD` normalizasyonu ile kanallarla eşleşir.
  - TV'de 12 saatlik 2D zaman çizelgesi (sol sabit kanal sütunu, üst saat/şimdi çizgisi, yatay senkron program blokları); Mobilde dikey uyumlu kanal seçici ve saatlik program listesi sunar.
  - Yayındaki programa basınca doğrudan kanalı açar; gelecek programlarda detay penceresi ve uygulama içi `"Hatırlatıcı Kur"` (`dueReminder` uyarısı) çalışır. Ana Ekran ve Oynatıcıdan erişilir.

### 4. Kullanıcının Android TV 10 Kutusu (`KM1`, `192.168.1.109:5555`) Notları
*(Bu sohbette ADB ile zaten uygulandı — tekrar istenmedikçe dokunma)*:
- Stok launcher (`com.google.android.tvlauncher`) kullanıcı 0 için devre dışı; varsayılan `HOME` = `com.tvhelper.app/.MainActivity` (yedek: `me.efesser.flauncher`).
- MediaTek `wlan_mt76x8_sdio` Wi-Fi kopma düzeltmeleri: `wifi_country_code=TR`, `wifi_sleep_policy=2`, `stay_on_while_plugged_in=7`, `captive_portal_mode=0`, `wifi_power_save=0`, `wifi_watchdog_on=0`, `dumpsys deviceidle disable`.
- Performans: `force_gpu_rendering=1`, `cached_apps_freezer=enabled`, `cmd package compile -m speed -f com.tvhelper.app`, animasyon ölçekleri `0.5`.

---

## 🇬🇧 ENGLISH TECHNICAL SUMMARY (For AI Agent Reference)

- **Workspace:** `/Users/efe/Documents/projects/tvHelper` | **Release:** `v2.6.8` (`versionCode = 38`, commit `e116e84`, backup branch `backup/v2.6.7-stable`).
- **Core Files:**
  - [Models.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/model/Models.kt): `StreamType { HLS, YOUTUBE_LIVE, WEB_PAGE }`, `AppSettings`.
  - [DefaultChannels.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/data/DefaultChannels.kt) & [ChannelRepository.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/data/ChannelRepository.kt): `cnnturk` has `1080p HLS`, `Resmi Web TV` (`WEB_PAGE`), and `YouTube Yedek` (`YOUTUBE_LIVE`).
  - [StreamResolver.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/player/StreamResolver.kt): Direct `OkHttpDataSource.Factory(sharedClient)` (no `SimpleCache`), CDN `Referer` headers, primary + backup manifest pre-warming.
  - [DualEnginePlayer.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/player/DualEnginePlayer.kt): `HlsExoPlayerView` (`DefaultLoadControl(6_000, 24_000, 1_200, 2_500)` + 8s buffering watchdog), `OfficialWebChannelPlayer` (ad-blocking `shouldInterceptRequest` + `onShowCustomView` fullscreen), `OfficialYouTubeIframePlayer` (`m.youtube.com/watch` + `onShowCustomView` + `MotionEvent` `tapAt`).
  - [YouTubeLoginDialog.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/YouTubeLoginDialog.kt), [WebAdminServer.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/server/WebAdminServer.kt), [index.html](file:///Users/efe/Documents/projects/tvHelper/app/src/main/assets/webpanel/index.html): Classic Google Login + `RemoteTextBus` phone keyboard bridge (`/api/remote` `"text"`).
  - [EpgManager.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/data/EpgManager.kt), [EpgGuideScreen.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/EpgGuideScreen.kt): Disk-cached XMLTV (`epg_cache.json`), Turkish channel key normalization, TV 2D time-grid / Mobile portrait guide, and in-app `EpgReminder` alerts.
  - [DashboardScreen.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/DashboardScreen.kt), [SettingsScreen.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/SettingsScreen.kt), [PlayerScreen.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/PlayerScreen.kt), [MainActivity.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/MainActivity.kt): `SystemStatusCluster` (live Wi-Fi/Ethernet + clock + `Sistem` gear), `Uygulama Ayarları` (`Tune`), TV D-pad `BackHandler`/`focusProperties` fixes, and `BuildConfig.IS_MOBILE` portrait + auto-landscape player + touch overlay.

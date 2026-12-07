# TV PRO — Proje Devir ve Bağlam Dosyası / Project Handoff (`v2.7.14`)

> **Yeni Sohbet Talimatı / New Chat Instruction:** Herhangi bir değişiklik yapmadan önce bu dosyayı oku. Aşağıdaki tüm bilgiler `v2.7.14` (`versionCode = 54`) itibarıyla doğrulanmış proje durumudur.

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
- **Sürüm:** `2.7.14` (`versionCode = 54`), `main` dalında.
- **Kalıcı Yedek Dalı (Rollback Branch):** `backup/v2.6.7-stable` (GitHub `origin` üzerinde `7cc7a5d` noktasında saklı).
- **GitHub Release:** https://github.com/latrine9841/tv-pro/releases/tag/v2.7.14 (`TV-PRO.apk` ve `TV-PRO-Mobil.apk`).
- **Geri Dönüş Yöntemi:** İleride yeni bir özellik sistemi bozarsa `backup/v2.6.7-stable` dalına geçip sadece `versionCode` değerini +1 artırarak derleyip OTA yayınlamak yeterlidir; böylece TV'deki hiçbir ayar/kanal silinmez.

### 3. Mimari ve Önemli Kararlar
- **Canlı HLS Oynatma ve Performans (`StreamResolver.kt`, `DualEnginePlayer.kt`):**
  - `SimpleCache` kaldırılmıştır (canlı `.m3u8` listelerini önbelleğe alıp döngüye/loop'a soktuğu için — asla geri eklenmemelidir). Doğrudan `OkHttpDataSource.Factory(sharedClient)` + 5 dakikalık bellek içi DNS önbelleği (`cachedDns`) + `Dispatcher(64, 12)` + `ConnectionPool(16, 5, MINUTES)` + CDN `Referer` başlıkları kullanılır.
  - `DefaultLoadControl(5_000, 20_000, 550, 2_000)` + `setPrioritizeTimeOverSizeThresholds(true)` ile hızlı kanal açılışı (550ms tampon), `HlsMediaSource.Factory` (`setAllowChunklessPreparation(true)`, `DefaultLoadErrorHandlingPolicy(4)`), 8 saniyelik takılma koruyucusu (otomatik yedek geçişi) ve ölçülmemiş (Wi-Fi/Ethernet) ağlarda paralel komşu kanal soket ön-ısıtması (`prewarmChannelsParallel`, önceki iş iptali ile) aktiftir.
- **Hibrit Web & YouTube Oynatma (`Models.kt`, `DualEnginePlayer.kt`, `MainActivity.kt`):**
  - `StreamType`: `HLS`, `YOUTUBE_LIVE`, `WEB_PAGE`.
  - **Resmi Web TV (`StreamType.WEB_PAGE` → `OfficialWebChannelPlayer`):** CNN Türk (`https://www.cnnturk.com/canli-yayin`) gibi `live.duhnet.tv` akışı doğrudan ExoPlayer'a `403` veren kanallar için kullanılır. `shouldInterceptRequest` ile reklam/takipçi script'lerini engeller, otomatik oynatır ve `WebChromeClient.onShowCustomView` tam ekran destekler.
  - **YouTube Canlı (`StreamType.YOUTUBE_LIVE` → `OfficialYouTubeIframePlayer`):** `https://m.youtube.com/watch?v=$videoId` açar (`youtube.com/tv` profil seçme ekranı ve `/embed/` `152-4` hatası olmaz). `WebChromeClient.onShowCustomView` + `TvProYtBridge.tapAt` gerçek `MotionEvent` dokunuşu ile ses açma ve tam ekran yapar.
  - Sabit 1800ms/2200ms yapay yükleme gecikmeleri kaldırılmıştır (`onPageFinished`/`onEmbedReady` anında açar; 3500ms güvenlik zaman aşımı vardır). `MainActivity` açılışında `IdleHandler` ile `warmUpWebViewEngine` Chromium sağlayıcısı ve `CookieManager` boşta ısıtılır.
  - **YouTube Girişi (`YouTubeLoginDialog.kt`, `WebAdminServer.kt`, `index.html`):** Varsayılan olarak **Klasik Google Girişi** (`accounts.google.com`) açılır; böylece `CookieManager` gerçek web çerezlerini (`SID`, `SAPISID`, `__Secure-3PSID`) alır ve Premium reklamsız çalışır. Telefon Web Panelinden (`:8080`, `/api/remote` `"text"`) TV'deki giriş kutusuna klavyeyle yazı gönderilebilir (`RemoteTextBus`).
- **Açılış, Arayüz ve Akıcılık (`TvViewModel.kt`, `Models.kt`, `DashboardScreen.kt`, `SettingsScreen.kt`, `PlayerScreen.kt`, `MainActivity.kt`):**
  - `loadInitialData()` içinde kanal/ayar yüklemesi ve `startWebServer()` (`QrCodeGenerator` dahil) `Dispatchers.IO` üzerine alınmıştır; oynatıcı `PackageManager` uygulama taramasını beklemeden açılır.
  - `Models.kt` içindeki Compose UI veri sınıfları (`StreamSource`, `Channel`, `EpgProgram`, `ChannelEpgInfo`, `EpgReminder`, `AppSettings`, `InstalledAppInfo`) `@Immutable` ile işaretlenmiştir.
- **TV ve Mobil Arayüz (`DashboardScreen.kt`, `SettingsScreen.kt`, `PlayerScreen.kt`, `MainActivity.kt`):**
  - Ana Ekran sağ üst bar: `"Uygulama Ayarları"` (`Tune` ikonu) → TV PRO ayarları; saat solunda canlı Wi-Fi/Ethernet durumu (`"Bağlı"` / `"Bağlı değil"`, basınca Ağ Ayarları); saat sağında `"Sistem"` çarkı → cihaz ayarları.
  - Ana Ekran kanal listesi (`v2.7.0`): Kafa karıştıran ayrı `"Favori Kanallar"` satırı kaldırıldı. Yerine TV'de **5 sütunlu**, Mobilde **2 sütunlu** sıralı `"Tüm Kanallar"` ızgarası (`ChannelGridCard`) eklendi; kanallar `#1, #2, #3...` kanal sırasıyla gösterilir, favoriler altın yıldız rozetiyle işaretlenir ve her kartta canlı EPG yayın adı ile ilerleme çubuğu yer alır.
  - TV Ayarlar ekranı `BackHandler`, `KEYCODE_ESCAPE`, ilk odak `"Geri"` ve `Sol yön tuşu` (`left = backButtonFocus`) ile kolayca kapanır. `QuickControlsDialog` TV'de `Back` / `Escape` / `Sol yön` ile kapanır.
  - Mobilde (`BuildConfig.IS_MOBILE`): dikey uyumlu Ana Ekran ve Ayarlar, oynatıcıya girince otomatik yatay mod (`SENSOR_LANDSCAPE`), video üstü dokunma katmanı (4.5sn sonra gizlenen kontroller) ve kompakt alt bilgi çubuğu aktiftir.
- **Yayın Akışı Rehberi (`EpgManager.kt`, `EpgGuideScreen.kt`, `TvViewModel.kt`):**
  - XMLTV verisi `epg_cache.json` olarak diske önbelleklenir ve Türkçe karakter / `HD-FHD-SD` normalizasyonu (tekil `NORMALIZE_REGEX`) ile kanallarla eşleşir.
  - `parseXmlTvDate` sıfır-tahsisli (zero-allocation) ASCII + `OffsetDateTime`/`LocalDateTime` ayrıştırıcısı kullanır ve `StreamResolver.sharedClient` paylaşır.
  - TV'de 12 saatlik 2D zaman çizelgesi (sol sabit kanal sütunu, üst saat/şimdi çizgisi, yatay senkron program blokları); Mobilde dikey uyumlu kanal seçici ve saatlik program listesi sunar.
  - Yayındaki programa basınca doğrudan kanalı açar; gelecek programlarda detay penceresi ve uygulama içi `"Hatırlatıcı Kur"` (`dueReminder` uyarısı) çalışır. Ana Ekran ve Oynatıcıdan erişilir.

### 4. Kullanıcının Android TV 10 Kutusu (`KM1`, `192.168.1.109:5555`) Notları
*(Bu sohbette ADB ile zaten uygulandı — tekrar istenmedikçe dokunma)*:
- Stok launcher (`com.google.android.tvlauncher`) kullanıcı 0 için devre dışı; varsayılan `HOME` = `com.tvhelper.app/.MainActivity` (yedek: `me.efesser.flauncher`).
- MediaTek `wlan_mt76x8_sdio` Wi-Fi kopma düzeltmeleri: `wifi_country_code=TR`, `wifi_sleep_policy=2`, `stay_on_while_plugged_in=7`, `captive_portal_mode=0`, `wifi_power_save=0`, `wifi_watchdog_on=0`, `wifi_scan_always_enabled=0`, `ble_scan_always_enabled=0`, `wifi_wakeup_enabled=0`, `dumpsys deviceidle disable`.
- Bluetooth (`btmtksdio` SDIO çakışması nedeniyle) kapatıldı: `svc bluetooth disable` & `bluetooth_on=0` (sonrasında 52+ dk kesintisiz Wi-Fi doğrulandı).
- Reklamsız Private DNS (DNS-over-TLS): `private_dns_mode=hostname`, `private_dns_specifier=dns.adguard-dns.com`.
- Performans: `force_gpu_rendering=1`, `cached_apps_freezer=enabled`, `cmd package compile -m speed -f com.tvhelper.app`, animasyon ölçekleri `0.5`.

---

## 🇬🇧 ENGLISH TECHNICAL SUMMARY (For AI Agent Reference)

- **Workspace:** `/Users/efe/Documents/projects/tvHelper` | **Release:** `v2.7.0` (`versionCode = 40`, backup branch `backup/v2.6.7-stable`).
- **Core Files:**
  - [Models.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/model/Models.kt): `@Immutable` UI models, `StreamType { HLS, YOUTUBE_LIVE, WEB_PAGE }`, `AppSettings`.
  - [DefaultChannels.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/data/DefaultChannels.kt) & [ChannelRepository.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/data/ChannelRepository.kt): `cnnturk` has `1080p HLS`, `Resmi Web TV` (`WEB_PAGE`), and `YouTube Yedek` (`YOUTUBE_LIVE`).
  - [StreamResolver.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/player/StreamResolver.kt): Direct `OkHttpDataSource.Factory(sharedClient)` (NO `SimpleCache`), 5-min in-memory `cachedDns`, `Dispatcher(64, 12)`, `ConnectionPool(16, 5, MINUTES)`, CDN `Referer` headers, parallel `HEAD` socket pre-warming (`prewarmChannelsParallel`) gated by `isUnmeteredNetwork`.
  - [DualEnginePlayer.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/player/DualEnginePlayer.kt): `HlsExoPlayerView` (`DefaultLoadControl(5_000, 20_000, 550, 2_000)` + `setPrioritizeTimeOverSizeThresholds(true)` + 8s buffering watchdog), `OfficialWebChannelPlayer` (ad-blocking `shouldInterceptRequest` + `onShowCustomView` fullscreen), `OfficialYouTubeIframePlayer` (`m.youtube.com/watch` + `onShowCustomView` + `MotionEvent` `tapAt`), `warmUpWebViewEngine` idle Chromium warm-up, and 3500ms safety-only loading fallback.
  - [YouTubeLoginDialog.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/YouTubeLoginDialog.kt), [WebAdminServer.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/server/WebAdminServer.kt), [index.html](file:///Users/efe/Documents/projects/tvHelper/app/src/main/assets/webpanel/index.html): Classic Google Login + `RemoteTextBus` phone keyboard bridge (`/api/remote` `"text"`).
  - [EpgManager.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/data/EpgManager.kt), [EpgGuideScreen.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/EpgGuideScreen.kt): Disk-cached XMLTV (`epg_cache.json`), zero-allocation `parseXmlTvDate`, shared `StreamResolver.sharedClient`, Turkish channel key normalization, TV 2D time-grid / Mobile portrait guide, and in-app `EpgReminder` alerts.
  - [TvViewModel.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/TvViewModel.kt), [DashboardScreen.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/DashboardScreen.kt), [SettingsScreen.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/SettingsScreen.kt), [PlayerScreen.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/ui/PlayerScreen.kt), [MainActivity.kt](file:///Users/efe/Documents/projects/tvHelper/app/src/main/java/com/tvhelper/app/MainActivity.kt): Async `Dispatchers.IO` startup (`loadInitialData`, `startWebServer`), `prewarmJob` cancellation on zap, `IdleHandler` WebView warm-up, `SystemStatusCluster`, TV D-pad `BackHandler`/`focusProperties` fixes, sequential `"Tüm Kanallar"` grid (`ChannelGridCard` with 5 cols TV / 2 cols Mobile, gold star badge for favorites, live EPG title + progress bar, separate `"Favori Kanallar"` row removed), and `BuildConfig.IS_MOBILE` portrait + auto-landscape player + touch overlay.

# Pencere

Arkadaşlarından gelen son fotoğrafı ana ekranında gösteren basit bir Android uygulaması (Locket benzeri).

## Nasıl çalışır
- E-posta + şifre ile hesap açılır, herkes bir kullanıcı adı seçer.
- Arkadaşlar kullanıcı adıyla eklenir; karşı taraf kabul edince arkadaş olursunuz.
- Fotoğraf çekip seçtiğin arkadaşlara gönderirsin.
- Ana ekrandaki **Pencere widget'ı** gelen son fotoğrafı gösterir.
  - Uygulama açıkken anında, kapalıyken en geç ~15 dakikada bir yenilenir.

## Teknik
- Kotlin + Jetpack Compose, klasik AppWidget + WorkManager
- Firebase Auth + Firestore (ücretsiz Spark planı). Fotoğraflar 640px JPEG olarak doğrudan Firestore'a yazılır.
- Güvenlik kuralları: `firestore.rules` (Firebase konsoluna yapıştırılır)
- APK'yı GitHub Actions derler: depo kökündeki `.github/workflows/android.yml` (Actions sekmesinden elle çalıştırılır).

## Kurulum için gerekenler
1. Firebase projesi → Android uygulaması ekle (paket adı: `com.pencere.app`)
2. `google-services.json` dosyasını `app/` klasörüne koy
3. Authentication → E-posta/Şifre'yi aç
4. Firestore Database oluştur → Rules sekmesine `firestore.rules` içeriğini yapıştır → Yayınla

## Not
Release sürümleri geçici olarak debug anahtarıyla imzalanır. Play Store için ayrı bir imza anahtarı gerekir.

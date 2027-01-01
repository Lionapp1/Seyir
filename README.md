# Seyir

**Videonun yeni adresi.** Seyir; telefon, tablet ve masaüstü için tasarlanan, Türkçe ve açık kaynaklı video keşif deneyimidir.

## Özellikler
- Responsive arayüz: masaüstünde sol dock, telefonda alt navigasyon.
- Göz yormayan açık tema ve özgün Seyir marka ikonu.
- Piped API ile Türkiye trendleri, video arama ve video akış bilgisi.
- Birden fazla Piped API sunucusu arasında otomatik geçiş.
- Daha sonra izle listesi (cihaz üzerinde saklanır).
- PWA temeli ve Android APK üretimi için Capacitor.
- GitHub Actions ile otomatik web derlemesi ve Android debug APK artifact'i.

## Geliştirme
```bash
npm install
npm run dev
```
Tarayıcıda http://localhost:3000 adresini aç.

## Piped API
Uygulama varsayılan olarak birden fazla herkese açık Piped API sunucusunu dener. NEXT_PUBLIC_PIPED_API_BASE ortam değişkeniyle ilk sunucuyu değiştirebilirsin. Herkese açık örnek sunucular zaman zaman kapanabilir veya istek sınırı uygulayabilir; en güvenilir seçenek kendi Piped sunucunu çalıştırmaktır.

## Android APK
GitHub Actions > Seyir Android APK iş akışı, Capacitor Android projesini üretir ve app-debug.apk dosyasını artifact olarak yükler. İlk çıktı imzasız debug APK'dır ve cihazda test amaçlı kurulabilir. Google Play veya genel dağıtım için ayrıca güvenli release keystore yapılandırılmalıdır.

## Teknoloji
Next.js · React · TypeScript · CSS · Lucide · Capacitor · Piped API

## Lisans
MIT. Piped ve YouTube kendi lisans ve kullanım koşullarına tabidir. Seyir, YouTube'un resmi uygulaması değildir.

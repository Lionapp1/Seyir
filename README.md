# Seyir

**Videonun yeni adresi.** Seyir, YouTube içeriklerini daha sade, Türkçe ve gizlilik odaklı bir deneyimle keşfetmek için geliştirilen açık kaynaklı bir video uygulamasıdır.

## Ürün hedefi
- Öncelikli açık tema; isteğe bağlı koyu tema ve cihaz tercihine uyum.
- Telefon, tablet ve masaüstünde uyumlu arayüz.
- Native Android oynatma ve arka plan ses oturumu.
- Kaynak sunucular arasında yedekli video akışı çözümleme.
- Kullanıcı verilerini varsayılan olarak cihazda tutma.

## Özellikler
- Türkiye trendleri, video arama, öneri terimleri ve kategori keşfi.
- Video ayrıntısı, kuyruk, otomatik sonraki video ve tam ekran.
- Daha sonra izle, beğeniler, abonelik listesi, geçmiş ve yerel oynatma listeleri.
- Arka plan ses oynatma ve Android medya bildirimi.
- Piped API aynaları; akış bulunamadığında desteklenen Invidious aynalarına geçiş.
- Açık/koyu tema, kompakt görünüm ve oynatma tercihleri.
- PWA temeli ve Capacitor tabanlı Android uygulaması.

## Teknoloji
Next.js 15 · React 19 · TypeScript · Lucide · Capacitor 7 · Android Media3 · Piped API

## Geliştirme
```bash
npm install
npm run dev
```
Varsayılan geliştirme adresi: http://localhost:3000

Derleme ve tür kontrolü:
```bash
npm run typecheck
npm run build
```

## Android APK
GitHub Actions içindeki **Seyir Android APK** iş akışı Capacitor Android projesini üretir, Media3 native oynatıcı bileşenlerini ekler, APK'yı imzalar ve artifact olarak yükler. Release dağıtımı için özel bir release keystore kullanılmalıdır; CI debug anahtarı yalnızca test kurulumları içindir.

## API ve güvenilirlik
Seyir, üçüncü taraf Piped ve Invidious sunucularına bağlıdır. Bu sunucuların kullanılabilirliği, bölgesel erişimi ve YouTube tarafındaki protokol değişiklikleri garanti edilemez. Bir sunucu kapandığında diğer aynalara geçiş denenir. En yüksek süreklilik için güvenilir, güncel bir kendi sunucunuzu yapılandırmanız önerilir. Video akışı başarısı canlı ağ ve kaynak sunucuya bağlıdır; hiçbir üçüncü taraf istemci her videonun her zaman oynatılacağını garanti edemez.

## Gizlilik
Arama ve video istekleri seçilen üçüncü taraf API sunucularına gönderilir. Yerel beğeniler, geçmiş ve listeler cihazın tarayıcı depolamasında tutulur. Sunucu gizlilik politikalarını okuyup tercih ettiğiniz örneği seçin.

## Marka ve hukuki not
Seyir bağımsız bir açık kaynak projesidir; YouTube veya Google tarafından desteklenmez. YouTube markaları ve içerikleri ilgili hak sahiplerine aittir. Üçüncü taraf API'lerin kullanım koşullarına uyun.

## Lisans
MIT. Üçüncü taraf servislerin ve kütüphanelerin kendi lisansları geçerlidir.

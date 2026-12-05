# Kilo Takip

Galaxy Watch -> Samsung Health -> Health Connect -> bu uygulama -> Room -> Glance widget

## Çalıştırma
1. Android Studio'da klasörü açın (Open). Gradle wrapper yoksa Studio önerdiği şekilde oluşturur/sync eder.
2. Sürümler eskiyebilir: Studio'nun "Update" önerilerini kabul edin.
3. Samsung telefonda çalıştırın. Önce Samsung Health > Ayarlar > Health Connect'ten
   Samsung Health'in Health Connect'e YAZMA izinlerini açın.
4. Uygulamada "Health Connect izni ver" > "Şimdi içe aktar".
5. Ana ekrana uzun basın > Widget'lar > Kilo Takip.
6. Pil ayarı: Uygulama pil kullanımını "Kısıtlanmamış" yapın.

## Günlük hedefler
Hedefler `data/Db.kt` içindeki `Goals` nesnesinde: 2500 kcal, 150 g protein, 4 L su.
Kalori, protein ve su verileri yalnızca Samsung Health / Health Connect üzerinden okunur.
Widget'lar: "Kilo Takip" (2x2, kilo) ve "Günlük hedefler" (4x2, kalori/protein/su).

## Kilo hedefleri ve ödüller
Uygulamadan istediğiniz kadar hedef kilo + ödül yazabilirsiniz. Kilonuz hedefe eşit/altına indiğinde
(Samsung Health/Health Connect'ten veri geldiğinde veya manuel girişte) hedef "kazanıldı" olur ve bildirim gelir.
Kilo widget'ı sıradaki (en yüksek) tamamlanmamış hedefi ve ödülünü gösterir.
Veritabanı sürümü 3: 2'den 3'e geçişte mevcut veri korunur.

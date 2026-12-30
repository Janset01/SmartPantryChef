# Smart Pantry & Chef · Menü defteri

**Kaldığımız yer** — Buzdolabım içindeki Stoklar ve Bugün ne pişirsem? ilk sürüm için tamamlandı. Ürün Ekle'de fişten toplu giriş var. Kamera kontrolleri fiziksel cihazda yapılacak. Sırada Haftalık Plan var.

| Alt menü | Şu an ne işe yarıyor? | Durum |
| --- | --- | --- |
| [Ana Sayfa](#ana) | Tariflere ve sık kullanılan işlemlere hızlı erişim | Kullanımda |
| [Keşfet](#kesfet) | Tarif arama, karşılaştırma ve kaydetme | Kullanımda |
| [Tarif Ekle](#ekle) | Kendi tarifini veya menünü hazırlama | Kullanımda |
| [Buzdolabım](#dolap) | Stok, yemek önerileri, haftalık plan ve alışveriş | İki bölüm tamamlandı |
| [Profil](#profil) | Tariflerini, menülerini ve seçimlerini bulma | Kullanımda |

**Tamamlandı** ilk sürüm için üzerinde anlaştığımız kapsamın bittiğini gösterir. **Kullanımda** özellik mevcut, sayfanın tamamı için son değerlendirme açık demektir. **Sırada** henüz başlanmamış işi, **Devam ediyor** üzerinde çalıştığımız işi gösterir.

<a id="ana"></a>
## Ana Sayfa

- **Öne çıkan tarif** haftanın seçimini fotoğrafıyla gösterir. Kullanıcı tarifleri yana kaydırabilir, puanı görebilir ve tarifi kaydedebilir.
- **Arama ve kategoriler** tarif adı veya malzemeyle yemek bulmayı sağlar. Sonuçlar iki sütunlu fotoğraflı kartlarda görünür.
- **Kısayollar** Buzdolabım ve Tarif Ekle ekranlarına götürür.
- **Açılış hatırlatması** kullanılabilir stok varsa ilk açılışta ve en az 30 dakika sonra dönüşte evde kullanılan ürünleri sorar. Açık bir form veya tarif varsa ana sayfaya dönülmesini bekler. “Stokları güncelle” ürün listesine gider. “Şimdi değil” miktarları değiştirmez.

**Bekleyen değişiklik** — Yok.

<a id="kesfet"></a>
## Keşfet

- **Tarif listeleri** popüler, yeni, öne çıkan ve kaydedilen tariflere ulaşmayı sağlar. Arama, filtreler ve sıralama seçenekleriyle sonuçlar daraltılabilir.
- **Tarif kartları** fotoğrafı ve yıldız puanını gösterir. 🥣 boş kâse kaydetmeyi, 🍲 dolu kâse kaydı kaldırmayı sağlar. Bu seçim aynı tarifin diğer ekranlardaki kartlarında da kullanılır.
- **Tarif detayı** malzemeleri, ekipmanı, hazırlık adımlarını ve yorumları bir araya getirir. Kişi sayısı ve ölçüleri kayıtlı tariflerde porsiyon değişince miktarlar yeniden hesaplanır. Orijinal tarif korunur.

**Bekleyen değişiklik** — Yok.

<a id="ekle"></a>
## Tarif Ekle

- **Tarif oluştur** malzemeleri gruplamayı, miktar ve birim girmeyi, ekipman seçmeyi ve hazırlığı adımlara ayırmayı sağlar. Kapak ve hazırlık fotoğrafları ayrı tutulur.
- **Menü oluştur** birden fazla yemeği aynı menüde toplar. Tarif ve menü taslaklarına daha sonra devam edilebilir.
- **Stok kuralı** tarif oluşturmak, düzenlemek veya kaydetmek stokları değiştirmez. Kullanıcı yemeği hazırlayıp “Yemeği Yaptım” dedikten sonra miktarları kontrol ederek stok düşüşünü onaylar.

**Bekleyen değişiklik** — Yok.

<a id="dolap"></a>
## Buzdolabım

### Özet · Kullanımda

Özet, tarihi yaklaşan veya geçen ürünleri, hazır tarifleri, 1–2 malzemesi eksik tarifleri ve saklama alanlarını gösterir. İlgili karta dokunarak filtrelenmiş listeye gidilebilir.

### Stoklar · Tamamlandı

| Sayfa içindeki bölüm | Güncel davranış ve amacı |
| --- | --- |
| Saklama alanları | Buzdolabı, dondurucu, kiler ve baharatlık kendi kategorilerini öne çıkarır. Kullanıcı istediği ürünü istediği alana ekleyebilir. |
| Kategori kartları | İkişerli dizilir. Dolu kategoriler önce gelir. Tarih uyarısına dokununca ilgili ürünler açılır. Arama tüm saklama alanlarını kapsar. |
| Ürün kartı | Adı, toplam miktarı ve kalan süreyi gösterir. Dokununca farklı alışların tarihleri, son kullanma tarihleri ve miktarları açılır. “Yeni alış ekle” aynı ürünü yeniden aramayı önler. |
| Kullandım | Uygulama dışında tüketilen miktarı kaydeder. Önce tarihi en yakın kullanılabilir alıştan düşer. Desteklenen ürünlerde bardak ve kaşık ölçüleri ürüne göre çevrilir. |
| Çöpe attım | Tarihi geçmiş miktarı ayırır. Kullanıcı miktar ve birim seçebilir, isterse ürünü alışveriş listesine ekleyebilir. |

### Bugün ne pişirsem? · Tamamlandı

- **Konuşma balonu ve tencere** bugün veya önümüzdeki beş gün içinde tarihi dolacak ürünleri en yakından başlayarak sırayla gösterir. Sağdaki hareketli tencere, balon ve ilgili tarifler aynı kutudadır.
- **Ürün geçişi** sekiz saniyede bir yapılır. Aynı ürünün farklı alışları için en yakın tarih kullanılır. Kartlarla etkileşim bekleme süresini yeniler. Kullanıcı “Sonraki ürün” ile ürünü değiştirebilir veya oklarla aynı ürünün tariflerini gezebilir.
- **Stoktan ürün veya tarif ara** alanı boşken stok listesi açılmaz. Yazmaya başlayınca eşleşen kullanılabilir ürünler önerilir. Her seçimden sonra arama alanı yeni ürün için boşalır. Domates, yumurta ve sivri biber seçildiğinde yalnızca üçünü de içeren tarifler görünür. Başka malzemeler de gerekebilir. Seçimler tek tek veya topluca kaldırılabilir. Tarif adı, kategori, süre, puan ve sıralama filtreleri seçimlerle birlikte kullanılabilir.
- **Kategoriler ve filtreler** stok uyumunu ve eksikleri gösterir. “Hazır” için tüm miktarlar yeterlidir. “Az Eksik” için 1–2 malzeme eksiktir. Tarihi geçmiş ürünler yeterlilik hesabına girmez.
- **Porsiyon** tarif detayında seçilir. Öneriler tarifin kayıtlı miktarlarına göre hesaplanır. Örneğin dört kişilik tarifteki iki bardak un, iki kişi için bir bardağa iner. Onaylanırsa stoktan yaklaşık 100 g un düşer. Tariften geri dönünce kategori, arama, seçilen ürün ve filtreler korunur.
- **Boş stok** kullanıcıyı ürün eklemeye yönlendirir. Arama sonucu bulunamaması ile kategorinin boş olması ayrı mesajlarla anlatılır.

### Haftalık Plan · Sırada

**Şu an** — Günlere kahvaltı, öğle ve akşam yemekleri eklenebilir. Tarif, menü veya serbest yemek seçilebilir. Bir gün kopyalanabilir. Planlanan öğünlerden alışveriş ihtiyacı çıkarılabilir.

**Yapılacak inceleme** — İlk olarak mevcut ekranı birlikte değerlendireceğiz. Henüz tasarım değişikliği kararlaştırılmadı.

| Sayfa içindeki bölüm | Kontrol edilecek davranış | Amaç |
| --- | --- | --- |
| Gün ve öğün seçimi | Yemek ekleme, düzenleme ve gün kopyalama | Yemeğin doğru güne ve öğüne kaydedildiğini görmek |
| Porsiyon ve eksikler | Aynı ürünü kullanan iki öğünün toplam ihtiyacı | Eldeki miktarın iki kez yeterli sayılmadığını doğrulamak |
| Yaptım | Tarifli ve serbest yemeklerde tüketim onayı | Planlama sırasında veya ikinci kez stok düşülmesini önlemek |

### Alışveriş · Kullanımda

**Şu an** — Ürünler elle veya tarif ve plan eksiklerinden listeye eklenebilir. Alınan miktar, birim ve saklama alanı seçilerek ürün stoğa aktarılabilir.

**Bekleyen değişiklik** — Yok. Haftalık Plan incelenirken listeye gelen miktarlar da kontrol edilecek.

### Ortak Mutfak ve ürün tarama · Ayrıca doğrulanacak

- **Ortak Mutfak** paylaşım ve üyelik akışlarını içerir. Birden fazla hesap ve cihazla doğrulama ayrı tutulur. [Altyapı notları](ORTAK_MUTFAK_ALTYAPISI.md)
- **Ürün Ekle → Fiş Tara** kameradan veya galeriden fişin tamamını okur. Katalogla eşleşen gıdaları fiş satırı, miktar, kategori ve değiştirilebilir saklama alanıyla gösterir. Miktarı belirsiz satırlar seçili gelmez. Kullanıcı seçtiklerini onaylayınca alış tarihi olarak fiş tarihi kaydedilir. Tarih okunamadığında elle girilir. SKT ayrı ve isteğe bağlıdır.
- **Cihaz kontrolü** için gerçek fiş, barkod ve ambalajlarla kamera ve izin akışları fiziksel cihazda kontrol edilecek. Tarih bildirimlerinin teslimi de cihazda doğrulanacak.

<a id="profil"></a>
## Profil

**Şu an** — Kullanıcı kendi tariflerini ve örnek tarifleri ayırabilir. Özel menülerine, kaydettiklerine ve puanladığı tariflere ulaşabilir.

**Bekleyen değişiklik** — Yok.

## Karar bekleyen fikirler

**Buzdolabım → Stoklar → Toplu hızlı güncelleme** — Bir öğünde kullanılan birkaç ürünü tek seferde seçip miktarlarını birlikte onaylama fikri. Henüz yapılacaklara alınmadı.

## Defteri nasıl güncelliyoruz?

Yeni bir istek geldiğinde ilgili menüde **hangi bölümün**, **nasıl değişeceğini** ve **ne işe yarayacağını** yazıyoruz. Başladığımız işi “Devam ediyor” olarak işaretliyoruz. Bittiğinde o bölümün anlatımını yenileyip bekleyen maddeyi kaldırıyoruz. Vazgeçilen istekleri ve eski hata kayıtlarını burada biriktirmiyoruz.

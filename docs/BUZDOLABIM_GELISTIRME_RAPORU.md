# Buzdolabım geliştirme raporu

## Kapsam ve mevcut durum

Görsellerdeki 1–12 maddeler incelendi. Bu değişiklik yerel mutfak akışlarını geliştirir; bütün isteklerin tamamlandığı anlamına gelmez. Ortak mutfak için hesap, üyelik, sunucu veri modeli ve yetkilendirme bulunmuyor. SupabaseProvider.kt yalnızca paket bildirimi içeriyor. Sahte üye sayıları veya senkronizasyon gösterilmedi.

## Uygulananlar

- Özet / Stoklar / Haftalık Plan / Alışveriş sekmeleri; krem-turuncu kartlar; dört ürün ekleme kutusu. Ana alt navigasyon korundu.
- Gerçek stok sayıları, bugünün kayıtlı planı, alınacak ürün sayısı, yerel son işlem, tıklanabilir tarih uyarıları.
- Hemen yapılabilir ve 1–2 eksikle yapılabilir tarif sayıları ve ilgili filtreye geçiş. Geçmiş tarihli stoklar eşleştirmeye alınmıyor; aynı tarifte tekrar eden malzemeler aynı stoku iki kez kullanamıyor.
- Saklama konumu kategoriden bağımsız. Buzdolabı, dondurucu, kiler, baharatlık ve elle farklı konum girilebilir. Aynı gıda farklı konum ve tarihlerde ayrı partiler olarak korunur.
- Stoklarda konum / tarih / azalan filtresi; mevcut kategori, arama, düzenleme ve silme arayüzleri korundu. Düzenlemeden konum değiştirme ve azalan ürünleri alışverişe aktarma.
- Dört ürün ekleme yolu ortak doğrulama ve işlem kaydını kullanıyor. Fiş aynı OCR metni ve satır kimliği ile tekrar kaydedildiğinde çift stok oluşmuyor. OCR metni farklı okunursa bu koruma aynı fişi tanıyamayabilir.
- Satın alma tarihi, SKT/TETT türü ve saklama konumu ayrı alanlar. Fiş/barkod/elle eklemede bilinmeyen SKT zorunlu değil. Ambalaj akışında SKT/TETT seçilebilir, başka yüz tekrar taranabilir.
- Tarihi geçen stok otomatik silinmez. Bildirim ve stok kontrolü sürer; sıfır miktarlı ürün için bildirim üretilmez. Bilinmeyen tarihler için otomatik raf ömrü uydurulmaz.
- Haftalık planda porsiyon, öğün seçimi, ertesi güne taşıma, Planlandı / Yapıyorum / Yaptım. Planlamak ve Yapıyorum stok düşürmez. Yaptım onayında gerçek kullanılan miktarlar düzenlenir.
- Plan ve tarif detayı aynı tüketim işlemini kullanır. İşlem kimliği ve Room transaction sayesinde aynı onay tekrar işlendiğinde ikinci kez düşmez; yetersiz stokta kısmi güncelleme yapılmaz.
- Haftalık eksikler porsiyona göre, gram/kilogram ve litre/mililitre dönüşümleriyle hesaplanır. Aynı eksikleri tekrar listeye aktarmak miktarı sürekli artırmaz.
- Alışverişte manuel ekleme, kategoriye göre sıralama, uygun birimde miktar birleştirme, satın alındı işareti. Stoka aktarırken miktar/birim/konum/tarih kontrolü; aktarım ve listeden kaldırma tek transaction içinde.

## Veritabanı

Room 16 → 17 geçişi: ingredients tablosuna storageLocation, purchaseDate, dateType; yeni pantry_operations tablosu. Eski satırlar Buzdolabı konumunda, eski tarihleri SKT olarak korunur. Eksik migration durumunda veriyi silen fallback kaldırıldı. Haftalık planların mevcut SharedPreferences kaydı korunup cooking ve portions alanları geriye uyumlu eklendi. Eski plan kayıtları bir porsiyon kabul edilir; kullanıcı düzenleyebilir. Uygulama verileri veya yerel Android Studio ayarları silinmedi.

## Doğrulama

- Gradle assembleDebug, testDebugUnitTest, lintDebug.
- Birim testleri: 73 test; dönüşüm, yetersiz stok, tekrar eden gereksinimler, geçmiş tarih, bozuk tarih ve uyumsuz birim dahil.
- Pixel 7 / Android 15 emülatöründe PantryStorageTest (3) ve PantryDashboardTest (2): migration verisinin korunması, eşzamanlı aynı tüketimin tek uygulanması, alışveriş birleştirme/tekrarlı aktarım, dört giriş yöntemi ve sekmeler; tüketim onayında değiştirilen miktar; veritabanı kapatılıp açıldıktan sonra stok ve işlem kimliğinin korunması.
- Mevcut uygulamanın üzerine install -r ile yükleme ve MainActivity başlatma; özet ekranının görsel kontrolü. Veriler temizlenmedi.
- Lint raporunda eski API/Locale ve bağımlılık güncelliği uyarıları var; bu değişiklik bağımlılık yükseltmesi yapmıyor.

## Tamamlanmayan / ayrıca doğrulanması gerekenler

- Ortak mutfak oluşturma, davet/üyelik, uzak hesap ayrımı, çevrimdışı senkronizasyon ve çok cihazlı çakışma yönetimi: mevcut sunucu/hesap altyapısı yok. Uygulama bunu kullanıcıya açıkça belirtiyor. Diğer kullanıcıların yayımladığı tarifleri sunucudan getirme de aynı nedenle yok.
- OCR sonucundaki fiş tarihi, açık birimli miktar ve adet çarpanı ayrıştırılır; yalnız fiyat görülen satırlarda miktar uydurulmaz, kullanıcı tamamlar. Bilinen markalı gıda adları sadeleştirilir; ambalajda ürün başlığı aranır, besin tablosu ve gıda dışı metinler elenir. Bu kurallar gerçek market örnekleriyle ayrıca doğrulanmalıdır; belirsiz OCR bilgileri kullanıcı kontrolünde kalır.
- Oluşturulmuş menüler seçilen öğüne topluca eklenir. Tarif bağlantısı olmayan serbest yemeklerde otomatik eksik hesabı yapılamaz; Yaptım onayında kullanılan stoklar elle seçilip miktarları girilebilir.
- Öneri ekranında hedef porsiyon seçilebilir; boş bırakıldığında her tarifin kendi miktarı kullanılır. Tarif detayında gerçek tüketim miktarları ayrıca onaylanır.
- Samsung Galaxy A36 ADB listesinde görünmedi. Gerçek kamera, galeri izin reddi/yeniden izin, farklı barkodlar, gerçek fiş/ambalaj fotoğrafları ve zamanlanmış bildirim teslimi fiziksel cihazda ayrıca test edilmelidir.
- Veritabanı yeniden açılma testi yerel stok ve tekrar işlem korumasını doğrular. Çok cihazlı ortak mutfak ve ağ kesilip geri gelme senaryoları, sunucu altyapısı olmadığı için test edilmedi.

## Değişen dosyalar

- data: AppDatabase.kt, Ingredient.kt, IngredientDao.kt, ExpirationWorker.kt, RecipeMatch.kt, yeni PantryOperations.kt ve PantryScanParser.kt; IngredientCategoryClassifier.kt.
- ui: MainScreen.kt; PantryScreen.kt, yeni PantryDashboard.kt ve ConfirmConsumptionDialog.kt; PantryFormLogic.kt, PantryRecipeSuggestionsScreen.kt, WeeklyMealPlannerScreen.kt, ShoppingListScreen.kt, RecipeDetailScreen.kt, ReceiptBarcodeScreen.kt, PackageDateScannerScreen.kt; pantry/EditIngredientDialog.kt ve PantryInventoryTable.kt.
- Testler: PantryOperationsTest.kt, PantryScanParserTest.kt, PantryStorageTest.kt, PantryDashboardTest.kt.
- .gitignore: Kotlin derleme oturumu dosyaları hariç tutuldu.

Dal: fix/home-explore-search-filters. GitHub commit ve push doğrulaması teslim mesajında yer alır.

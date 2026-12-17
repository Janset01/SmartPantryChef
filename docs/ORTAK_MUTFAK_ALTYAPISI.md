# Ortak mutfak, hesap ve topluluk tarifleri

Bu güncelleme mevcut kişisel Room verilerini korur. Ortak mutfakların stok, plan ve alışveriş verileri Supabase'de ayrı tutulur; kişisel veriler kendiliğinden yüklenmez. Room 17 → 18 geçişi yalnızca tarif kaynağı ve yazar alanlarını ekler.

## Kullanım

- Profil → **Giriş yap / Üye ol**: e-posta ve şifreyle hesap açma/giriş, çıkış, e-posta doğrulama ve şifre yenileme.
- Buzdolabım → **Kişisel mutfak ⌄** → Ortak mutfak: mutfak oluşturma, davetle katılma, stok ekleme/düzenleme, ortak alışveriş, satın alınanı stoğa aktarma ve yemek planlama.
- **Yaptım**: kullanılan stok miktarlarını seçip onaylama. Plan ve stok tek sunucu işlemiyle güncellenir. Stok kullanılmadıysa ayrıca onay gerekir.
- **Üyeler**: mutfak sahibi yedi gün geçerli, tek kullanımlık davet oluşturur ve üyeleri çıkarabilir. Diğer üyeler kendileri ayrılabilir. Mutfak sahibi çıkarılamaz.
- Keşfet → **Topluluğun tarifleri**: yayımlanan tarifleri görme; yazar, malzemeler ve isteğe bağlı kapak fotoğrafıyla kişisel tariflere kaydetme. Kaydedilen malzemeler kişisel stok önerilerinde kullanılır.
- **Tarifimi paylaş**: kullanıcı tarifi ve kapak fotoğrafını onaylayarak yayımlar. Aynı yerel tarifi yeniden paylaşmak mevcut yayını günceller. Başka bir kullanıcının kaydedilmiş tarifini kendi adına yeniden yayımlama engellenir.
- **Yayımladıklarım → Kaldır**: yayından kaldırma. Önceden kaydedilen kişisel kopyalar korunur; fotoğraflar için önceden verilmiş imzalı bağlantılar en fazla beş dakika geçerlidir.

E-posta doğrulaması Supabase Auth tarafından yürütülür. E-postadaki bağlantı açılıp doğrulandıktan sonra uygulamadan giriş yapılabilir. Şifre kurtarmada bağlantıyı açmadan kopyalayıp uygulamadaki **E-postadaki kod veya bağlantı** alanına yapıştırmak da desteklenir. Böylece tarayıcı yönlendirmesine bağımlı olmadan yeni şifre belirlenebilir. Gerçek bir alıcının gelen kutusuna e-posta teslimi otomatik test kapsamına alınmamıştır.

## Eşitleme ve erişim

- Ortak ekran açık ve uygulama ön plandayken 10 saniyelik yenileme yapılır; ayrıca **Yenile** düğmesi vardır. Bu sürüm WebSocket tabanlı anlık bildirim kullanmaz.
- İnternet bağlantısı gerekir. Başarılı sunucu yanıtı gelmeden stok değişmiş gibi gösterilmez. Sonucu belirsiz mutasyonlar cihazın yedeklenmeyen özel alanında, hesap ve mutfak kimliğine göre saklanır.
- Bekleyen işlem özgün UUID ile yeniden denenir. Sunucu kayıtlı işlem kimliğini tekrar uygulamaz. **Bekleyenden vazgeç ve yenile**, önce sunucudaki durumu alır; daha önce gerçekleşmiş bir işlemi geri almaz.
- Mutfak satırı kilitlenir ve beklenen sürüm denetlenir. Eşzamanlı değişiklik, yetersiz stok veya ikinci bir tamamlama stokların üzerine yazamaz. Form açıkken otomatik yenileme durur; eski form sunucu sürüm kontrolünü atlayamaz.
- Üyelik kontrolü, davet kullanımı ve kullanıcı kimliği sunucuda doğrulanır. Tablolara doğrudan ortak mutfak yazma izni verilmez. RLS etkin; güvenlik tanımlayıcı fonksiyonları API'ye açılmayan `private` şemasındadır.
- Davetlerin yalnızca SHA-256 özeti saklanır. Davet tablosunun doğrudan erişimi kapalıdır. Daveti tüketmiş ve mutfaktan çıkarılmış bir üye aynı davetle yeniden katılamaz.
- Oturum belirteçleri Android Keystore AES-GCM anahtarıyla şifrelenir ve Android yedeklerine girmez. Parola saklanmaz. Hesap değişikliğinde eski isteğin yeni hesabın belirteciyle gönderilmesi engellenir.
- Kapak fotoğrafları özel `recipe-images` kovasında tutulur. Dosya sahibi veya yayımlanan tarifi okuyabilen üye kısa süreli imzalı URL alabilir. Cihaz dosya yolları yayımlanmaz. Fotoğraf en fazla 1600 piksel kenar hedefiyle JPEG'e dönüştürülür; yükleme sınırı 5 MiB'dir.
- Ortak mutfak belge boyutu 1 MiB, liste başına ekleme sınırı 1000 kalemdir. Bu model küçük ev mutfakları için tasarlanmıştır.

## Yapılandırma ve migration geçmişi

Bağlı proje: `SmartPantryChef` / `vbkdmwjsqesuzqkqkinq`.

`local.properties` içine `SUPABASE_URL` ve `SUPABASE_PUBLISHABLE_KEY` girilir; dosya Git'e alınmaz. Uygulama yalnızca publishable anahtar kullanır. Service-role/secret anahtar uygulamaya konulmaz. CI derlemesinde de bu iki değer güvenli derleme yapılandırması üzerinden sağlanmalıdır.

`supabase/migrations` mevcut üç sunucu migration'ını ve bu güncellemenin üç migration'ını içerir. Önceki migration'lar sunucudaki kayıttan alınmıştır. Yeni dosyaların sürümleri, uygulama aracı tarafından sunucuda kaydedilen sürümlerle eşleştirilmiştir. Mevcut projeye tekrar uygulanmamalıdır; yeni bir Supabase ortamında sırayla çalıştırılabilir.

Supabase Auth güvenlik denetiminin bildirdiği mevcut ayar: sızdırılmış parola koruması kapalı. Uygulama bu proje ayarını değiştirmez. [Supabase parola koruması ayarı](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection).

## Doğrulama

`supabase/tests/shared_kitchens.sql` üç geçici kullanıcıyla üyelik/RLS, davet, çıkarılma, idempotent tüketim, sürüm çakışması, yetersiz stok, alışveriş transferi ve yayımlanan/gizli tarif erişimini doğrular. Tüm veriler transaction sonunda geri alınır.

`CloudIntegrationTest` iki geçici hesapla gerçek Auth/REST/Storage servislerini ve Android istemcisini birlikte çalıştırır. Oturum şifreleme, mutfak paylaşımı, stok tüketimi, süreç kesintisinden sonra bekleyen işlemi tekrar deneme, tarif/fotoğraf yayımlama, yerel kopyalama ve erişimin kaldırılmasını kapsar.

`CloudAccountUiTest` giriş formu, ortak mutfak oluşturma, stok ekleme, planlama, kullanıcı miktarıyla pişirme ve çıkış akışını emülatörde çalıştırır. Geçici hesap fixture'ı `no_backup/cloud-test-accounts.json` içinde sağlanmadıysa canlı testler açıkça atlanır; fixture ve parolalar Git'e girmez. Diğer veritabanı ve ekran testleri fixture gerektirmez.

17 Aralık 2026 doğrulaması: `assembleDebug`, 73 birim testi, 8 cihaz veritabanı/ekran testi ve lint başarılı (0 hata, 78 uyarı). Gradle cihaz kurulumunda özel fixture bulunmadığında iki canlı test atlanır; APK'lar ve geçici fixture tekrar kurularak bu iki test AndroidJUnitRunner ile ayrıca çalıştırılmıştır. İkisi de başarılıdır; atlanmış testler başarılı sayılmamıştır. Canlı UI testi 250 g stoktan kullanıcının seçtiği 50 g tüketimi doğrular. SQL yetki ve transaction testleri de başarılıdır.

Canlı fixture yalnızca test cihazında, `run-as com.smartpantry.chef` ile oluşturulan `no_backup` dizinine güvenli standart girdi üzerinden aktarılır. Ardından `adb shell am instrument -w -r -e class com.smartpantry.chef.CloudIntegrationTest,com.smartpantry.chef.CloudAccountUiTest com.smartpantry.chef.test/androidx.test.runner.AndroidJUnitRunner` çalıştırılır. Test bitince fixture, geçici hesaplar ve bu hesaplara ait sunucu verileri temizlenir. Derleme/rapor çıktıları, deneme hesapları ve yerel Android Studio ayarları commit'e alınmaz.

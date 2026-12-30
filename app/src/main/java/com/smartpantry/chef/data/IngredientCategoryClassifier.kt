package com.smartpantry.chef.data

import java.util.Locale

private fun normalizeIngredientCategoryText(value: String): String =
    value.trim()
        .lowercase(Locale.forLanguageTag("tr-TR"))
        .replace("ı", "i")
        .replace("ş", "s")
        .replace("ğ", "g")
        .replace("ü", "u")
        .replace("ö", "o")
        .replace("ç", "c")
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

enum class PantryMainCategory(val title: String, val emoji: String, val order: Int) {
    VEGETABLES("Sebzeler", "🥬", 1),
    FRUITS("Meyveler", "🍎", 2),
    DAIRY_BREAKFAST("Süt Ürünleri", "🥛", 3),
    CHEESE("Peynirler", "🧀", 3),
    OLIVES("Zeytinler", "🫒", 3),
    RED_MEAT("Kırmızı Et", "🥩", 4),
    POULTRY("Beyaz Et", "🍗", 5),
    FISH_SEAFOOD("Deniz Ürünleri", "🐟", 6),
    DELI("Şarküteri", "🥓", 7),
    GRAINS_LEGUMES("Tahıllar", "🌾", 8),
    BAKERY_FLOUR("Ekmekler", "🥖", 9),
    CANNED_DRY("Konserveler", "🥫", 10),
    SPICES_SAUCES_OILS("Baharatlar", "🧂", 11),
    BEVERAGES("İçecekler", "🥤", 12),
    ICE_CREAM("Dondurmalar", "🍦", 13),
    GREENS("Yeşillikler", "🌿", 1),
    BREAKFAST("Kahvaltılıklar", "🍯", 3),
    EGGS("Yumurta", "🥚", 3),
    LEGUMES("Bakliyatlar", "🫘", 8),
    PASTA("Makarnalar", "🍝", 8),
    PASTRY("Hamur İşleri", "🥟", 9),
    FLOUR("Unlar", "🌾", 9),
    BAKING("Pişirme Malzemeleri", "🧁", 9),
    PICKLES("Turşular", "🥒", 10),
    SAUCES("Soslar", "🥫", 11),
    OILS("Yağlar", "🫗", 11),
    BASICS("Temel Malzemeler", "🧂", 11),
    DESSERTS("Tatlılar", "🍰", 14),
    DRIED_FRUIT("Kurutulmuş Meyveler", "🍇", 16),
    BOILED("Haşlanmış Bakliyatlar", "🫘", 18),
    PREP("Ev Hazırlıkları", "🫑", 18),
    BROTH("Et ve Sebze Suları", "🍲", 18),
    SNACKS_DESSERTS("Atıştırmalıklar", "🍫", 14),
    READY_MEALS("Hazır Yemekler", "🍱", 15),
    DRIED("Kurutulmuş Sebzeler", "🍆", 16),
    NUTS("Kuruyemişler", "🥜", 17),
    COOKED("Pişmiş Yemekler", "🍲", 18),
    OTHER("Diğer", "📦", 99);
}

data class PantryCategoryResult(val mainCategory: PantryMainCategory, val subCategory: String)

object IngredientCategoryClassifier {
    private data class Entry(val name: String, val mainCategory: PantryMainCategory, val subCategory: String)
    private val foods: List<Entry> by lazy {
        buildList {
            fun add(main: PantryMainCategory, sub: String, vararg names: String) {
                names.forEach { name -> add(Entry(name, main, sub)) }
            }
            add(PantryMainCategory.VEGETABLES, "Soğangiller", "sarımsak", "kuru soğan", "kırmızı soğan", "arpacık soğan", "taze soğan", "pırasa")
            add(PantryMainCategory.VEGETABLES, "Kök Sebze", "patates", "tatlı patates", "havuç", "pancar", "kırmızı turp", "beyaz turp", "kereviz kökü", "yer elması", "şalgam")
            add(PantryMainCategory.VEGETABLES, "Meyve Sebze", "domates", "çeri domates", "salatalık", "patlıcan", "kabak", "sakız kabak", "bamya", "dolmalık biber", "sivri biber", "kapya biber", "çarliston biber", "acı biber", "jalapeno")
            add(PantryMainCategory.GREENS, "Dondurulmuş", "dondurulmuş ıspanak")
            add(PantryMainCategory.GREENS, "Yapraklı", "marul", "kıvırcık", "göbek marul", "roka", "ıspanak", "pazı", "semizotu", "kara lahana", "maydanoz", "dereotu", "nane", "fesleğen", "tere", "kişniş")
            add(PantryMainCategory.VEGETABLES, "Lahana Grubu", "brokoli", "karnabahar", "beyaz lahana", "kırmızı lahana", "brüksel lahanası")
            add(PantryMainCategory.VEGETABLES, "Diğer Sebze", "enginar", "kuşkonmaz", "rezene", "taze fasulye", "bezelye", "mısır", "mısır koçanı", "mantar", "kestane mantarı", "istiridye mantarı")
            add(PantryMainCategory.FRUITS, "Çekirdekli", "elma", "yeşil elma", "kırmızı elma", "armut", "ayva")
            add(PantryMainCategory.FRUITS, "Narenciye", "portakal", "mandalina", "limon", "lime", "misket limonu", "greyfurt")
            add(PantryMainCategory.FRUITS, "Tropikal", "muz", "ananas", "mango", "kivi", "papaya", "hindistan cevizi", "avokado", "passion fruit", "çarkıfelek meyvesi")
            add(PantryMainCategory.FRUITS, "Yumuşak Meyve", "çilek", "ahududu", "böğürtlen", "yaban mersini", "frenk üzümü")
            add(PantryMainCategory.FRUITS, "Sert Çekirdekli", "şeftali", "nektarin", "kayısı", "erik", "kiraz", "vişne")
            add(PantryMainCategory.FRUITS, "Diğer Meyve", "üzüm", "nar", "incir", "kavun", "karpuz", "hurma", "trabzon hurması")
            add(PantryMainCategory.DAIRY_BREAKFAST, "Süt", "süt", "tam yağlı süt", "yarım yağlı süt", "laktozsuz süt", "keçi sütü", "manda sütü")
            add(PantryMainCategory.DAIRY_BREAKFAST, "Yoğurt & Fermente", "yoğurt", "süzme yoğurt", "ayran", "kefir")
            add(PantryMainCategory.CHEESE, "Peynir", "beyaz peynir", "kaşar peyniri", "tost peyniri", "lor peyniri", "labne", "krem peynir", "tulum peyniri", "ezine peyniri", "mozzarella", "parmesan", "cheddar", "hellim", "rokfor", "gouda")
            add(PantryMainCategory.EGGS, "Yumurta", "yumurta", "tavuk yumurtası", "bıldırcın yumurtası")
            add(PantryMainCategory.DAIRY_BREAKFAST, "Yağ & Krema", "tereyağı", "kaymak", "krema", "çırpma kreması")
            add(PantryMainCategory.DAIRY_BREAKFAST, "Bitkisel Alternatif", "badem sütü", "yulaf sütü", "soya sütü", "hindistan cevizi sütü")
            add(PantryMainCategory.OLIVES, "Zeytin", "zeytin", "siyah zeytin", "yeşil zeytin", "çizik zeytin", "sele zeytini", "kırma zeytin")
            add(PantryMainCategory.CHEESE, "Peynir", "peynir", "kaşar", "lor", "çökelek", "örgü peyniri", "dil peyniri", "çerkez peyniri", "eski kaşar", "mihaliç peyniri")
            add(PantryMainCategory.VEGETABLES, "Diğer Sebze", "taze bezelye", "taze bakla", "taze börülce", "biber", "yeşil biber", "kırmızı biber", "bal kabağı", "lahana", "kereviz", "turp", "soğan")
            add(PantryMainCategory.GREENS, "Yapraklı", "kuzu kulağı", "cibes", "reyhan", "taze nane", "taze kekik", "asma yaprağı", "deniz börülcesi")
            add(PantryMainCategory.VEGETABLES, "Dondurulmuş", "dondurulmuş taze fasulye", "dondurulmuş patates", "dondurulmuş bamya", "dondurulmuş enginar", "dondurulmuş biber", "dondurulmuş karnabahar")
            add(PantryMainCategory.FRUITS, "Dondurulmuş", "dondurulmuş vişne", "dondurulmuş muz", "dondurulmuş böğürtlen", "dondurulmuş ahududu")
            add(PantryMainCategory.FRUITS, "Diğer Meyve", "dut", "karadut", "muşmula", "yenidünya", "çağla", "hünnap", "kızılcık", "yeşil erik", "sarı erik")
            add(PantryMainCategory.RED_MEAT, "Kırmızı Et", "kıyma", "kuşbaşı", "biftek", "pirzola", "bonfile", "antrikot", "köfte", "dondurulmuş köfte", "dondurulmuş kıyma", "dondurulmuş dana eti")
            add(PantryMainCategory.POULTRY, "Tavuk", "dondurulmuş tavuk", "dondurulmuş tavuk göğsü")
            add(PantryMainCategory.FISH_SEAFOOD, "Balık", "dondurulmuş balık", "dondurulmuş somon")
            add(PantryMainCategory.DRIED, "Kuru Sebze", "kuru patlıcan", "kuru biber", "kuru dolmalık biber", "kuru kabak", "kuru bamya", "kuru domates", "kurutulmuş domates", "kurutulmuş mantar")
            add(PantryMainCategory.DRIED_FRUIT, "Kuru Meyve", "kuru dut", "kuru elma", "kuru vişne", "gün kurusu", "kuru armut")
            add(PantryMainCategory.CANNED_DRY, "Konserve", "konserve ton balığı", "konserve mantar", "konserve bamya", "konserve enginar", "bezelye konservesi", "mısır konservesi", "domates konservesi")
            add(PantryMainCategory.PICKLES, "Turşu", "salatalık turşusu", "biber turşusu", "pancar turşusu")
            add(PantryMainCategory.BOILED, "Haşlanmış Bakliyat", "haşlanmış nohut", "haşlanmış kuru fasulye", "haşlanmış mercimek", "haşlanmış barbunya")
            add(PantryMainCategory.PREP, "Ev Hazırlıkları", "yaprak sarma", "sarma", "biber dolması", "közlenmiş biber", "közlenmiş patlıcan")
            add(PantryMainCategory.BROTH, "Et ve Sebze Suları", "et suyu", "kemik suyu", "tavuk suyu", "sebze suyu")
            add(PantryMainCategory.COOKED, "Yemek", "pirinç pilavı", "bulgur pilavı", "mercimek çorbası", "tarhana çorbası", "menemen", "karnıyarık", "taze fasulye yemeği")
            add(PantryMainCategory.PASTA, "Makarna", "arpa şehriye", "tel şehriye", "şehriye", "yıldız şehriye")
            add(PantryMainCategory.BAKING, "Pişirme Malzemesi", "nişasta", "instant maya", "krem şanti")
            add(PantryMainCategory.SPICES_SAUCES_OILS, "Baharat", "isot", "toz biber", "toz zencefil", "biberiye", "kuru fesleğen", "defne yaprağı", "sarımsak tozu", "tane karabiber", "çörek otu", "köfte baharatı", "tavuk baharatı")
            add(PantryMainCategory.BREAKFAST, "Tatlandırıcı", "çilek reçeli", "vişne reçeli", "üzüm pekmezi")
            // KIRMIZI ET
            add(
                PantryMainCategory.RED_MEAT,
                "Dana",
                "et", "kırmızı et", "dana", "dana eti", "dana kıyma", "dana kuşbaşı",
                "dana bonfile", "dana antrikot", "dana biftek", "dana kontrfile",
                "dana rosto", "dana nuar", "dana döş", "dana incik", "dana kaburga",
                "dana ciğer", "dana yürek"
            )
            add(
                PantryMainCategory.RED_MEAT,
                "Kuzu & Koyun",
                "kuzu", "kuzu eti", "kuzu kıyma", "kuzu kuşbaşı", "kuzu pirzola",
                "kuzu incik", "kuzu but", "kuzu kol", "kuzu gerdan", "kuzu ciğer",
                "koyun eti", "koyun kıyma", "keçi eti"
            )

            // TAVUK & HİNDİ
            add(
                PantryMainCategory.POULTRY,
                "Tavuk",
                "tavuk", "tavuk eti", "tavuk göğsü", "tavuk göğüs", "tavuk fileto",
                "tavuk bonfile", "tavuk but", "tavuk kalça", "tavuk baget",
                "tavuk kanat", "bütün tavuk", "tavuk kıyma", "tavuk ciğer", "tavuk taşlık"
            )
            add(
                PantryMainCategory.POULTRY,
                "Hindi",
                "hindi", "hindi eti", "hindi göğsü", "hindi göğüs", "hindi fileto",
                "hindi but", "hindi kıyma"
            )
            add(
                PantryMainCategory.POULTRY,
                "Diğer Kümes",
                "ördek", "ördek eti", "kaz", "kaz eti", "bıldırcın", "bıldırcın eti"
            )

            // BALIK & DENİZ ÜRÜNLERİ
            add(PantryMainCategory.FISH_SEAFOOD, "Balık", "balık", "somon", "somon fileto", "levrek", "levrek fileto", "çipura", "çipura fileto", "hamsi", "sardalya", "uskumru", "palamut", "alabalık", "ton balığı", "ton balığı taze", "kalkan", "mezgit", "barbun", "barbunya balığı", "tekir", "lüfer", "istavrit", "kefal", "sazan", "yayın balığı", "dil balığı", "orfoz", "mercan")
            add(PantryMainCategory.FISH_SEAFOOD, "Deniz Ürünleri", "karides", "kalamar", "midye", "ahtapot", "yengeç", "ıstakoz", "deniz tarağı", "kerevit")

            // ŞARKÜTERİ
            add(
                PantryMainCategory.DELI,
                "Şarküteri",
                "sucuk", "sosis", "salam", "pastırma", "jambon",
                "füme et", "hindi füme", "tavuk füme", "roast beef", "kavurma"
            )
            add(PantryMainCategory.GRAINS_LEGUMES, "Pirinç", "pirinç", "baldo pirinç", "osmancık pirinç", "basmati pirinç", "jasmin pirinç", "esmer pirinç")
            add(PantryMainCategory.GRAINS_LEGUMES, "Tahıl", "bulgur", "ince bulgur", "pilavlık bulgur", "buğday", "aşurelik buğday", "arpa", "yulaf", "yulaf ezmesi", "kinoa", "karabuğday", "kuskus", "irmik")
            add(PantryMainCategory.LEGUMES, "Bakliyat", "kırmızı mercimek", "yeşil mercimek", "sarı mercimek", "mercimek", "nohut", "kuru fasulye", "barbunya", "börülce", "maş fasulyesi", "soya fasulyesi", "kuru bezelye")
            add(PantryMainCategory.PASTA, "Makarna", "makarna", "spagetti", "penne", "fusilli", "fiyonk makarna", "erişte", "lazanya")
            add(PantryMainCategory.BAKERY_FLOUR, "Ekmek", "ekmek", "lavaş", "tortilla", "pide", "bazlama", "beyaz ekmek", "tam buğday ekmeği", "çavdar ekmeği", "ekşi mayalı ekmek", "köy ekmeği", "baget ekmek", "tost ekmeği")
            add(PantryMainCategory.PASTRY, "Hamur Ürünü", "yufka", "simit", "poğaça", "kruvasan")
            add(PantryMainCategory.FLOUR, "Un", "un", "buğday unu", "tam buğday unu", "çavdar unu", "mısır unu", "pirinç unu", "badem unu", "yulaf unu", "glutensiz un")
            add(PantryMainCategory.BAKING, "Pişirme Malzemesi", "galeta unu", "mısır nişastası", "buğday nişastası", "kabartma tozu", "karbonat", "kuru maya", "yaş maya", "vanilin", "vanilya")
            add(PantryMainCategory.CANNED_DRY, "Konserve", "konserve domates", "domates püresi", "konserve mısır", "konserve bezelye", "konserve nohut", "konserve fasulye", "konserve barbunya", "ton balığı konservesi")
            add(PantryMainCategory.SAUCES, "Salça", "domates salçası", "biber salçası")
            add(PantryMainCategory.PICKLES, "Turşu", "kornişon turşu", "karışık turşu", "lahana turşusu")
            add(PantryMainCategory.NUTS, "Kuruyemiş", "badem", "fındık", "ceviz", "antep fıstığı", "kaju", "yer fıstığı", "pekan cevizi")
            add(PantryMainCategory.NUTS, "Kuruyemiş", "ay çekirdeği", "kabak çekirdeği")
            add(PantryMainCategory.SPICES_SAUCES_OILS, "Baharat", "susam")
            add(PantryMainCategory.DRIED_FRUIT, "Kuru Meyve", "kuru üzüm", "kuru kayısı", "kuru incir", "kuru erik", "kuru hurma")
            add(PantryMainCategory.SPICES_SAUCES_OILS, "Baharat", "karabiber", "kırmızı toz biber", "pul biber", "kimyon", "kekik", "kuru nane", "zerdeçal", "köri", "tarçın", "zencefil toz", "muskat", "sumak", "yenibahar", "karanfil", "safran")
            add(PantryMainCategory.BASICS, "Tuz & Şeker", "tuz", "deniz tuzu", "kaya tuzu", "toz şeker", "esmer şeker", "pudra şekeri")
            add(PantryMainCategory.OILS, "Yağ", "zeytinyağı", "ayçiçek yağı", "mısırözü yağı", "kanola yağı", "susam yağı", "hindistan cevizi yağı")
            add(PantryMainCategory.SAUCES, "Sirke", "üzüm sirkesi", "elma sirkesi", "balsamik sirke", "pirinç sirkesi")
            add(PantryMainCategory.SAUCES, "Sos", "ketçap", "mayonez", "hardal", "soya sosu", "acı sos", "barbekü sos", "pesto", "nar ekşisi", "worcestershire sos", "teriyaki sos")
            add(PantryMainCategory.BREAKFAST, "Tatlandırıcı", "bal", "pekmez", "akçaağaç şurubu", "agave şurubu")
            add(PantryMainCategory.BEVERAGES, "Soğuk", "su", "maden suyu", "soda", "kola", "gazoz", "limonata", "portakal suyu", "elma suyu", "vişne suyu", "şeftali suyu", "soğuk çay", "enerji içeceği", "sporcu içeceği", "kombucha", "cold brew", "soğuk kahve", "iced latte")
            add(PantryMainCategory.BEVERAGES, "Sıcak", "siyah çay", "yeşil çay", "beyaz çay", "türk kahvesi", "filtre kahve", "espresso kahvesi", "çekirdek kahve", "kakao", "salep", "sıcak çikolata")
            add(PantryMainCategory.BEVERAGES, "Bitki Çayı", "ıhlamur", "papatya çayı", "adaçayı", "rezene çayı", "kuşburnu çayı", "nane limon", "hibiskus çayı")
            add(PantryMainCategory.BEVERAGES, "Hazırlık", "kahve kreması", "kahve şurubu", "vanilya şurubu", "karamel şurubu", "çikolata şurubu", "tonik", "konsantre meyve şurubu")
            add(PantryMainCategory.VEGETABLES, "Dondurulmuş", "dondurulmuş bezelye", "dondurulmuş mısır", "dondurulmuş brokoli", "dondurulmuş sebze karışımı")
            add(PantryMainCategory.FRUITS, "Dondurulmuş", "dondurulmuş çilek", "dondurulmuş yaban mersini", "dondurulmuş orman meyvesi", "dondurulmuş mango")
            add(PantryMainCategory.READY_MEALS, "Hazır Yemek", "pizza", "nugget", "dondurulmuş pizza")
            add(PantryMainCategory.PASTRY, "Hamur Ürünü", "mantı", "börek", "dondurulmuş mantı", "dondurulmuş börek")
            add(PantryMainCategory.ICE_CREAM, "Dondurma", "dondurma", "sorbe")
            add(PantryMainCategory.SNACKS_DESSERTS, "Çikolata", "sütlü çikolata", "bitter çikolata", "beyaz çikolata", "damla çikolata")
            add(PantryMainCategory.SNACKS_DESSERTS, "Bisküvi & Kraker", "bisküvi", "yulaflı bisküvi", "kraker", "galeta", "gofret")
            add(PantryMainCategory.SNACKS_DESSERTS, "Cips", "patates cipsi", "mısır cipsi")
            add(PantryMainCategory.SNACKS_DESSERTS, "Şekerleme", "şeker", "jelibon", "lokum", "marshmallow")
            add(PantryMainCategory.BREAKFAST, "Kahvaltılık", "reçel", "fıstık ezmesi", "fındık kreması", "tahin")
            add(PantryMainCategory.DESSERTS, "Tatlı", "sütlaç", "muhallebi", "baklava", "helva", "puding", "jöle")
            add(PantryMainCategory.READY_MEALS, "Hazır Yemek", "hazır çorba", "hazır makarna", "hazır noodle", "hazır pilav", "hazır sandviç", "hazır salata")
            add(PantryMainCategory.READY_MEALS, "Soslu / Marine", "marine tavuk", "marine et", "hazır köfte")
            add(PantryMainCategory.BREAKFAST, "Kahvaltılık", "granola", "müsli")
            add(PantryMainCategory.SNACKS_DESSERTS, "Bar", "protein bar")
            add(PantryMainCategory.READY_MEALS, "Özel", "bebek maması")
        }
    }

    private val categoryMap by lazy { foods.associateBy { normalizeIngredientCategoryText(it.name) } }

    internal fun duplicateFoods() = foods.groupingBy { normalizeIngredientCategoryText(it.name) }
        .eachCount().filterValues { it > 1 }.keys

    fun searchFoods(query: String, category: PantryMainCategory? = null): List<String> {
        val term = normalizeIngredientCategoryText(query)
        return categoryMap.asSequence()
            .filter { (key, food) -> (category == null || food.mainCategory == category) && key.contains(term) }
            .sortedWith(compareBy({ it.key != term }, { !it.key.startsWith(term) }, { it.key }))
            .map { it.value.name }
            .toList()
    }

    // Scanners require positive food evidence, not the fuzzy category fallback.
    // Exact food phrases inside a branded receipt line are accepted; unknown
    // products must be explicitly reviewed rather than guessed.
    fun catalogName(printedName: String): String? =
        knownFoodName(printedName)?.let { categoryMap[normalizeIngredientCategoryText(it)]?.name }

    fun knownFoodName(printedName: String): String? {
        val normalized = " " + normalizeIngredientCategoryText(printedName) + " "
        val known = categoryMap.keys.filter { it.isNotBlank() && normalized.contains(" $it ") }.maxByOrNull { it.length } ?: return null
        val tokens = printedName.split(Regex("\\s+"))
        for (size in 1..tokens.size) {
            tokens.windowed(size).forEach { words ->
                val original = words.joinToString(" ")
                if (normalizeIngredientCategoryText(original) == known) return original
            }
        }
        return known
    }

    fun containsKnownFoodName(printedName: String): Boolean {
        val normalized = normalizeIngredientCategoryText(printedName)
        if (normalized.isEmpty()) return false
        val words = " $normalized "
        return categoryMap.keys.any { foodName ->
            foodName.isNotBlank() && words.contains(" $foodName ")
        }
    }

    fun classify(ingredientName: String): PantryCategoryResult {
        val normalized = normalizeIngredientCategoryText(ingredientName)

        if (normalized.isBlank()) {
            return PantryCategoryResult(
                PantryMainCategory.OTHER,
                "Diğer"
            )
        }

        // 1) Önce tam eşleşme
        categoryMap[normalized]?.let { entry ->
            return PantryCategoryResult(
                entry.mainCategory,
                entry.subCategory
            )
        }

        // 2) Sonra güvenli yazım hatası toleransı
        val fuzzyEntry = findBestFuzzyMatch(normalized)

        return if (fuzzyEntry != null) {
            PantryCategoryResult(
                fuzzyEntry.mainCategory,
                fuzzyEntry.subCategory
            )
        } else {
            PantryCategoryResult(
                PantryMainCategory.OTHER,
                "Diğer"
            )
        }
    }

    private fun findBestFuzzyMatch(
        normalizedInput: String
    ): Entry? {

        // Çok kısa kelimelerde yanlış eşleşme riski yüksek.
        if (normalizedInput.length < 4) {
            return null
        }

        val allowedDistance =
            when (normalizedInput.length) {
                in 4..5 -> 1
                in 6..8 -> 2
                in 9..13 -> 3
                else -> 4
            }

        var bestEntry: Entry? = null
        var bestDistance = Int.MAX_VALUE
        var bestSimilarity = 0.0
        var ambiguous = false

        categoryMap.forEach { (candidateName, entry) ->

            // Çok farklı uzunluktaki kelimeleri karşılaştırma.
            if (
                kotlin.math.abs(
                    candidateName.length -
                            normalizedInput.length
                ) > allowedDistance
            ) {
                return@forEach
            }

            val distance =
                damerauLevenshteinDistance(
                    normalizedInput,
                    candidateName
                )

            if (distance > allowedDistance) {
                return@forEach
            }

            val maxLength =
                maxOf(
                    normalizedInput.length,
                    candidateName.length
                )
                    .coerceAtLeast(1)

            val similarity =
                1.0 -
                        (
                                distance.toDouble() /
                                        maxLength.toDouble()
                                )

            // Rastgele metinlerin yanlış kategoriye düşmesini engeller.
            val minimumSimilarity =
                when {
                    normalizedInput.length <= 5 ->
                        0.80
                    normalizedInput.length <= 8 ->
                        0.75
                    else ->
                        0.72
                }

            if (similarity < minimumSimilarity) {
                return@forEach
            }

            when {
                distance < bestDistance -> {
                    bestDistance =
                        distance
                    bestSimilarity =
                        similarity
                    bestEntry =
                        entry
                    ambiguous =
                        false
                }

                distance == bestDistance &&
                        similarity >
                        bestSimilarity -> {
                    bestSimilarity =
                        similarity
                    bestEntry =
                        entry
                    ambiguous =
                        false
                }

                distance == bestDistance &&
                        kotlin.math.abs(
                            similarity -
                                    bestSimilarity
                        ) < 0.0001 &&
                        bestEntry != null &&
                        (
                                bestEntry!!.mainCategory !=
                                        entry.mainCategory ||
                                        bestEntry!!.subCategory !=
                                        entry.subCategory
                                ) -> {
                    // Aynı güven düzeyinde iki farklı kategori varsa
                    // otomatik tahmin yapmayalım.
                    ambiguous =
                        true
                }
            }
        }

        return if (ambiguous) {
            null
        } else {
            bestEntry
        }
    }

    private fun damerauLevenshteinDistance(
        first: String,
        second: String
    ): Int {

        if (first == second) {
            return 0
        }

        if (first.isEmpty()) {
            return second.length
        }

        if (second.isEmpty()) {
            return first.length
        }

        val matrix =
            Array(
                first.length + 1
            ) {
                IntArray(
                    second.length + 1
                )
            }

        for (i in 0..first.length) {
            matrix[i][0] = i
        }

        for (j in 0..second.length) {
            matrix[0][j] = j
        }

        for (i in 1..first.length) {
            for (j in 1..second.length) {

                val cost =
                    if (
                        first[i - 1] ==
                        second[j - 1]
                    ) {
                        0
                    } else {
                        1
                    }

                matrix[i][j] =
                    minOf(
                        matrix[i - 1][j] + 1,
                        matrix[i][j - 1] + 1,
                        matrix[i - 1][j - 1] +
                                cost
                    )

                if (
                    i > 1 &&
                    j > 1 &&
                    first[i - 1] ==
                    second[j - 2] &&
                    first[i - 2] ==
                    second[j - 1]
                ) {
                    matrix[i][j] =
                        minOf(
                            matrix[i][j],
                            matrix[i - 2][j - 2] +
                                    1
                        )
                }
            }
        }

        return matrix[
            first.length
        ][
            second.length
        ]
    }

    fun classify(ingredient: Ingredient): PantryCategoryResult {
        val manualCategory =
            ingredient.manualMainCategory
                ?.let { savedValue ->
                    PantryMainCategory.entries.firstOrNull { category ->
                        category.name == savedValue
                    }
                }

        // Keep old manual groupings readable after splitting a category.
        if (manualCategory != null) {
            val sub = ingredient.manualSubCategory
            if (!sub.isNullOrBlank() && sub != "Diğer" && sub !in subCategoriesFor(manualCategory)) {
                val exact = categoryMap[normalizeIngredientCategoryText(ingredient.name)]
                val target = foods.firstOrNull { it.subCategory == sub }
                if (target != null) return PantryCategoryResult(target.mainCategory, sub)
                if (sub == "Tatlı Malzemesi" && exact != null) {
                    return PantryCategoryResult(exact.mainCategory, exact.subCategory)
                }
            }
            return PantryCategoryResult(
                mainCategory = manualCategory,
                subCategory =
                    ingredient.manualSubCategory
                        ?.takeIf { it.isNotBlank() }
                        ?: "Diğer"
            )
        }

        return classify(ingredient.name)
    }

    fun subCategoriesFor(
        mainCategory: PantryMainCategory
    ): List<String> {
        return categoryMap
            .values
            .asSequence()
            .filter { it.mainCategory == mainCategory }
            .map { it.subCategory }
            .distinct()
            .sorted()
            .toList()
            .ifEmpty { listOf("Diğer") }
    }

    fun groupedCategoryOrder(): List<PantryMainCategory> =
        PantryMainCategory.entries.sortedBy { it.order }

}

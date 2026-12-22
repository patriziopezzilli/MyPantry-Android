package com.patriziopezzilli.mypantry.core.intake

import com.patriziopezzilli.mypantry.core.PantrySearch

object ProductClassifier {
    private data class Entry(val keywords: List<String>, val kind: FoodKind, val days: Int)

    private val table = listOf(
        Entry(listOf("surgelat", "congelat", "frozen", "gelato", "ghiacciol", "ice cream", "bastoncini", "fish finger"), FoodKind.FROZEN, 180),
        Entry(listOf("latte uht", "latte a lunga", "long life milk", "uht"), FoodKind.DAIRY, 90),
        Entry(listOf("latte", "milk"), FoodKind.DAIRY, 6),
        Entry(listOf("yogurt", "yoghurt", "kefir"), FoodKind.DAIRY, 21),
        Entry(listOf("mozzarella", "burrata", "stracciatella", "ricotta", "mascarpone", "stracchino", "crescenza", "squacquerone"), FoodKind.DAIRY, 5),
        Entry(listOf("panna", "cream"), FoodKind.DAIRY, 10),
        Entry(listOf("burro", "butter"), FoodKind.DAIRY, 45),
        Entry(listOf("parmigiano", "grana", "pecorino", "provolone", "asiago", "emmental", "cheddar", "gouda", "stagionat", "parmesan"), FoodKind.DAIRY, 60),
        Entry(listOf("formagg", "cheese", "philadelphia", "gorgonzola", "fontina", "scamorza", "feta"), FoodKind.DAIRY, 14),
        Entry(listOf("uova", "uovo", "egg"), FoodKind.EGGS, 28),
        Entry(listOf("prosciutto", "salame", "mortadella", "bresaola", "speck", "pancetta", "wurstel", "würstel", "salsiccia", "affettat", "ham ", "bacon", "salami", "sausage"), FoodKind.DELI, 5),
        Entry(listOf("pollo", "tacchino", "manzo", "vitello", "maiale", "macinat", "hamburger", "bistecca", "fettin", "carne", "agnello", "chicken", "turkey", "beef", "pork", "steak", "mince", "lamb", "meat"), FoodKind.MEAT, 3),
        Entry(listOf("salmone", "tonno fresco", "merluzzo", "orata", "branzino", "gamber", "cozze", "vongole", "pesce", "calamar", "polpo", "salmon", "cod", "prawn", "shrimp", "mussel", "fish"), FoodKind.FISH, 2),
        Entry(listOf("tonno", "sgombro", "pelati", "passata", "polpa", "legumi in", "fagioli in", "ceci in", "lenticchie in", "mais", "scatola", "lattina", "conserv", "tuna", "canned", "tinned", "chickpea", "beans"), FoodKind.CANNED, 730),
        Entry(listOf("insalata", "lattuga", "rucola", "spinaci", "valeriana", "songino", "basilico", "prezzemolo", "lettuce", "rocket", "arugula", "spinach", "basil", "parsley"), FoodKind.VEGETABLES, 5),
        Entry(listOf("patate", "cipoll", "aglio", "potato", "onion", "garlic", "zucca", "pumpkin"), FoodKind.VEGETABLES, 30),
        Entry(listOf("carot", "zucchin", "pomodor", "peperon", "melanzan", "cetriol", "broccol", "cavolfior", "cavolo", "finocch", "sedano", "funghi", "asparag", "carciof", "verdur", "carrot", "zucchini", "tomato", "pepper", "aubergine", "eggplant", "cucumber", "broccoli", "cauliflower", "cabbage", "fennel", "celery", "mushroom", "vegetable", "courgette"), FoodKind.VEGETABLES, 7),
        Entry(listOf("fragol", "lampon", "mirtill", "more ", "ciliegi", "strawberr", "raspberr", "blueberr", "cherr"), FoodKind.FRUIT, 3),
        Entry(listOf("banan", "pesche", "albicocc", "kiwi", "uva", "avocado", "peach", "apricot", "grape"), FoodKind.FRUIT, 5),
        Entry(listOf("mele", "mela", "pere", "pera", "arance", "arancia", "mandarin", "clementin", "limon", "pompelm", "frutta", "apple", "pear", "orange", "lemon", "lime", "grapefruit", "fruit", "melone", "anguria", "ananas", "melon", "pineapple"), FoodKind.FRUIT, 14),
        Entry(listOf("pancarr", "pan carre", "pane in cassetta", "sandwich bread", "piadin", "tortill", "pan bauletto"), FoodKind.BAKERY, 10),
        Entry(listOf("pane", "bread", "baguette", "focaccia", "brioche", "cornett", "croissant", "rosetta", "ciabatta"), FoodKind.BAKERY, 3),
        Entry(listOf("pasta", "spaghetti", "penne", "fusilli", "rigatoni", "farfalle", "maccheroni", "linguine", "tagliatelle secche", "riso", "rice", "farina", "flour", "zucchero", "sugar", "sale", "salt", "cous cous", "couscous", "orzo", "farro", "quinoa", "lenticchie", "ceci", "fagioli", "lentil", "polenta", "cereali", "cereal", "fette biscottate", "cracker", "grissin", "caffe", "coffee", "te ", "tea", "camomilla", "olio", "oil", "aceto", "vinegar", "spezie", "pepe"), FoodKind.DRY_GOODS, 365),
        Entry(listOf("pasta fresca", "tortellin", "ravioli", "gnocchi", "lasagne fresche", "fresh pasta"), FoodKind.DAIRY, 14),
        Entry(listOf("biscott", "cookie", "biscuit", "merendin", "cioccolat", "chocolate", "nutella", "marmellat", "jam", "miele", "honey", "caramell", "snack", "patatine", "chips", "wafer", "torta", "cake"), FoodKind.SWEETS, 180),
        Entry(listOf("acqua", "water", "succo", "juice", "aranciata", "cola", "birra", "beer", "vino", "wine", "spumante", "prosecco", "bibita", "soda", "the freddo", "iced tea", "tonica"), FoodKind.DRINKS, 270),
        Entry(listOf("detersiv", "sapone", "shampoo", "bagnoschiuma", "dentifricio", "carta igienica", "scottex", "tovaglioli", "spugn", "sacchett", "shopper", "busta", "pannolin", "ammorbident", "candeggina", "detergent", "soap", "toothpaste", "toilet paper", "napkin", "sponge", "bag", "nappies", "diaper", "bleach"), FoodKind.NON_FOOD, 730)
    )

    fun match(name: String): FoodMatch? {
        val normalized = " " + PantrySearch.normalize(name).lowercase() + " "
        var best: Triple<FoodMatch, Int, Int>? = null
        table.forEachIndexed { rank, entry ->
            for (keyword in entry.keywords) {
                if (!containsWordStart(normalized, keyword)) continue
                val candidate = Triple(FoodMatch(entry.kind, entry.days), keyword.length, rank)
                val current = best
                if (current == null) {
                    best = candidate
                } else {
                    val longerPhrase = keyword.contains(" ") && candidate.second > current.second
                    if (longerPhrase) best = candidate
                }
            }
        }
        return best?.first
    }

    fun kind(ofName: String): FoodKind? = match(ofName)?.kind

    private fun containsWordStart(name: String, keyword: String): Boolean {
        val needle = PantrySearch.normalize(keyword).lowercase()
        var startIndex = 0
        while (true) {
            val idx = name.indexOf(needle, startIndex)
            if (idx < 0) return false
            val prev = if (idx > 0) name[idx - 1] else ' '
            if (!prev.isLetterOrDigit()) return true
            startIndex = idx + needle.length
        }
    }

    fun kindFromCategoryTags(tags: List<String>): FoodKind? {
        val joined = tags.joinToString(" ").lowercase()
        val rules = listOf(
            "frozen" to FoodKind.FROZEN,
            "yogurt" to FoodKind.DAIRY,
            "milk" to FoodKind.DAIRY,
            "cheese" to FoodKind.DAIRY,
            "dairies" to FoodKind.DAIRY,
            "eggs" to FoodKind.EGGS,
            "fish" to FoodKind.FISH,
            "seafood" to FoodKind.FISH,
            "hams" to FoodKind.DELI,
            "sausages" to FoodKind.DELI,
            "meats" to FoodKind.MEAT,
            "canned" to FoodKind.CANNED,
            "fresh-vegetables" to FoodKind.VEGETABLES,
            "vegetables" to FoodKind.VEGETABLES,
            "fruits" to FoodKind.FRUIT,
            "breads" to FoodKind.BAKERY,
            "biscuits" to FoodKind.SWEETS,
            "chocolate" to FoodKind.SWEETS,
            "snacks" to FoodKind.SWEETS,
            "sweet" to FoodKind.SWEETS,
            "beverages" to FoodKind.DRINKS,
            "waters" to FoodKind.DRINKS,
            "pastas" to FoodKind.DRY_GOODS,
            "cereals" to FoodKind.DRY_GOODS,
            "rices" to FoodKind.DRY_GOODS,
            "flours" to FoodKind.DRY_GOODS,
            "coffees" to FoodKind.DRY_GOODS,
            "oils" to FoodKind.DRY_GOODS
        )
        return rules.firstOrNull { joined.contains(it.first) }?.second
    }
}

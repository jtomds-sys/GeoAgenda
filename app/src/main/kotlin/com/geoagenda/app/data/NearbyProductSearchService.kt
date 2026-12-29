package com.geoagenda.app.data

import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import kotlin.math.cos

data class NearbyStoreCandidate(
    val id: String,
    val name: String,
    val categoryLabel: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Float
)

object NearbyProductSearchService {

    private data class CategoryRule(
        val keywords: List<String>,
        val osmShopRegex: String?,
        val osmAmenityRegex: String?,
        val fallbackSearchTerms: List<String>,
        val labelPt: String
    )

    private val rules = listOf(
        CategoryRule(
            keywords = listOf(
                "parafusadeira", "furadeira", "ferramenta", "ferramentas", "martelo",
                "parafuso", "serra", "chave", "prego", "tinta", "cimento", "cano",
                "makita", "bosch", "dewalt", "esmerilhadeira", "material de construcao",
                "eletrica", "hidraulica", "ferragem", "ferragens"
            ),
            osmShopRegex = "hardware|doityourself|paint|trade|houseware|tool_hire",
            osmAmenityRegex = null,
            fallbackSearchTerms = listOf("ferragens", "material de construcao", "ferramentas"),
            labelPt = "Ferragens / Construção"
        ),
        CategoryRule(
            keywords = listOf(
                "remedio", "medicamento", "dipirona", "paracetamol", "vitamina",
                "fralda", "curativo", "termometro", "farmacia", "pomada", "xarope"
            ),
            osmShopRegex = "chemist|medical_supply",
            osmAmenityRegex = "pharmacy",
            fallbackSearchTerms = listOf("farmacia", "drogaria"),
            labelPt = "Farmácia"
        ),
        CategoryRule(
            keywords = listOf(
                "racao", "pet", "coleira", "areia", "cachorro", "gato", "petisco"
            ),
            osmShopRegex = "pet",
            osmAmenityRegex = "veterinary",
            fallbackSearchTerms = listOf("pet shop", "agropecuaria"),
            labelPt = "Pet Shop"
        ),
        CategoryRule(
            keywords = listOf(
                "carregador", "cabo", "fone", "celular", "capinha", "pelicula",
                "pendrive", "mouse", "teclado", "eletronico", "pilha", "bateria"
            ),
            osmShopRegex = "electronics|mobile_phone|computer",
            osmAmenityRegex = null,
            fallbackSearchTerms = listOf("eletronicos", "loja de celular"),
            labelPt = "Eletrônicos / Celular"
        ),
        CategoryRule(
            keywords = listOf(
                "arroz", "feijao", "cafe", "leite", "carne", "fruta", "verdura",
                "cerveja", "refrigerante", "sabao", "detergente", "mercado", "compras"
            ),
            osmShopRegex = "supermarket|convenience|grocery|department_store",
            osmAmenityRegex = null,
            fallbackSearchTerms = listOf("supermercado", "mercado"),
            labelPt = "Supermercado"
        ),
        CategoryRule(
            keywords = listOf("pao", "bolo", "salgado", "padaria", "croissant"),
            osmShopRegex = "bakery|pastry",
            osmAmenityRegex = null,
            fallbackSearchTerms = listOf("padaria"),
            labelPt = "Padaria"
        ),
        CategoryRule(
            keywords = listOf(
                "caderno", "caneta", "papel", "impressao", "livro", "mochila", "lapis", "papelaria"
            ),
            osmShopRegex = "stationery|books|copyshop",
            osmAmenityRegex = null,
            fallbackSearchTerms = listOf("papelaria", "livraria"),
            labelPt = "Papelaria / Livraria"
        ),
        CategoryRule(
            keywords = listOf(
                "pneu", "oleo", "freio", "peca", "autopecas", "carro", "moto", "capacete"
            ),
            osmShopRegex = "car_parts|car_repair|tyres|motorcycle",
            osmAmenityRegex = null,
            fallbackSearchTerms = listOf("autopecas", "oficina"),
            labelPt = "Autopeças"
        ),
        CategoryRule(
            keywords = listOf(
                "camisa", "calca", "tenis", "sapato", "vestido", "jaqueta", "roupa"
            ),
            osmShopRegex = "clothes|shoes|fashion|department_store",
            osmAmenityRegex = null,
            fallbackSearchTerms = listOf("loja de roupas", "calcados"),
            labelPt = "Roupas / Calçados"
        ),
        CategoryRule(
            keywords = listOf("oculos", "lente", "armacao", "otica"),
            osmShopRegex = "optician",
            osmAmenityRegex = null,
            fallbackSearchTerms = listOf("otica"),
            labelPt = "Ótica"
        )
    )

    suspend fun searchNearbyStoresForProduct(
        productQuery: String,
        userLat: Double,
        userLng: Double,
        searchRadiusMeters: Int = 8000
    ): Result<List<NearbyStoreCandidate>> = withContext(Dispatchers.IO) {
        try {
            val normalizedQuery = normalizeText(productQuery)
            val matchedRule = rules.firstOrNull { rule ->
                rule.keywords.any { kw -> normalizedQuery.contains(kw) || kw.contains(normalizedQuery) }
            }

            val results = mutableListOf<NearbyStoreCandidate>()

            // 1. Overpass API para lojas da categoria ou nome na região
            val overpassResults = queryOverpass(
                rawQuery = productQuery.trim(),
                rule = matchedRule,
                lat = userLat,
                lng = userLng,
                radiusMeters = searchRadiusMeters
            )
            results.addAll(overpassResults)

            // 2. Se poucos resultados, complementar com Nominatim na região da cidade
            if (results.size < 5) {
                val searchTerms = matchedRule?.fallbackSearchTerms ?: listOf(productQuery.trim())
                for (term in searchTerms.take(2)) {
                    val nomResults = queryNominatim(term, userLat, userLng, matchedRule?.labelPt ?: "Loja")
                    results.addAll(nomResults)
                    if (results.size >= 15) break
                }
            }

            val deduplicated = deduplicateAndSort(results, userLat, userLng)
            Result.success(deduplicated.take(20))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun queryOverpass(
        rawQuery: String,
        rule: CategoryRule?,
        lat: Double,
        lng: Double,
        radiusMeters: Int
    ): List<NearbyStoreCandidate> {
        val clauses = mutableListOf<String>()
        if (rule?.osmShopRegex != null) {
            clauses.add("""nwr["shop"~"${rule.osmShopRegex}"](around:$radiusMeters,$lat,$lng);""")
        }
        if (rule?.osmAmenityRegex != null) {
            clauses.add("""nwr["amenity"~"${rule.osmAmenityRegex}"](around:$radiusMeters,$lat,$lng);""")
        }
        val escapedName = rawQuery.replace("\"", "").replace("\\", "")
        if (escapedName.length >= 3) {
            clauses.add("""nwr["shop"]["name"~"$escapedName",i](around:$radiusMeters,$lat,$lng);""")
        }
        if (clauses.isEmpty()) {
            clauses.add("""nwr["shop"](around:$radiusMeters,$lat,$lng);""")
        }

        val overpassQuery = """
            [out:json][timeout:15];
            (
              ${clauses.joinToString("\n")}
            );
            out center 40;
        """.trimIndent()

        val url = URL("https://overpass-api.de/api/interpreter")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("User-Agent", "GeoAgendaAndroidApp/1.0")
        }

        return try {
            val body = "data=" + URLEncoder.encode(overpassQuery, "UTF-8")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            if (conn.responseCode !in 200..299) {
                return emptyList()
            }

            val responseText = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)
            val elements = json.optJSONArray("elements") ?: return emptyList()

            val list = mutableListOf<NearbyStoreCandidate>()
            for (i in 0 until elements.length()) {
                val el = elements.getJSONObject(i)
                val tags = el.optJSONObject("tags") ?: continue
                val name = tags.optString("name").trim()
                if (name.isBlank()) continue

                val elLat = if (el.has("lat")) el.getDouble("lat") else el.optJSONObject("center")?.optDouble("lat") ?: continue
                val elLng = if (el.has("lon")) el.getDouble("lon") else el.optJSONObject("center")?.optDouble("lon") ?: continue

                val street = tags.optString("addr:street").trim()
                val number = tags.optString("addr:housenumber").trim()
                val suburb = tags.optString("addr:suburb").trim()
                val address = listOfNotNull(
                    if (street.isNotBlank() && number.isNotBlank()) "$street, $number" else street.ifBlank { null },
                    suburb.ifBlank { null }
                ).joinToString(" - ")

                val dist = distanceBetween(lat, lng, elLat, elLng)
                val category = rule?.labelPt ?: translateShopTag(tags.optString("shop").ifBlank { tags.optString("amenity") })

                list.add(
                    NearbyStoreCandidate(
                        id = "${el.optString("type")}_${el.optLong("id")}",
                        name = name,
                        categoryLabel = category,
                        address = address,
                        latitude = elLat,
                        longitude = elLng,
                        distanceMeters = dist
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    private fun queryNominatim(
        term: String,
        lat: Double,
        lng: Double,
        defaultCategory: String
    ): List<NearbyStoreCandidate> {
        val deltaLat = 0.09 // ~10 km
        val deltaLng = 0.09 / cos(Math.toRadians(lat)).coerceAtLeast(0.2)
        val viewbox = "${lng - deltaLng},${lat + deltaLat},${lng + deltaLng},${lat - deltaLat}"
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=jsonv2&bounded=1&viewbox=$viewbox&limit=15&addressdetails=1")

        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 12000
            setRequestProperty("User-Agent", "GeoAgendaAndroidApp/1.0")
        }

        return try {
            if (conn.responseCode !in 200..299) return emptyList()
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(text)
            val list = mutableListOf<NearbyStoreCandidate>()
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val name = item.optString("name").ifBlank {
                    item.optString("display_name").substringBefore(",")
                }.trim()
                if (name.isBlank()) continue

                val elLat = item.optDouble("lat", Double.NaN)
                val elLng = item.optDouble("lon", Double.NaN)
                if (elLat.isNaN() || elLng.isNaN()) continue

                val addrObj = item.optJSONObject("address")
                val road = addrObj?.optString("road").orEmpty()
                val house = addrObj?.optString("house_number").orEmpty()
                val suburb = addrObj?.optString("suburb").orEmpty()
                val address = listOfNotNull(
                    if (road.isNotBlank() && house.isNotBlank()) "$road, $house" else road.ifBlank { null },
                    suburb.ifBlank { null }
                ).joinToString(" - ")

                val dist = distanceBetween(lat, lng, elLat, elLng)
                list.add(
                    NearbyStoreCandidate(
                        id = "nom_${item.optLong("place_id", i.toLong())}",
                        name = name,
                        categoryLabel = defaultCategory,
                        address = address,
                        latitude = elLat,
                        longitude = elLng,
                        distanceMeters = dist
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    private fun deduplicateAndSort(
        items: List<NearbyStoreCandidate>,
        userLat: Double,
        userLng: Double
    ): List<NearbyStoreCandidate> {
        val unique = mutableListOf<NearbyStoreCandidate>()
        for (candidate in items.sortedBy { it.distanceMeters }) {
            val normName = normalizeText(candidate.name)
            val isDuplicate = unique.any { existing ->
                normalizeText(existing.name) == normName &&
                    distanceBetween(existing.latitude, existing.longitude, candidate.latitude, candidate.longitude) < 120f
            }
            if (!isDuplicate) {
                unique.add(candidate)
            }
        }
        return unique.sortedBy {
            distanceBetween(userLat, userLng, it.latitude, it.longitude)
        }
    }

    private fun distanceBetween(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
        val out = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, out)
        return out[0]
    }

    private fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
    }

    private fun translateShopTag(tag: String): String = when (tag) {
        "hardware", "doityourself", "trade" -> "Ferragens / Construção"
        "pharmacy", "chemist" -> "Farmácia"
        "supermarket", "convenience", "grocery" -> "Supermercado"
        "bakery" -> "Padaria"
        "pet" -> "Pet Shop"
        "electronics", "mobile_phone", "computer" -> "Eletrônicos"
        "stationery", "books" -> "Papelaria / Livraria"
        "clothes", "shoes" -> "Roupas / Calçados"
        "car_parts", "car_repair" -> "Autopeças"
        "optician" -> "Ótica"
        else -> "Loja"
    }
}

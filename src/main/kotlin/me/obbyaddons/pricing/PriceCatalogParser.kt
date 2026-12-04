package me.obbyaddons.pricing

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import java.util.Locale

object PriceCatalogParser {
    @JvmStatic
    @Throws(IOException::class)
    fun parseEliteLowestBin(json: String?): Map<String, Double> =
        parseEliteLowestBin(parseObject(json, "Elite SkyBlock lowest BIN"))

    @JvmStatic
    @Throws(IOException::class)
    fun parseEliteLowestBin(root: JsonObject?): Map<String, Double> {
        if (root == null) throw IOException("Elite SkyBlock lowest BIN JSON was missing.")
        val prices = LinkedHashMap<String, Double>()
        for ((itemId, element) in root.entrySet()) {
            if (itemId == null || itemId.all(Character::isWhitespace)) continue
            val price = positiveFiniteNumber(element)
            if (price == 0.0) continue
            prices[itemId.trim { it <= ' ' }.uppercase(Locale.ROOT)] = price
        }
        if (prices.isEmpty()) throw IOException("Elite SkyBlock returned zero usable lowest-BIN prices.")
        return prices
    }

    @JvmStatic
    @Throws(IOException::class)
    fun parseHypixelBazaar(json: String?): Map<String, Double> =
        parseHypixelBazaar(parseObject(json, "Hypixel Bazaar"))

    @JvmStatic
    @Throws(IOException::class)
    fun parseHypixelBazaar(root: JsonObject?): Map<String, Double> {
        if (root == null) throw IOException("Hypixel Bazaar JSON was missing.")
        val success = root.get("success")
        if (success == null || !success.isJsonPrimitive || !success.asJsonPrimitive.isBoolean || !success.asBoolean) {
            throw IOException("Hypixel Bazaar response success=false.")
        }
        val products = root.get("products")
        if (products == null || !products.isJsonObject) throw IOException("Hypixel Bazaar response was missing products.")

        val prices = LinkedHashMap<String, Double>()
        for ((productId, element) in products.asJsonObject.entrySet()) {
            if (element == null || !element.isJsonObject) continue
            val price = instantBuyPrice(element.asJsonObject) ?: continue
            val id = PriceIds.normalize(productId)
            if (id.all(Character::isWhitespace)) continue
            prices[id] = price
            val neuId = PriceIds.normalizedToNeuBazaarId(id)
            if (neuId != id) prices[neuId] = price
        }
        if (prices.isEmpty()) throw IOException("Hypixel Bazaar returned zero usable instant-buy prices.")
        return prices
    }

    @JvmStatic
    @JvmName("instantBuyPrice")
    internal fun instantBuyPrice(product: JsonObject?): Double? {
        val summary = product?.get("buy_summary") ?: return null
        if (!summary.isJsonArray) return null
        var minimum = 0.0
        for (entry in summary.asJsonArray) {
            if (entry == null || !entry.isJsonObject) continue
            val price = positiveFiniteNumber(entry.asJsonObject.get("pricePerUnit"))
            if (price > 0 && (minimum == 0.0 || price < minimum)) minimum = price
        }
        return if (minimum == 0.0) null else minimum
    }

    private fun parseObject(json: String?, source: String): JsonObject {
        if (json == null || json.all(Character::isWhitespace)) throw IOException("$source response was empty.")
        val parsed = try {
            JsonParser.parseString(json)
        } catch (exception: Exception) {
            throw IOException("$source returned invalid JSON.", exception)
        }
        if (parsed == null || !parsed.isJsonObject) throw IOException("$source returned invalid JSON.")
        return parsed.asJsonObject
    }

    private fun positiveFiniteNumber(element: JsonElement?): Double {
        if (element == null || !element.isJsonPrimitive || !element.asJsonPrimitive.isNumber) return 0.0
        val value = element.asDouble
        return if (value.isFinite() && value > 0) value else 0.0
    }
}

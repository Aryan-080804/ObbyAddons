package me.obbyaddons.pricing;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class PriceCatalogParser {

    private PriceCatalogParser() {
    }

    public static Map<String, Double> parseEliteLowestBin(
            String json
    ) throws IOException {

        return parseEliteLowestBin(
                parseObject(
                        json,
                        "Elite SkyBlock lowest BIN"
                )
        );
    }

    public static Map<String, Double> parseEliteLowestBin(
            JsonObject root
    ) throws IOException {

        if (root == null) {
            throw new IOException(
                    "Elite SkyBlock lowest BIN JSON was missing."
            );
        }

        Map<String, Double> prices =
                new LinkedHashMap<>();

        for (
                Map.Entry<String, JsonElement> entry
                : root.entrySet()
        ) {

            String itemId =
                    entry.getKey();

            if (
                    itemId == null
                            || itemId.isBlank()
            ) {
                continue;
            }

            Double price =
                    positiveFiniteNumber(
                            entry.getValue()
                    );

            if (price == null) {
                continue;
            }

            prices.put(
                    itemId.trim()
                            .toUpperCase(
                                    Locale.ROOT
                            ),
                    price
            );
        }

        if (prices.isEmpty()) {
            throw new IOException(
                    "Elite SkyBlock returned zero usable lowest-BIN prices."
            );
        }

        return prices;
    }

    public static Map<String, Double> parseHypixelBazaar(
            String json
    ) throws IOException {

        return parseHypixelBazaar(
                parseObject(
                        json,
                        "Hypixel Bazaar"
                )
        );
    }

    public static Map<String, Double> parseHypixelBazaar(
            JsonObject root
    ) throws IOException {

        if (root == null) {
            throw new IOException(
                    "Hypixel Bazaar JSON was missing."
            );
        }

        JsonElement successElement =
                root.get(
                        "success"
                );

        if (
                successElement == null
                        || !successElement.isJsonPrimitive()
                        || !successElement.getAsJsonPrimitive()
                        .isBoolean()
                        || !successElement.getAsBoolean()
        ) {
            throw new IOException(
                    "Hypixel Bazaar response success=false."
            );
        }

        JsonElement productsElement =
                root.get(
                        "products"
                );

        if (
                productsElement == null
                        || !productsElement.isJsonObject()
        ) {
            throw new IOException(
                    "Hypixel Bazaar response was missing products."
            );
        }

        JsonObject products =
                productsElement.getAsJsonObject();

        Map<String, Double> prices =
                new LinkedHashMap<>();

        for (
                Map.Entry<String, JsonElement> entry
                : products.entrySet()
        ) {

            if (
                    entry.getValue() == null
                            || !entry.getValue().isJsonObject()
            ) {
                continue;
            }

            Double instantBuy =
                    instantBuyPrice(
                            entry.getValue()
                                    .getAsJsonObject()
                    );

            if (instantBuy == null) {
                continue;
            }

            putBazaarAliases(
                    prices,
                    entry.getKey(),
                    instantBuy
            );
        }

        if (prices.isEmpty()) {
            throw new IOException(
                    "Hypixel Bazaar returned zero usable instant-buy prices."
            );
        }

        return prices;
    }

    static Double instantBuyPrice(
            JsonObject product
    ) {

        if (product == null) {
            return null;
        }

        JsonElement summaryElement =
                product.get(
                        "buy_summary"
                );

        if (
                summaryElement == null
                        || !summaryElement.isJsonArray()
        ) {
            return null;
        }

        JsonArray buySummary =
                summaryElement.getAsJsonArray();

        if (buySummary.isEmpty()) {
            return null;
        }

        Double minimum =
                null;

        for (JsonElement entry : buySummary) {

            if (
                    entry == null
                            || !entry.isJsonObject()
            ) {
                continue;
            }

            Double pricePerUnit =
                    positiveFiniteNumber(
                            entry.getAsJsonObject()
                                    .get(
                                            "pricePerUnit"
                                    )
                    );

            if (pricePerUnit == null) {
                continue;
            }

            if (
                    minimum == null
                            || pricePerUnit < minimum
            ) {
                minimum =
                        pricePerUnit;
            }
        }

        return minimum;
    }

    private static void putBazaarAliases(
            Map<String, Double> prices,
            String productId,
            double price
    ) {

        String normalized =
                PriceIds.normalize(
                        productId
                );

        if (normalized.isBlank()) {
            return;
        }

        prices.put(
                normalized,
                price
        );

        String neuId =
                PriceIds.toNeuBazaarId(
                        normalized
                );

        if (
                !neuId.isBlank()
                        && !neuId.equals(
                                normalized
                        )
        ) {
            prices.put(
                    neuId,
                    price
            );
        }
    }

    private static JsonObject parseObject(
            String json,
            String sourceName
    ) throws IOException {

        if (
                json == null
                        || json.isBlank()
        ) {
            throw new IOException(
                    sourceName
                            + " response was empty."
            );
        }

        JsonElement parsed;

        try {
            parsed =
                    JsonParser.parseString(
                            json
                    );
        } catch (Exception exception) {
            throw new IOException(
                    sourceName
                            + " returned invalid JSON.",
                    exception
            );
        }

        if (
                parsed == null
                        || !parsed.isJsonObject()
        ) {
            throw new IOException(
                    sourceName
                            + " returned invalid JSON."
            );
        }

        return parsed.getAsJsonObject();
    }

    private static Double positiveFiniteNumber(
            JsonElement element
    ) {

        if (
                element == null
                        || !element.isJsonPrimitive()
        ) {
            return null;
        }

        JsonPrimitive primitive =
                element.getAsJsonPrimitive();

        if (!primitive.isNumber()) {
            return null;
        }

        double value =
                primitive.getAsDouble();

        if (
                !Double.isFinite(
                        value
                )
                        || value <= 0.0D
        ) {
            return null;
        }

        return value;
    }
}

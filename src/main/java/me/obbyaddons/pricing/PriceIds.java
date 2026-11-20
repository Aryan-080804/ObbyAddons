package me.obbyaddons.pricing;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Item-ID helpers for dungeon loot lookups against Elite NEU IDs
 * and Hypixel Bazaar product IDs.
 *
 * Enchantment conversion matches SkyHanni's
 * {@code ItemResolutionQuery.transformHypixelBazaarToNeuItemId}:
 * {@code ENCHANTMENT_FOO_5} becomes {@code ENCHANTMENT_FOO;5},
 * and remaining {@code :} characters become {@code -}.
 */
public final class PriceIds {

    private static final Pattern BAZAAR_ENCHANTMENT =
            Pattern.compile(
                    "^ENCHANTMENT_(\\D+)_(\\d+)$"
            );

    private PriceIds() {
    }

    public static String normalize(
            String itemId
    ) {

        if (
                itemId == null
                        || itemId.isBlank()
        ) {
            return "";
        }

        String normalized =
                itemId.trim()
                        .toUpperCase(
                                Locale.ROOT
                        );

        return switch (normalized) {

            case "APEX_DRAGON_SHARD" ->
                    "SHARD_APEX_DRAGON";

            case "POWER_DRAGON_SHARD" ->
                    "SHARD_POWER_DRAGON";

            case "BONZO_SHARD" ->
                    "SHARD_BONZO";

            case "SCARF_SHARD" ->
                    "SHARD_SCARF";

            case "THORN_SHARD" ->
                    "SHARD_THORN";

            default ->
                    normalized;
        };
    }

    public static String toNeuBazaarId(
            String hypixelId
    ) {

        if (
                hypixelId == null
                        || hypixelId.isBlank()
        ) {
            return "";
        }

        String id =
                hypixelId.trim()
                        .toUpperCase(
                                Locale.ROOT
                        );

        Matcher matcher =
                BAZAAR_ENCHANTMENT.matcher(
                        id
                );

        if (matcher.matches()) {
            return "ENCHANTMENT_"
                    + matcher.group(1)
                    + ";"
                    + matcher.group(2);
        }

        return id.replace(
                ':',
                '-'
        );
    }
}

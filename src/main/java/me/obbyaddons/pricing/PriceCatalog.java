package me.obbyaddons.pricing;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Combined auction-house lowest-BIN and bazaar instant-buy catalog.
 *
 * Lookup order matches SkyHanni's default
 * {@code ItemPriceSource.BAZAAR_INSTANT_BUY}: bazaar first, then
 * Elite smoothed lowest BIN.
 */
public final class PriceCatalog {

    public static final String SOURCE_AUCTION_HOUSE =
            "auction_house";

    public static final String SOURCE_BAZAAR =
            "bazaar";

    public static final PriceCatalog EMPTY =
            new PriceCatalog(
                    Map.of(),
                    Map.of()
            );

    private final Map<String, Double> auctionHouse;
    private final Map<String, Double> bazaar;

    public PriceCatalog(
            Map<String, Double> auctionHouse,
            Map<String, Double> bazaar
    ) {
        this.auctionHouse =
                auctionHouse == null
                        ? Map.of()
                        : Map.copyOf(
                                auctionHouse
                        );

        this.bazaar =
                bazaar == null
                        ? Map.of()
                        : Map.copyOf(
                                bazaar
                        );
    }

    public PriceCatalog withAuctionHouse(
            Map<String, Double> prices
    ) {
        return new PriceCatalog(
                prices,
                bazaar
        );
    }

    public PriceCatalog withBazaar(
            Map<String, Double> prices
    ) {
        return new PriceCatalog(
                auctionHouse,
                prices
        );
    }

    public boolean isEmpty() {
        return auctionHouse.isEmpty()
                && bazaar.isEmpty();
    }

    public int getAuctionHouseCount() {
        return auctionHouse.size();
    }

    public int getBazaarCount() {
        return bazaar.size();
    }

    public long getPriceCoins(
            String itemId
    ) {

        double price =
                getPrice(
                        itemId
                );

        if (price <= 0.0D) {
            return 0L;
        }

        return Math.max(
                0L,
                Math.round(
                        price
                )
        );
    }

    public double getPrice(
            String itemId
    ) {

        Double price =
                findPrice(
                        itemId
                );

        if (price == null) {
            return 0.0D;
        }

        return price;
    }

    public String getSource(
            String itemId
    ) {

        String resolvedId =
                PriceIds.normalize(
                        itemId
                );

        if (resolvedId.isBlank()) {
            return "";
        }

        if (
                findIn(
                        bazaar,
                        resolvedId
                ) != null
        ) {
            return SOURCE_BAZAAR;
        }

        if (
                findIn(
                        auctionHouse,
                        resolvedId
                ) != null
        ) {
            return SOURCE_AUCTION_HOUSE;
        }

        return "";
    }

    public boolean hasPrice(
            String itemId
    ) {
        return findPrice(
                itemId
        ) != null;
    }

    public int getPriceCount() {

        Set<String> ids =
                new HashSet<>(
                        auctionHouse.keySet()
                );

        ids.addAll(
                bazaar.keySet()
        );

        return ids.size();
    }

    private Double findPrice(
            String itemId
    ) {

        String resolvedId =
                PriceIds.normalize(
                        itemId
                );

        if (resolvedId.isBlank()) {
            return null;
        }

        Double bazaarPrice =
                findIn(
                        bazaar,
                        resolvedId
                );

        if (bazaarPrice != null) {
            return bazaarPrice;
        }

        return findIn(
                auctionHouse,
                resolvedId
        );
    }

    private static Double findIn(
            Map<String, Double> prices,
            String resolvedId
    ) {

        Double direct =
                prices.get(
                        resolvedId
                );

        if (direct != null) {
            return direct;
        }

        String neuId =
                PriceIds.toNeuBazaarId(
                        resolvedId
                );

        if (
                !neuId.isBlank()
                        && !neuId.equals(
                                resolvedId
                        )
        ) {

            Double neuPrice =
                    prices.get(
                            neuId
                    );

            if (neuPrice != null) {
                return neuPrice;
            }
        }

        if (resolvedId.indexOf(':') >= 0) {

            Double hyphenPrice =
                    prices.get(
                            resolvedId.replace(
                                    ':',
                                    '-'
                            )
                    );

            if (hyphenPrice != null) {
                return hyphenPrice;
            }
        }

        if (resolvedId.indexOf('-') >= 0) {

            return prices.get(
                    resolvedId.replace(
                            '-',
                            ':'
                    )
            );
        }

        return null;
    }
}

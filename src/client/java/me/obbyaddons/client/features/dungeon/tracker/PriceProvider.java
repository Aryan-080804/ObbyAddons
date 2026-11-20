package me.obbyaddons.client.features.dungeon.tracker;

import me.obbyaddons.pricing.PriceCatalog;
import me.obbyaddons.pricing.PriceCatalogParser;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.GZIPInputStream;

public final class PriceProvider {

    private static final URI AUCTION_HOUSE_URI =
            URI.create(
                    "https://api.eliteskyblock.com/resources/auctions/neu?mode=smooth"
            );

    private static final URI BAZAAR_URI =
            URI.create(
                    "https://api.hypixel.net/v2/skyblock/bazaar"
            );

    private static final Duration REQUEST_TIMEOUT =
            Duration.ofSeconds(30);

    private static final long REFRESH_MINUTES =
            2L;

    private static final HttpClient HTTP_CLIENT =
            HttpClient.newBuilder()
                    .connectTimeout(
                            Duration.ofSeconds(10)
                    )
                    .build();

    private static final ScheduledExecutorService EXECUTOR =
            Executors.newSingleThreadScheduledExecutor(
                    runnable -> {
                        Thread thread =
                                new Thread(
                                        runnable,
                                        "ObbyAddons-Prices"
                                );

                        thread.setDaemon(true);

                        return thread;
                    }
            );

    private static final AtomicBoolean REFRESHING =
            new AtomicBoolean(
                    false
            );

    private static volatile PriceCatalog catalog =
            PriceCatalog.EMPTY;

    private static volatile long lastSuccessfulRefresh =
            0L;

    private static boolean started =
            false;

    private PriceProvider() {
    }

    public static synchronized void start() {

        if (started) {
            return;
        }

        started = true;

        EXECUTOR.execute(
                PriceProvider::refreshSafely
        );

        EXECUTOR.scheduleAtFixedRate(
                PriceProvider::refreshSafely,
                REFRESH_MINUTES,
                REFRESH_MINUTES,
                TimeUnit.MINUTES
        );
    }

    public static void refreshNow() {

        EXECUTOR.execute(
                PriceProvider::refreshSafely
        );
    }

    private static void refreshSafely() {

        if (
                !REFRESHING.compareAndSet(
                        false,
                        true
                )
        ) {
            System.out.println(
                    "[ObbyAddons] Price refresh already running; skipping overlapping request."
            );
            return;
        }

        try {
            refresh();
        } catch (Exception exception) {
            System.out.println(
                    "[ObbyAddons] Failed to refresh market prices. "
                            + "Keeping previous prices."
            );

            exception.printStackTrace();
        } finally {
            REFRESHING.set(
                    false
            );
        }
    }

    private static void refresh() {

        PriceCatalog next =
                catalog;

        boolean auctionHouseUpdated =
                false;

        boolean bazaarUpdated =
                false;

        try {
            Map<String, Double> auctionHouse =
                    PriceCatalogParser.parseEliteLowestBin(
                            fetchJson(
                                    AUCTION_HOUSE_URI,
                                    "Elite SkyBlock lowest BIN"
                            )
                    );

            next =
                    next.withAuctionHouse(
                            auctionHouse
                    );

            auctionHouseUpdated =
                    true;

            System.out.println(
                    "[ObbyAddons] Loaded "
                            + auctionHouse.size()
                            + " Elite SkyBlock lowest-BIN prices."
            );

        } catch (Exception exception) {

            System.out.println(
                    "[ObbyAddons] Failed to refresh Elite SkyBlock lowest-BIN prices. "
                            + "Keeping previous auction-house prices."
            );

            exception.printStackTrace();
        }

        try {
            Map<String, Double> bazaar =
                    PriceCatalogParser.parseHypixelBazaar(
                            fetchJson(
                                    BAZAAR_URI,
                                    "Hypixel Bazaar"
                            )
                    );

            next =
                    next.withBazaar(
                            bazaar
                    );

            bazaarUpdated =
                    true;

            System.out.println(
                    "[ObbyAddons] Loaded "
                            + bazaar.size()
                            + " Hypixel Bazaar instant-buy prices."
            );

        } catch (Exception exception) {

            System.out.println(
                    "[ObbyAddons] Failed to refresh Hypixel Bazaar prices. "
                            + "Keeping previous bazaar prices."
            );

            exception.printStackTrace();
        }

        if (
                !auctionHouseUpdated
                        && !bazaarUpdated
        ) {
            System.out.println(
                    "[ObbyAddons] Both pricing endpoints failed. "
                            + "Keeping previous prices."
            );
            return;
        }

        catalog =
                next;

        lastSuccessfulRefresh =
                System.currentTimeMillis();

        System.out.println(
                "[ObbyAddons] Market prices ready: "
                        + catalog.getPriceCount()
                        + " unique IDs "
                        + "(AH "
                        + catalog.getAuctionHouseCount()
                        + ", bazaar "
                        + catalog.getBazaarCount()
                        + ")."
        );
    }

    private static String fetchJson(
            URI uri,
            String sourceName
    ) throws IOException, InterruptedException {

        HttpRequest request =
                HttpRequest.newBuilder(
                                uri
                        )
                        .timeout(
                                REQUEST_TIMEOUT
                        )
                        .header(
                                "Accept",
                                "application/json"
                        )
                        .header(
                                "Accept-Encoding",
                                "gzip"
                        )
                        .header(
                                "User-Agent",
                                "ObbyAddons/1.0.0 (https://github.com/Aryan-080804/ObbyAddons)"
                        )
                        .GET()
                        .build();

        HttpResponse<byte[]> response =
                HTTP_CLIENT.send(
                        request,
                        HttpResponse.BodyHandlers.ofByteArray()
                );

        int status =
                response.statusCode();

        System.out.println(
                "[ObbyAddons] "
                        + sourceName
                        + " status: "
                        + status
        );

        if (
                status < 200
                        || status >= 300
        ) {
            throw new IOException(
                    "Unexpected "
                            + sourceName
                            + " response status: "
                            + status
            );
        }

        String contentEncoding =
                response.headers()
                        .firstValue(
                                "Content-Encoding"
                        )
                        .orElse(
                                ""
                        );

        byte[] body =
                response.body();

        if (
                body == null
                        || body.length == 0
        ) {
            throw new IOException(
                    sourceName
                            + " response was empty."
            );
        }

        if ("gzip".equalsIgnoreCase(contentEncoding)) {

            try (
                    GZIPInputStream gzipInputStream =
                            new GZIPInputStream(
                                    new ByteArrayInputStream(
                                            body
                                    )
                            )
            ) {
                return new String(
                        gzipInputStream.readAllBytes(),
                        StandardCharsets.UTF_8
                );
            }
        }

        return new String(
                body,
                StandardCharsets.UTF_8
        );
    }

    public static long getPriceCoins(
            String itemId
    ) {
        return catalog.getPriceCoins(
                itemId
        );
    }

    public static double getPrice(
            String itemId
    ) {
        return catalog.getPrice(
                itemId
        );
    }

    public static String getSource(
            String itemId
    ) {
        return catalog.getSource(
                itemId
        );
    }

    public static boolean hasPrice(
            String itemId
    ) {
        return catalog.hasPrice(
                itemId
        );
    }

    public static int getPriceCount() {
        return catalog.getPriceCount();
    }

    public static long getLastSuccessfulRefresh() {
        return lastSuccessfulRefresh;
    }
}

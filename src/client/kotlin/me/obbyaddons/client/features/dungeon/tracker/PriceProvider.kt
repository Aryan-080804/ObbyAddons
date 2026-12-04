package me.obbyaddons.client.features.dungeon.tracker

import me.obbyaddons.pricing.PriceCatalog
import me.obbyaddons.pricing.PriceCatalogParser
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.GZIPInputStream

object PriceProvider {
    private val auctionHouseUri = URI.create("https://api.eliteskyblock.com/resources/auctions/neu?mode=smooth")
    private val bazaarUri = URI.create("https://api.hypixel.net/v2/skyblock/bazaar")
    private val requestTimeout = Duration.ofSeconds(30)
    private const val REFRESH_MINUTES = 2L

    private val httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    private val executor = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "ObbyAddons-Prices").apply { isDaemon = true }
    }
    private val refreshing = AtomicBoolean(false)

    @Volatile private var catalog = PriceCatalog.EMPTY
    @Volatile private var lastSuccessfulRefresh = 0L
    private var started = false

    @JvmStatic
    @Synchronized
    fun start() {
        if (started) return
        started = true
        executor.execute(::refreshSafely)
        executor.scheduleAtFixedRate(::refreshSafely, REFRESH_MINUTES, REFRESH_MINUTES, TimeUnit.MINUTES)
    }

    @JvmStatic
    fun refreshNow() {
        executor.execute(::refreshSafely)
    }

    private fun refreshSafely() {
        if (!refreshing.compareAndSet(false, true)) {
            println("[ObbyAddons] Price refresh already running; skipping overlapping request.")
            return
        }
        try {
            refresh()
        } catch (exception: Exception) {
            println("[ObbyAddons] Failed to refresh market prices. Keeping previous prices.")
            exception.printStackTrace()
        } finally {
            refreshing.set(false)
        }
    }

    private fun refresh() {
        var next = catalog
        var auctionHouseUpdated = false
        var bazaarUpdated = false
        try {
            val prices = PriceCatalogParser.parseEliteLowestBin(fetchJson(auctionHouseUri, "Elite SkyBlock lowest BIN"))
            next = next.withAuctionHouse(prices)
            auctionHouseUpdated = true
            println("[ObbyAddons] Loaded ${prices.size} Elite SkyBlock lowest-BIN prices.")
        } catch (exception: Exception) {
            println("[ObbyAddons] Failed to refresh Elite SkyBlock lowest-BIN prices. Keeping previous auction-house prices.")
            exception.printStackTrace()
        }
        try {
            val prices = PriceCatalogParser.parseHypixelBazaar(fetchJson(bazaarUri, "Hypixel Bazaar"))
            next = next.withBazaar(prices)
            bazaarUpdated = true
            println("[ObbyAddons] Loaded ${prices.size} Hypixel Bazaar instant-buy prices.")
        } catch (exception: Exception) {
            println("[ObbyAddons] Failed to refresh Hypixel Bazaar prices. Keeping previous bazaar prices.")
            exception.printStackTrace()
        }
        if (!auctionHouseUpdated && !bazaarUpdated) {
            println("[ObbyAddons] Both pricing endpoints failed. Keeping previous prices.")
            return
        }
        catalog = next
        lastSuccessfulRefresh = System.currentTimeMillis()
        println("[ObbyAddons] Market prices ready: ${catalog.priceCount} unique IDs (AH ${catalog.auctionHouseCount}, bazaar ${catalog.bazaarCount}).")
    }

    private fun fetchJson(uri: URI, sourceName: String): String {
        val request = HttpRequest.newBuilder(uri)
            .timeout(requestTimeout)
            .header("Accept", "application/json")
            .header("Accept-Encoding", "gzip")
            .header("User-Agent", "ObbyAddons/1.0.0 (https://github.com/Aryan-080804/ObbyAddons)")
            .GET()
            .build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray())
        val status = response.statusCode()
        println("[ObbyAddons] $sourceName status: $status")
        if (status !in 200..299) throw IOException("Unexpected $sourceName response status: $status")
        val encoding = response.headers().firstValue("Content-Encoding").orElse("")
        val body = response.body()
        if (body == null || body.isEmpty()) throw IOException("$sourceName response was empty.")
        if ("gzip".equals(encoding, ignoreCase = true)) {
            GZIPInputStream(ByteArrayInputStream(body)).use { return String(it.readAllBytes(), Charsets.UTF_8) }
        }
        return String(body, Charsets.UTF_8)
    }

    @JvmStatic fun getPriceCoins(itemId: String?): Long = catalog.getPriceCoins(itemId)
    @JvmStatic fun getPrice(itemId: String?): Double = catalog.getPrice(itemId)
    @JvmStatic fun getSource(itemId: String?): String = catalog.getSource(itemId)
    @JvmStatic fun hasPrice(itemId: String?): Boolean = catalog.hasPrice(itemId)
    @JvmStatic fun getPriceCount(): Int = catalog.priceCount
    @JvmStatic fun getLastSuccessfulRefresh(): Long = lastSuccessfulRefresh
}

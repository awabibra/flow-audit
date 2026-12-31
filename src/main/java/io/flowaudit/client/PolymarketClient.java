package io.flowaudit.client;

import io.flowaudit.domain.Market;
import io.flowaudit.domain.OrderBookSnapshot;
import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Trade;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Public REST client for Polymarket (Gamma, Data, and CLOB APIs).
 */
public class PolymarketClient implements MarketDataClient {

    public static final String DEFAULT_GAMMA_URL = "https://gamma-api.polymarket.com";
    public static final String DEFAULT_CLOB_URL = "https://clob.polymarket.com";
    public static final String DEFAULT_DATA_URL = "https://data-api.polymarket.com";

    private final String gammaBaseUrl;
    private final String clobBaseUrl;
    private final String dataBaseUrl;
    private final HttpTransport transport;
    private final PolymarketParser parser;
    private final Clock clock;

    // caches marketId -> (yesTokenId, noTokenId) so fetchOrderBook doesn't re-hit Gamma every time
    private final Map<String, TokenPair> tokenCache = new ConcurrentHashMap<>();

    public PolymarketClient() {
        this(DEFAULT_GAMMA_URL, DEFAULT_CLOB_URL, DEFAULT_DATA_URL, HttpTransport.jdkDefault(), Clock.systemUTC());
    }

    PolymarketClient(
            String gammaBaseUrl,
            String clobBaseUrl,
            String dataBaseUrl,
            HttpTransport transport,
            Clock clock
    ) {
        this.gammaBaseUrl = stripTrailingSlash(Objects.requireNonNull(gammaBaseUrl, "gammaBaseUrl must not be null"));
        this.clobBaseUrl = stripTrailingSlash(Objects.requireNonNull(clobBaseUrl, "clobBaseUrl must not be null"));
        this.dataBaseUrl = stripTrailingSlash(Objects.requireNonNull(dataBaseUrl, "dataBaseUrl must not be null"));
        this.transport = Objects.requireNonNull(transport, "transport must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.parser = new PolymarketParser();
    }

    @Override
    public List<Market> fetchMarkets(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive");
        }
        URI uri = URI.create(gammaBaseUrl + "/markets?limit=" + limit);
        String body = getJson(uri);

        List<PolymarketParser.ParsedMarket> parsed = parser.parseMarkets(body);
        List<Market> markets = new ArrayList<>(parsed.size());
        for (PolymarketParser.ParsedMarket entry : parsed) {
            markets.add(entry.market());
            cacheTokens(entry);
        }
        return List.copyOf(markets);
    }

    @Override
    public List<Trade> fetchTrades(String marketId, int limit) {
        requireNonBlank(marketId, "marketId");
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive");
        }
        URI uri = URI.create(dataBaseUrl + "/trades?market=" + encode(marketId) + "&limit=" + limit);
        String body = getJson(uri);
        return parser.parseTrades(body, marketId);
    }

    @Override
    public OrderBookSnapshot fetchOrderBook(String marketId, Outcome outcome) {
        requireNonBlank(marketId, "marketId");
        Objects.requireNonNull(outcome, "outcome must not be null");

        String tokenId = resolveTokenId(marketId, outcome);
        URI uri = URI.create(clobBaseUrl + "/book?token_id=" + encode(tokenId));
        String body = getJson(uri);
        return parser.parseOrderBook(body, marketId, outcome, clock.instant());
    }

    private String resolveTokenId(String marketId, Outcome outcome) {
        TokenPair tokens = tokenCache.get(marketId);
        if (tokens == null) {
            URI uri = URI.create(gammaBaseUrl + "/markets?condition_ids=" + encode(marketId));
            List<PolymarketParser.ParsedMarket> parsed = parser.parseMarkets(getJson(uri));
            for (PolymarketParser.ParsedMarket entry : parsed) {
                cacheTokens(entry);
            }
            tokens = tokenCache.get(marketId);
        }
        if (tokens == null) {
            throw new ClientException("No CLOB token mapping found for market: " + marketId);
        }
        return outcome == Outcome.YES ? tokens.yesTokenId() : tokens.noTokenId();
    }

    private void cacheTokens(PolymarketParser.ParsedMarket entry) {
        if (entry.yesTokenId() != null && entry.noTokenId() != null) {
            tokenCache.put(entry.market().id(), new TokenPair(entry.yesTokenId(), entry.noTokenId()));
        }
    }

    private String getJson(URI uri) {
        HttpTransport.Response response = transport.get(uri);
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new ClientException("HTTP " + response.statusCode() + " from " + uri);
        }
        return response.body();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static void requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    private record TokenPair(String yesTokenId, String noTokenId) {
    }
}

package io.flowaudit.client;

import io.flowaudit.domain.Market;
import io.flowaudit.domain.OrderBookSnapshot;
import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Price;
import io.flowaudit.domain.Trade;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PolymarketClientTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void fetchesMarketsCachesTokensAndFetchesOrderBookWithoutExtraGammaCall() throws IOException {
        String marketsJson = loadFixture("fixtures/polymarket/markets.json");
        String bookJson = loadFixture("fixtures/polymarket/orderbook.json");

        List<URI> requested = new ArrayList<>();
        HttpTransport transport = stubTransport(requested, Map.of(
                "https://gamma.test/markets?limit=10", new HttpTransport.Response(200, marketsJson),
                "https://clob.test/book?token_id=tok-yes-1", new HttpTransport.Response(200, bookJson)
        ));

        PolymarketClient client = new PolymarketClient(
                "https://gamma.test", "https://clob.test", "https://data.test", transport, FIXED_CLOCK);

        List<Market> markets = client.fetchMarkets(10);
        OrderBookSnapshot book = client.fetchOrderBook("0xabc123", Outcome.YES);

        assertEquals(2, markets.size());
        assertEquals(Price.of("0.48"), book.bestBid().orElseThrow().price());
        assertEquals(2, requested.size());
    }

    @Test
    void resolvesTokenViaGammaWhenMarketNotCached() throws IOException {
        String marketsJson = loadFixture("fixtures/polymarket/markets.json");
        String bookJson = loadFixture("fixtures/polymarket/orderbook.json");

        List<URI> requested = new ArrayList<>();
        HttpTransport transport = stubTransport(requested, Map.of(
                "https://gamma.test/markets?condition_ids=0xabc123", new HttpTransport.Response(200, marketsJson),
                "https://clob.test/book?token_id=tok-no-1", new HttpTransport.Response(200, bookJson)
        ));

        PolymarketClient client = new PolymarketClient(
                "https://gamma.test/", "https://clob.test/", "https://data.test/", transport, FIXED_CLOCK);

        OrderBookSnapshot book = client.fetchOrderBook("0xabc123", Outcome.NO);

        assertEquals(Outcome.NO, book.outcome());
        assertEquals(2, requested.size());
        assertEquals(URI.create("https://clob.test/book?token_id=tok-no-1"), requested.get(1));
    }

    @Test
    void fetchesTradesFromDataApi() throws IOException {
        String tradesJson = loadFixture("fixtures/polymarket/trades.json");

        List<URI> requested = new ArrayList<>();
        HttpTransport transport = stubTransport(requested, Map.of(
                "https://data.test/trades?market=0xabc123&limit=50", new HttpTransport.Response(200, tradesJson)
        ));

        PolymarketClient client = new PolymarketClient(
                "https://gamma.test", "https://clob.test", "https://data.test", transport, FIXED_CLOCK);

        List<Trade> trades = client.fetchTrades("0xabc123", 50);

        assertEquals(2, trades.size());
        assertEquals("0xtx001", trades.get(0).id());
    }

    @Test
    void throwsClientExceptionOnHttpErrorAndUnknownMarket() {
        HttpTransport errorTransport = uri -> new HttpTransport.Response(429, "rate limited");
        PolymarketClient errorClient = new PolymarketClient(
                "https://gamma.test", "https://clob.test", "https://data.test", errorTransport, FIXED_CLOCK);

        assertThrows(ClientException.class, () -> errorClient.fetchMarkets(5));

        HttpTransport emptyGamma = uri -> new HttpTransport.Response(200, "[]");
        PolymarketClient emptyClient = new PolymarketClient(
                "https://gamma.test", "https://clob.test", "https://data.test", emptyGamma, FIXED_CLOCK);

        assertThrows(ClientException.class, () -> emptyClient.fetchOrderBook("0xmissing", Outcome.YES));
    }

    @Test
    void validatesArguments() {
        PolymarketClient client = new PolymarketClient(
                "https://gamma.test", "https://clob.test", "https://data.test",
                uri -> new HttpTransport.Response(200, "[]"), FIXED_CLOCK);

        assertThrows(IllegalArgumentException.class, () -> client.fetchMarkets(0));
        assertThrows(IllegalArgumentException.class, () -> client.fetchTrades(" ", 10));
        assertThrows(IllegalArgumentException.class, () -> client.fetchTrades("0xabc", -1));
        assertThrows(NullPointerException.class, () -> client.fetchOrderBook("0xabc", null));
    }

    private static HttpTransport stubTransport(List<URI> requested, Map<String, HttpTransport.Response> routes) {
        return uri -> {
            requested.add(uri);
            HttpTransport.Response response = routes.get(uri.toString());
            if (response == null) {
                return new HttpTransport.Response(404, "not found: " + uri);
            }
            return response;
        };
    }

    private static String loadFixture(String path) throws IOException {
        try (InputStream in = PolymarketClientTest.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing test fixture: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

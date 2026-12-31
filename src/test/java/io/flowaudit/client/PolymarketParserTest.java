package io.flowaudit.client;

import io.flowaudit.domain.MarketStatus;
import io.flowaudit.domain.OrderBookSnapshot;
import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Price;
import io.flowaudit.domain.Side;
import io.flowaudit.domain.Trade;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PolymarketParserTest {

    private final PolymarketParser parser = new PolymarketParser();

    @Test
    void parsesMarketsIncludingStringifiedAndArrayTokenIds() throws IOException {
        String json = loadFixture("fixtures/polymarket/markets.json");

        List<PolymarketParser.ParsedMarket> parsed = parser.parseMarkets(json);

        assertEquals(2, parsed.size());

        PolymarketParser.ParsedMarket first = parsed.get(0);
        assertEquals("0xabc123", first.market().id());
        assertEquals("polymarket", first.market().venue());
        assertEquals(MarketStatus.OPEN, first.market().status());
        assertEquals("tok-yes-1", first.yesTokenId());
        assertEquals("tok-no-1", first.noTokenId());

        PolymarketParser.ParsedMarket second = parsed.get(1);
        assertEquals("0xdef456", second.market().id());
        assertEquals(MarketStatus.RESOLVED, second.market().status());
        assertEquals("tok-yes-2", second.yesTokenId());
        assertEquals("tok-no-2", second.noTokenId());
    }

    @Test
    void parsesTradesWithEpochSecondsAndIsoTimestamps() throws IOException {
        String json = loadFixture("fixtures/polymarket/trades.json");

        List<Trade> trades = parser.parseTrades(json, "fallback-mkt");

        assertEquals(2, trades.size());

        Trade t1 = trades.get(0);
        assertEquals("0xtx001", t1.id());
        assertEquals("0xabc123", t1.marketId());
        assertEquals(Outcome.YES, t1.outcome());
        assertEquals(Side.BUY, t1.side());
        assertEquals(Price.of("0.62"), t1.price());
        assertEquals(0, new BigDecimal("150.5").compareTo(t1.size()));
        assertEquals(Instant.ofEpochSecond(1766224800L), t1.timestamp());

        Trade t2 = trades.get(1);
        assertEquals("trade-2", t2.id());
        assertEquals(Outcome.NO, t2.outcome());
        assertEquals(Side.SELL, t2.side());
        assertEquals(Instant.parse("2026-12-20T10:05:00Z"), t2.timestamp());
    }

    @Test
    void normalizesOrderBookSortingDuplicatePricesAndZeroSizes() throws IOException {
        String json = loadFixture("fixtures/polymarket/orderbook.json");
        Instant fallback = Instant.parse("2026-12-20T12:00:00Z");

        OrderBookSnapshot book = parser.parseOrderBook(json, "0xabc123", Outcome.YES, fallback);

        assertEquals("0xabc123", book.marketId());
        assertEquals(Outcome.YES, book.outcome());
        assertEquals(Instant.ofEpochMilli(1766224800000L), book.timestamp());

        // bids: 0.48 (70 + 30 = 100), 0.45 (50); 0.40 with size 0 should be dropped
        assertEquals(2, book.bids().size());
        assertEquals(Price.of("0.48"), book.bids().get(0).price());
        assertEquals(0, new BigDecimal("100").compareTo(book.bids().get(0).size()));
        assertEquals(Price.of("0.45"), book.bids().get(1).price());

        // asks: sorted ascending -> 0.52 then 0.55
        assertEquals(2, book.asks().size());
        assertEquals(Price.of("0.52"), book.asks().get(0).price());
        assertEquals(Price.of("0.55"), book.asks().get(1).price());
        assertEquals(0, new BigDecimal("0.04").compareTo(book.spread().orElseThrow()));
    }

    @Test
    void rejectsMalformedJsonAndMissingFields() {
        assertThrows(ClientException.class, () -> parser.parseMarkets("{not json"));
        assertThrows(ClientException.class, () -> parser.parseMarkets("{}"));
        assertThrows(ClientException.class, () -> parser.parseTrades("[{\"id\":\"1\"}]", "mkt-1"));
        assertThrows(ClientException.class, () -> parser.parseOrderBook("[]", "mkt-1", Outcome.YES, Instant.EPOCH));
    }

    private static String loadFixture(String path) throws IOException {
        try (InputStream in = PolymarketParserTest.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing test fixture: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

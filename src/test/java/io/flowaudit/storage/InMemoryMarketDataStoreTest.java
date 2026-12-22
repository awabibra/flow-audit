package io.flowaudit.storage;

import io.flowaudit.domain.Market;
import io.flowaudit.domain.MarketStatus;
import io.flowaudit.domain.OrderBookLevel;
import io.flowaudit.domain.OrderBookSnapshot;
import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Price;
import io.flowaudit.domain.Side;
import io.flowaudit.domain.Trade;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryMarketDataStoreTest {

    private static final Instant T1 = Instant.parse("2026-12-20T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-20T10:05:00Z");

    @Test
    void savesUpdatesAndListsMarkets() {
        MarketDataStore store = new InMemoryMarketDataStore();
        Market open = new Market("mkt-1", "polymarket", "Will X happen?", MarketStatus.OPEN);
        Market closed = new Market("mkt-1", "polymarket", "Will X happen?", MarketStatus.CLOSED);

        assertTrue(store.findMarket("mkt-1").isEmpty());

        store.saveMarket(open);
        assertEquals(Optional.of(open), store.findMarket("mkt-1"));

        store.saveMarket(closed);
        assertEquals(Optional.of(closed), store.findMarket("mkt-1"));
        assertEquals(List.of(closed), store.listMarkets());
    }

    @Test
    void deduplicatesTradesByIdAndSortsByTimestamp() {
        MarketDataStore store = new InMemoryMarketDataStore();
        Trade later = new Trade("t-2", "mkt-1", Outcome.YES, Side.BUY, Price.of("0.55"), BigDecimal.TEN, T2);
        Trade earlier = new Trade("t-1", "mkt-1", Outcome.YES, Side.SELL, Price.of("0.50"), BigDecimal.ONE, T1);
        Trade otherMarket = new Trade("t-3", "mkt-2", Outcome.NO, Side.BUY, Price.of("0.30"), BigDecimal.ONE, T1);

        store.saveTrades(List.of(later, earlier, later, otherMarket));

        assertEquals(List.of(earlier, later), store.findTrades("mkt-1"));
        assertEquals(List.of(otherMarket), store.findTrades("mkt-2"));
        assertTrue(store.findTrades("missing").isEmpty());
    }

    @Test
    void storesOrderBookSnapshotsPerMarketAndOutcomeInTimeOrder() {
        MarketDataStore store = new InMemoryMarketDataStore();
        OrderBookSnapshot yesLater = snapshot("mkt-1", Outcome.YES, "0.60", T2);
        OrderBookSnapshot yesEarlier = snapshot("mkt-1", Outcome.YES, "0.58", T1);
        OrderBookSnapshot noSnapshot = snapshot("mkt-1", Outcome.NO, "0.42", T1);

        store.saveOrderBookSnapshot(yesLater);
        store.saveOrderBookSnapshot(noSnapshot);
        store.saveOrderBookSnapshot(yesEarlier);

        assertEquals(List.of(yesEarlier, yesLater), store.findOrderBookSnapshots("mkt-1", Outcome.YES));
        assertEquals(List.of(noSnapshot), store.findOrderBookSnapshots("mkt-1", Outcome.NO));
        assertTrue(store.findOrderBookSnapshots("mkt-2", Outcome.YES).isEmpty());
    }

    @Test
    void rejectsNullInputs() {
        MarketDataStore store = new InMemoryMarketDataStore();

        assertThrows(NullPointerException.class, () -> store.saveMarket(null));
        assertThrows(NullPointerException.class, () -> store.findMarket(null));
        assertThrows(NullPointerException.class, () -> store.saveTrades(null));
        assertThrows(NullPointerException.class, () -> store.findTrades(null));
        assertThrows(NullPointerException.class, () -> store.saveOrderBookSnapshot(null));
        assertThrows(NullPointerException.class, () -> store.findOrderBookSnapshots(null, Outcome.YES));
        assertThrows(NullPointerException.class, () -> store.findOrderBookSnapshots("mkt-1", null));
    }

    private static OrderBookSnapshot snapshot(String marketId, Outcome outcome, String bid, Instant time) {
        return new OrderBookSnapshot(
                marketId,
                outcome,
                List.of(new OrderBookLevel(Price.of(bid), BigDecimal.TEN)),
                List.of(),
                time
        );
    }
}

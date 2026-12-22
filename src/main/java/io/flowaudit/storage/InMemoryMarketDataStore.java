package io.flowaudit.storage;

import io.flowaudit.domain.Market;
import io.flowaudit.domain.OrderBookSnapshot;
import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Trade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class InMemoryMarketDataStore implements MarketDataStore {

    private final Map<String, Market> markets = new LinkedHashMap<>();
    private final Map<String, Map<String, Trade>> tradesByMarket = new HashMap<>();
    private final Map<BookKey, List<OrderBookSnapshot>> snapshots = new HashMap<>();

    @Override
    public void saveMarket(Market market) {
        Objects.requireNonNull(market, "market must not be null");
        markets.put(market.id(), market);
    }

    @Override
    public Optional<Market> findMarket(String marketId) {
        Objects.requireNonNull(marketId, "marketId must not be null");
        return Optional.ofNullable(markets.get(marketId));
    }

    @Override
    public List<Market> listMarkets() {
        return List.copyOf(markets.values());
    }

    @Override
    public void saveTrades(List<Trade> trades) {
        List<Trade> copy = List.copyOf(Objects.requireNonNull(trades, "trades must not be null"));
        for (Trade trade : copy) {
            tradesByMarket
                    .computeIfAbsent(trade.marketId(), k -> new LinkedHashMap<>())
                    .put(trade.id(), trade);
        }
    }

    @Override
    public List<Trade> findTrades(String marketId) {
        Objects.requireNonNull(marketId, "marketId must not be null");
        Map<String, Trade> marketTrades = tradesByMarket.get(marketId);
        if (marketTrades == null) {
            return List.of();
        }
        return marketTrades.values().stream()
                .sorted(Comparator.comparing(Trade::timestamp).thenComparing(Trade::id))
                .toList();
    }

    @Override
    public void saveOrderBookSnapshot(OrderBookSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot must not be null");
        BookKey key = new BookKey(snapshot.marketId(), snapshot.outcome());
        snapshots.computeIfAbsent(key, k -> new ArrayList<>()).add(snapshot);
    }

    @Override
    public List<OrderBookSnapshot> findOrderBookSnapshots(String marketId, Outcome outcome) {
        Objects.requireNonNull(marketId, "marketId must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");
        List<OrderBookSnapshot> bookSnapshots = snapshots.get(new BookKey(marketId, outcome));
        if (bookSnapshots == null) {
            return List.of();
        }
        return bookSnapshots.stream()
                .sorted(Comparator.comparing(OrderBookSnapshot::timestamp))
                .toList();
    }

    private record BookKey(String marketId, Outcome outcome) {
    }
}

package io.flowaudit.storage;

import io.flowaudit.domain.Market;
import io.flowaudit.domain.OrderBookSnapshot;
import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Trade;

import java.util.List;
import java.util.Optional;

public interface MarketDataStore {

    void saveMarket(Market market);

    Optional<Market> findMarket(String marketId);

    List<Market> listMarkets();

    void saveTrades(List<Trade> trades);

    List<Trade> findTrades(String marketId);

    void saveOrderBookSnapshot(OrderBookSnapshot snapshot);

    List<OrderBookSnapshot> findOrderBookSnapshots(String marketId, Outcome outcome);
}

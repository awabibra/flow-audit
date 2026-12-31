package io.flowaudit.client;

import io.flowaudit.domain.Market;
import io.flowaudit.domain.OrderBookSnapshot;
import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Trade;

import java.util.List;

public interface MarketDataClient {

    List<Market> fetchMarkets(int limit);

    List<Trade> fetchTrades(String marketId, int limit);

    OrderBookSnapshot fetchOrderBook(String marketId, Outcome outcome);
}

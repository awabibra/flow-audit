package io.flowaudit.analysis;

import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Price;
import io.flowaudit.domain.Side;
import io.flowaudit.domain.Trade;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeFlowAnalyzerTest {

    private static final Instant T0 = Instant.parse("2026-12-20T10:00:00Z");

    private static Trade trade(String id, Outcome outcome, Side side, String price, String size, Instant time) {
        return new Trade(id, "mkt-1", outcome, side, Price.of(price), new BigDecimal(size), time);
    }

    @Test
    void emptyListGivesEmptySummary() {
        TradeFlowSummary summary = TradeFlowAnalyzer.analyze(List.of());

        assertEquals(TradeFlowSummary.EMPTY, summary);
        assertEquals(0, summary.imbalance().signum());
        assertTrue(summary.vwap().isEmpty());
    }

    @Test
    void sumsBuyAndSellVolume() {
        List<Trade> trades = List.of(
                trade("1", Outcome.YES, Side.BUY, "0.50", "10", T0),
                trade("2", Outcome.YES, Side.BUY, "0.60", "20", T0),
                trade("3", Outcome.YES, Side.SELL, "0.40", "10", T0)
        );

        TradeFlowSummary summary = TradeFlowAnalyzer.analyze(trades);

        assertEquals(3, summary.tradeCount());
        assertEquals(0, new BigDecimal("30").compareTo(summary.buyVolume()));
        assertEquals(0, new BigDecimal("10").compareTo(summary.sellVolume()));
        assertEquals(0, new BigDecimal("20").compareTo(summary.netVolume()));
        assertEquals(0, new BigDecimal("40").compareTo(summary.totalVolume()));
    }

    @Test
    void computesImbalance() {
        // 30 buy vs 10 sell -> (30 - 10) / 40 = 0.5
        List<Trade> trades = List.of(
                trade("1", Outcome.YES, Side.BUY, "0.50", "30", T0),
                trade("2", Outcome.YES, Side.SELL, "0.50", "10", T0)
        );

        assertEquals(0, new BigDecimal("0.5").compareTo(TradeFlowAnalyzer.analyze(trades).imbalance()));
    }

    @Test
    void imbalanceIsOneForOnlyBuysAndMinusOneForOnlySells() {
        List<Trade> buys = List.of(trade("1", Outcome.YES, Side.BUY, "0.50", "5", T0));
        List<Trade> sells = List.of(trade("2", Outcome.YES, Side.SELL, "0.50", "5", T0));

        assertEquals(0, BigDecimal.ONE.compareTo(TradeFlowAnalyzer.analyze(buys).imbalance()));
        assertEquals(0, BigDecimal.ONE.negate().compareTo(TradeFlowAnalyzer.analyze(sells).imbalance()));
    }

    @Test
    void computesVwap() {
        // (0.50 * 10 + 0.80 * 30) / 40 = 29 / 40 = 0.725
        List<Trade> trades = List.of(
                trade("1", Outcome.YES, Side.BUY, "0.50", "10", T0),
                trade("2", Outcome.YES, Side.SELL, "0.80", "30", T0)
        );

        assertEquals(Price.of("0.725"), TradeFlowAnalyzer.analyze(trades).vwap().orElseThrow());
    }

    @Test
    void canFilterByOutcome() {
        List<Trade> trades = List.of(
                trade("1", Outcome.YES, Side.BUY, "0.60", "10", T0),
                trade("2", Outcome.NO, Side.SELL, "0.40", "50", T0)
        );

        TradeFlowSummary yes = TradeFlowAnalyzer.analyze(trades, Outcome.YES);
        TradeFlowSummary no = TradeFlowAnalyzer.analyze(trades, Outcome.NO);

        assertEquals(1, yes.tradeCount());
        assertEquals(0, new BigDecimal("10").compareTo(yes.buyVolume()));
        assertEquals(1, no.tradeCount());
        assertEquals(0, new BigDecimal("50").compareTo(no.sellVolume()));
    }

    @Test
    void groupsTradesIntoTimeWindows() {
        List<Trade> trades = List.of(
                trade("1", Outcome.YES, Side.BUY, "0.50", "10", T0.plusSeconds(30)),
                trade("2", Outcome.YES, Side.SELL, "0.50", "5", T0.plusSeconds(200)),
                trade("3", Outcome.YES, Side.BUY, "0.55", "7", T0.plusSeconds(400))
        );

        Map<Instant, TradeFlowSummary> windows = TradeFlowAnalyzer.analyzeByWindow(trades, Duration.ofMinutes(5));

        assertEquals(2, windows.size());
        assertEquals(2, windows.get(T0).tradeCount());
        assertEquals(1, windows.get(T0.plus(Duration.ofMinutes(5))).tradeCount());
        // should be in time order
        assertEquals(List.of(T0, T0.plus(Duration.ofMinutes(5))), List.copyOf(windows.keySet()));
    }

    @Test
    void rejectsBadArguments() {
        assertThrows(NullPointerException.class, () -> TradeFlowAnalyzer.analyze(null));
        assertThrows(NullPointerException.class, () -> TradeFlowAnalyzer.analyze(List.of(), null));
        assertThrows(IllegalArgumentException.class, () -> TradeFlowAnalyzer.analyzeByWindow(List.of(), Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> TradeFlowAnalyzer.analyzeByWindow(List.of(), Duration.ofMinutes(-1)));
        assertThrows(IllegalArgumentException.class,
                () -> new TradeFlowSummary(-1, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
    }
}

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnomalyDetectorTest {

    private static final Instant T0 = Instant.parse("2026-12-20T10:00:00Z");

    private static Trade trade(String id, String size, Instant time) {
        return new Trade(id, "mkt-1", Outcome.YES, Side.BUY, Price.of("0.50"), new BigDecimal(size), time);
    }

    @Test
    void detectsLargeTradesAboveMedianMultiple() {
        // sizes: 10, 12, 10, 100 -> sorted: 10, 10, 12, 100 -> median = 11, 3x = 33
        List<Trade> trades = List.of(
                trade("t-1", "10", T0),
                trade("t-2", "12", T0.plusSeconds(10)),
                trade("t-3", "100", T0.plusSeconds(20)),
                trade("t-4", "10", T0.plusSeconds(30))
        );

        List<AnomalyFlag> flags = AnomalyDetector.detectLargeTrades(trades, new BigDecimal("3"));

        assertEquals(1, flags.size());
        AnomalyFlag flag = flags.getFirst();
        assertEquals(AnomalyType.LARGE_TRADE, flag.type());
        assertEquals(T0.plusSeconds(20), flag.timestamp());
        assertEquals(0, new BigDecimal("100").compareTo(flag.observedValue()));
        assertEquals(0, new BigDecimal("33").compareTo(flag.threshold()));
        assertTrue(flag.detail().contains("t-3"));
    }

    @Test
    void noLargeTradeFlagsWhenSizesAreSteadyOrTooFew() {
        assertTrue(AnomalyDetector.detectLargeTrades(List.of(), new BigDecimal("3")).isEmpty());
        assertTrue(AnomalyDetector.detectLargeTrades(List.of(trade("t-1", "500", T0)), new BigDecimal("2")).isEmpty());

        List<Trade> steady = List.of(
                trade("t-1", "10", T0),
                trade("t-2", "15", T0.plusSeconds(5)),
                trade("t-3", "20", T0.plusSeconds(10))
        );
        assertTrue(AnomalyDetector.detectLargeTrades(steady, new BigDecimal("2")).isEmpty());
    }

    @Test
    void detectsVolumeSpikesAcrossTimeWindows() {
        // 3 windows of 5 min: volumes 20, 150, 25 -> median = 25, 3x = 75 -> middle window spikes
        List<Trade> trades = List.of(
                trade("t-1", "10", T0.plusSeconds(10)),
                trade("t-2", "10", T0.plusSeconds(40)),
                trade("t-3", "80", T0.plus(Duration.ofMinutes(5)).plusSeconds(5)),
                trade("t-4", "70", T0.plus(Duration.ofMinutes(5)).plusSeconds(30)),
                trade("t-5", "25", T0.plus(Duration.ofMinutes(10)).plusSeconds(15))
        );

        List<AnomalyFlag> flags = AnomalyDetector.detectVolumeSpikes(
                trades, Duration.ofMinutes(5), new BigDecimal("3"));

        assertEquals(1, flags.size());
        AnomalyFlag flag = flags.getFirst();
        assertEquals(AnomalyType.VOLUME_SPIKE, flag.type());
        assertEquals(T0.plus(Duration.ofMinutes(5)), flag.timestamp());
        assertEquals(0, new BigDecimal("150").compareTo(flag.observedValue()));
        assertEquals(0, new BigDecimal("75").compareTo(flag.threshold()));
    }

    @Test
    void noVolumeSpikesWhenSingleWindow() {
        List<Trade> singleWindow = List.of(
                trade("t-1", "10", T0.plusSeconds(5)),
                trade("t-2", "500", T0.plusSeconds(10))
        );

        assertTrue(AnomalyDetector.detectVolumeSpikes(
                singleWindow, Duration.ofMinutes(5), new BigDecimal("2")).isEmpty());
    }

    @Test
    void rejectsBadArguments() {
        assertThrows(NullPointerException.class,
                () -> AnomalyDetector.detectLargeTrades(null, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> AnomalyDetector.detectLargeTrades(List.of(), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> AnomalyDetector.detectVolumeSpikes(List.of(), Duration.ofMinutes(5), new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class,
                () -> AnomalyDetector.detectVolumeSpikes(List.of(), Duration.ZERO, BigDecimal.ONE));
    }
}

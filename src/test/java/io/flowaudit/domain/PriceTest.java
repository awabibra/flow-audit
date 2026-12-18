package io.flowaudit.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceTest {

    @Test
    void normalizesTrailingZerosForEquality() {
        assertEquals(Price.of("0.5"), Price.of("0.50"));
        assertEquals(Price.ZERO, Price.of("0.000"));
        assertEquals(Price.ONE, Price.of("1.00"));
    }

    @Test
    void computesComplementAndCompares() {
        assertEquals(Price.of("0.37"), Price.of("0.63").complement());
        assertEquals(Price.ZERO, Price.ONE.complement());
        assertTrue(Price.of("0.4").compareTo(Price.of("0.45")) < 0);
        assertEquals("0.0000001", Price.of("0.0000001").toString());
    }

    @Test
    void rejectsNullAndOutOfRangeValues() {
        assertThrows(NullPointerException.class, () -> new Price(null));
        assertThrows(NullPointerException.class, () -> Price.of(null));
        assertThrows(IllegalArgumentException.class, () -> new Price(new BigDecimal("-0.01")));
        assertThrows(IllegalArgumentException.class, () -> Price.of("1.001"));
    }
}

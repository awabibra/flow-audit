package io.flowaudit.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.flowaudit.domain.Market;
import io.flowaudit.domain.MarketStatus;
import io.flowaudit.domain.OrderBookLevel;
import io.flowaudit.domain.OrderBookSnapshot;
import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Price;
import io.flowaudit.domain.Side;
import io.flowaudit.domain.Trade;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Maps Polymarket's public Gamma / Data / CLOB JSON payloads into domain types.
 */
final class PolymarketParser {

    static final String VENUE = "polymarket";
    private static final long EPOCH_MILLIS_THRESHOLD = 1_000_000_000_000L;

    private final ObjectMapper mapper;

    PolymarketParser() {
        this(new ObjectMapper());
    }

    PolymarketParser(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    record ParsedMarket(Market market, String yesTokenId, String noTokenId) {
    }

    List<ParsedMarket> parseMarkets(String json) {
        JsonNode root = readTree(json);
        if (!root.isArray()) {
            throw new ClientException("Expected JSON array for Polymarket markets");
        }

        List<ParsedMarket> result = new ArrayList<>();
        for (JsonNode node : root) {
            String id = firstNonBlank(node, "conditionId", "id");
            String question = requiredText(node, "question");
            MarketStatus status = parseStatus(node);
            String[] tokens = parseClobTokenIds(node.get("clobTokenIds"));

            Market market = new Market(id, VENUE, question, status);
            result.add(new ParsedMarket(market, tokens[0], tokens[1]));
        }
        return List.copyOf(result);
    }

    List<Trade> parseTrades(String json, String fallbackMarketId) {
        JsonNode root = readTree(json);
        if (!root.isArray()) {
            throw new ClientException("Expected JSON array for Polymarket trades");
        }

        List<Trade> trades = new ArrayList<>();
        for (JsonNode node : root) {
            String id = firstNonBlank(node, "id", "transactionHash");
            String marketId = optionalFirstNonBlank(node, "conditionId", "market");
            if (marketId == null) {
                marketId = fallbackMarketId;
            }
            Outcome outcome = parseOutcome(requiredText(node, "outcome"));
            Side side = parseSide(requiredText(node, "side"));
            Price price = Price.of(requiredText(node, "price"));
            BigDecimal size = new BigDecimal(requiredText(node, "size"));
            Instant timestamp = parseTimestamp(node.get("timestamp"));

            trades.add(new Trade(id, marketId, outcome, side, price, size, timestamp));
        }
        return List.copyOf(trades);
    }

    OrderBookSnapshot parseOrderBook(String json, String marketId, Outcome outcome, Instant fallbackTimestamp) {
        JsonNode root = readTree(json);
        if (!root.isObject()) {
            throw new ClientException("Expected JSON object for Polymarket order book");
        }

        // Polymarket doesn't always guarantee strict sort order or exclude zero-size levels,
        // so normalize both sides into TreeMaps before building the snapshot.
        List<OrderBookLevel> bids = parseLevels(root.get("bids"), Comparator.reverseOrder());
        List<OrderBookLevel> asks = parseLevels(root.get("asks"), Comparator.naturalOrder());

        JsonNode tsNode = root.get("timestamp");
        Instant timestamp = (tsNode == null || tsNode.isNull() || tsNode.asText().isBlank())
                ? fallbackTimestamp
                : parseTimestamp(tsNode);

        return new OrderBookSnapshot(marketId, outcome, bids, asks, timestamp);
    }

    private List<OrderBookLevel> parseLevels(JsonNode arrayNode, Comparator<Price> order) {
        if (arrayNode == null || arrayNode.isNull()) {
            return List.of();
        }
        if (!arrayNode.isArray()) {
            throw new ClientException("Expected JSON array for order book side");
        }

        Map<Price, BigDecimal> aggregated = new TreeMap<>(order);
        for (JsonNode level : arrayNode) {
            Price price = Price.of(requiredText(level, "price"));
            BigDecimal size = new BigDecimal(requiredText(level, "size"));
            if (size.signum() <= 0) {
                continue;
            }
            aggregated.merge(price, size, BigDecimal::add);
        }

        List<OrderBookLevel> levels = new ArrayList<>(aggregated.size());
        for (Map.Entry<Price, BigDecimal> entry : aggregated.entrySet()) {
            levels.add(new OrderBookLevel(entry.getKey(), entry.getValue()));
        }
        return levels;
    }

    private String[] parseClobTokenIds(JsonNode node) {
        if (node == null || node.isNull()) {
            return new String[]{null, null};
        }
        // Gamma API frequently returns clobTokenIds as a JSON-encoded string like "[\"123\",\"456\"]"
        JsonNode array = node.isTextual() ? readTree(node.asText()) : node;
        if (!array.isArray() || array.size() < 2) {
            return new String[]{null, null};
        }
        return new String[]{array.get(0).asText(), array.get(1).asText()};
    }

    private static MarketStatus parseStatus(JsonNode node) {
        if (node.path("resolved").asBoolean(false)
                || "resolved".equalsIgnoreCase(node.path("umaResolutionStatus").asText(""))) {
            return MarketStatus.RESOLVED;
        }
        if (node.path("closed").asBoolean(false)) {
            return MarketStatus.CLOSED;
        }
        return node.path("active").asBoolean(true) ? MarketStatus.OPEN : MarketStatus.CLOSED;
    }

    private static Outcome parseOutcome(String raw) {
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "YES" -> Outcome.YES;
            case "NO" -> Outcome.NO;
            default -> throw new ClientException("Unsupported outcome value: " + raw);
        };
    }

    private static Side parseSide(String raw) {
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "BUY" -> Side.BUY;
            case "SELL" -> Side.SELL;
            default -> throw new ClientException("Unsupported side value: " + raw);
        };
    }

    static Instant parseTimestamp(JsonNode node) {
        if (node == null || node.isNull()) {
            throw new ClientException("Missing required field: timestamp");
        }
        if (node.isNumber()) {
            long value = node.asLong();
            return value >= EPOCH_MILLIS_THRESHOLD
                    ? Instant.ofEpochMilli(value)
                    : Instant.ofEpochSecond(value);
        }
        String text = node.asText().trim();
        if (text.isEmpty()) {
            throw new ClientException("Blank timestamp");
        }
        if (text.chars().allMatch(Character::isDigit)) {
            long value = Long.parseLong(text);
            return value >= EPOCH_MILLIS_THRESHOLD
                    ? Instant.ofEpochMilli(value)
                    : Instant.ofEpochSecond(value);
        }
        try {
            return Instant.parse(text);
        } catch (RuntimeException e) {
            throw new ClientException("Unparseable timestamp: " + text, e);
        }
    }

    private JsonNode readTree(String json) {
        if (json == null || json.isBlank()) {
            throw new ClientException("Empty JSON payload");
        }
        try {
            return mapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new ClientException("Failed to parse JSON payload", e);
        }
    }

    private static String requiredText(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull() || child.asText().isBlank()) {
            throw new ClientException("Missing required field: " + field);
        }
        return child.asText();
    }

    private static String firstNonBlank(JsonNode node, String... fields) {
        String found = optionalFirstNonBlank(node, fields);
        if (found == null) {
            throw new ClientException("Missing required field: " + String.join(" or ", fields));
        }
        return found;
    }

    private static String optionalFirstNonBlank(JsonNode node, String... fields) {
        for (String field : fields) {
            JsonNode child = node.get(field);
            if (child != null && !child.isNull() && !child.asText().isBlank()) {
                return child.asText();
            }
        }
        return null;
    }
}

# flow-audit

Event-market microstructure and trade-flow forensics engine in Java.

## Status

Work in progress. Done so far:

- [x] Domain model (markets, trades, order books)
- [x] In-memory storage
- [x] Trade flow metrics (buy/sell volume, order flow imbalance, VWAP, time windows)
- [x] Order book depth imbalance
- [x] Order book spread stats (avg / max spread)
- [x] Anomaly detection (volume spikes, large trades)
- [x] Venue API client (Polymarket Gamma / Data / CLOB)
- [ ] Persistent storage
- [ ] CLI

## Prerequisites

- Java 25+
- Maven 3.9+

## Build & Test

```bash
mvn test
```

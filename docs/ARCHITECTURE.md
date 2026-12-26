# Architecture

## Package Boundaries

- `io.flowaudit.domain`: Core domain types, invariants, and value objects.
- `io.flowaudit.client`: External venue connectors and market data ingestion adapters.
- `io.flowaudit.analysis`: Microstructure metrics and trade-flow forensics computations.
- `io.flowaudit.storage`: Persistence interfaces and local storage implementations.
- `io.flowaudit.cli`: Command-line entry point, argument parsing, and output formatting.

## Architectural Decision Records (ADRs)

### ADR-001: Immutable domain records and `BigDecimal`

Core types in `io.flowaudit.domain` are modeled as Java records with invariant checks in compact constructors so they stay immutable and independent of any specific venue's wire format. Prices and sizes use `BigDecimal` instead of `double` to avoid floating-point rounding errors in notional values, spreads, and midpoints.

### ADR-002: Trade side means aggressor side

For trade-flow metrics, `Trade.side()` is treated as the side of the aggressor (the order that crossed the spread). So `BUY` counts as buying pressure and `SELL` as selling pressure. Order flow imbalance is `(buy - sell) / (buy + sell)` and VWAP is `sum(price * size) / sum(size)`. Both return a neutral value / empty result when there is no volume instead of dividing by zero. TODO: check what each venue actually reports as side once the clients exist.

# Architecture

## Package Boundaries

- `io.flowaudit.domain`: Core domain types, invariants, and value objects.
- `io.flowaudit.client`: External venue connectors and market data ingestion adapters.
- `io.flowaudit.analysis`: Microstructure metrics and trade-flow forensics computations.
- `io.flowaudit.storage`: Persistence interfaces and local storage implementations.
- `io.flowaudit.cli`: Command-line entry point, argument parsing, and output formatting.

## Architectural Decision Records (ADRs)

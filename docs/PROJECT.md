# Project record

## Objective

Review dbt projects from files: layering, missing tests and docs, incremental config, SELECT *, costly joins. Offline static check of models and schema.yml

## Scope

- In scope: the public API documented in [README.md](../README.md), documented and tested.
- Out of scope: anything that needs dependencies or I/O without an accepted ADR.

## Timeline

| Date | Event |
|---|---|
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric | Value |
|---|---|
| Tokens (input / output) | 493913 / 224329 |
| Hours (human) | pending measurement |
| Cost (USD) | 1.4147 |

## Factory run sk075 (measured from API usage)

| Date (UTC) | Phase | Model | Batch | Input | Output | Cache write | Cache read | Cost (USD) |
|---|---|---|---|---|---|---|---|---|
| 2026-12-03 | generation | claude-sonnet-5-5 | yes | 4338 | 128000 | 6514 | 0 | 0.6574 |
| 2026-12-03 | generation | claude-sonnet-5-5 | yes | 4338 | 67569 | 0 | 6514 | 0.3425 |
| 2026-12-03 | fix-1 | claude-sonnet-5-5 | no | 8 | 5330 | 18200 | 78022 | 0.1066 |
| 2026-12-03 | fix-2 | claude-sonnet-5-5 | no | 6 | 442 | 8321 | 45744 | 0.0298 |
| 2026-12-03 | fix-3 | claude-sonnet-5-5 | no | 8 | 1075 | 16208 | 76556 | 0.0589 |
| 2026-12-03 | fix-4 | claude-sonnet-5-5 | no | 8 | 1565 | 9955 | 63081 | 0.0469 |
| 2026-12-03 | audit | claude-sonnet-5-5 | no | 16 | 6183 | 32829 | 185153 | 0.1624 |
| 2026-12-03 | docs | claude-haiku-5-5 | no | 30121 | 14165 | 0 | 0 | 0.0101 |

Total: $1.4147. Prices: Anthropic list prices. Providers serve the current version of each model id, so the date tells which version answered; versions, launch stages and price sources per line are in the factory's model register (docs/MODELS.md).

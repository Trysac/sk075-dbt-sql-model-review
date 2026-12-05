---
name: dbt-sql-model-review
description: "Review dbt projects from files: layering, missing tests and docs, incremental config, SELECT *, costly joins. Offline static check of models and schema.yml. Use when reviewing dbt models or schema.yml before a merge."
metadata:
  version: "1.0.0"
---

# dbt SQL model review (Lite)

Offline, read-only review of a dbt project folder. It never runs dbt, never connects to a warehouse and uses no network. Use it on your own code only.

## When to use

- Files `models/*.sql` or `schema.yml` are in scope.
- The user says "review my dbt model" or "this query is expensive".
- A new incremental model appears.

## When NOT to use

- Running dbt or the warehouse: the review is static and never executes models.
- OLTP schema and index design: use schema-index-design-review.
- Query plans from the warehouse: use the warehouse profiler; this review reads model files.
- Defining which events to track: use analytics-tracking-plan.
- Warehouse cost commitments: use finops-savings-plan.

## Agent flow

1. Read `dbt_project.yml`, `models/` and the schema `.yml` files.
2. Run `sh scripts/review.sh DIR` (DIR holds `models/`). Findings print as `file:line: RULE message`; exit 0 none, 1 findings, 2 usage error.
3. Go through the findings layer by layer (staging, then marts).
4. Propose the missing tests (`unique`, `not_null`) and descriptions.
5. Report the result as a short Markdown list.

The Lite scripts cover SK075-R01 (no tests), SK075-R04 (SELECT * outside staging) and SK075-R07 (no description). Use `references/checklist.md` to review the other points by hand.

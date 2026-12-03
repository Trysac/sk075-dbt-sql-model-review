# Static, line-based dbt review without YAML or SQL parser dependencies

Status: accepted (generated, pending human review)

## Context

The tool must review dbt projects offline and deterministically, using only the standard library, and must never run dbt, SQL or Jinja.

## Decision

Read models/*.sql and schema files as text. A small indentation-based reader extracts models, descriptions, columns and tests from schema files; SQL is checked with regular expressions after comments are blanked while line numbers are preserved. Layers come from folder names (staging, marts). Findings are sorted by file, line, rule and message, so output is byte-identical across runs. File size and file count are capped and failures raise typed errors with stable codes.

## Consequences

No dependencies and fast, reproducible results. The checks are heuristics: unusual YAML forms, Jinja-generated SQL and configuration outside the SQL file can cause false positives or negatives, which docs/rules.md states for each rule.

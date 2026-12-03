# Usage

`dbtrev` is the command line of this library (`sbt "run ..."` runs it from a checkout).

## Commands

- `dbtrev scan DIR [--format json|md]` reviews the dbt project in `DIR`. `DIR` must contain a `models/` folder; every `.sql` model and every `.yml`/`.yaml` schema file below it is read.
- `dbtrev rules [--format json|md]` prints the rule catalogue.

## Flags

- `--format json` (default) prints one JSON line `{"count":N,"findings":[{"file","line","rule","severity","message"}]}`.
- `--format md` (also `--format=md`) prints a Markdown report with a table.

## Exit codes

- `0` no findings.
- `1` at least one finding.
- `2` usage error: unknown command or flag, wrong number of arguments, a missing directory or `models/` folder, a file that cannot be read as UTF-8, a file above 1 MiB, or more than 10000 files.

Errors go to standard error as `dbtrev: message [code]`, where `code` is `usage_error` or `input_limit`.

## Guarantees

Findings are sorted by file, line, rule and message; paths are relative to `DIR` and use `/`. Two runs on the same input give byte-identical output. The tool reads no environment variable, uses no network and never executes the analysed code.

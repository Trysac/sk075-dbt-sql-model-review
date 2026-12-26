# dbt-sql-model-review

Offline static review of dbt projects: layering, missing tests and docs,
incremental config, `SELECT *` and costly joins. It reads `models/*.sql` and
schema files only: it never runs dbt, never connects to a warehouse and never
touches the network. Output is deterministic JSON or Markdown.

The repository also holds an agent skill (`skill/dbt-sql-model-review/`, free
Lite version with sh/awk checks for R01, R04 and R07 that run without the CLI).

## Install

Requires a JDK 21 and sbt.

```
sbt compile
```

In this document `dbtrev` stands for `sbt "run ..."` (the `Main` object of
package `io.github.trysac.dbt_sql_model_review`).

## Use it in an agent

To use it in an agent, copy the folder `skill/dbt-sql-model-review/` to where it looks for skills (Claude Code: `~/.claude/skills/`), start a new session and ask for the task ("Review these dbt models.") or call `/dbt-sql-model-review`.

## Usage

```
dbtrev scan DIR [--format json|md]
dbtrev rules [--format json|md]
```

`DIR` is the dbt project folder and must contain `models/`. Example run on the
clean fixture project (JSON is the default format):

```
$ dbtrev scan src/test/resources/fixtures/clean
{"count":0,"findings":[]}
```

Rules (details in `docs/rules.md`):

- SK075-R01 model without any test in schema.yml
- SK075-R02 key without unique/not_null
- SK075-R03 mart that references source() directly
- SK075-R04 SELECT * in a non-staging model
- SK075-R05 incremental without unique_key or is_incremental() filter
- SK075-R06 join without condition or CROSS JOIN
- SK075-R07 model without description

See `docs/usage.md` for all flags.

## Exit codes

| Code | Meaning |
|---|---|
| 0 | no findings |
| 1 | findings reported |
| 2 | usage error (bad flag, missing directory, unreadable or oversized file) |

## License

MIT.

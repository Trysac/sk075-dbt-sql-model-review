# Rules

All checks are static heuristics on text. Jinja is not evaluated; comments in SQL are ignored. A model is a `.sql` file below `models/`; its layer comes from its folder (`staging`, `marts`, anything else).

## SK075-R01

**What:** a model has no test at all in any schema file (or is missing from them).
**Why:** untested models break silently.
**Fix:** add `unique` and `not_null` on the key and other tests in `schema.yml`.
**Caveat:** tests declared in other ways (singular tests, generic tests in packages outside `tests:`/`data_tests:`) are not seen.

## SK075-R02

**What:** a key column (`id`, or `<model name without layer prefix>_id`, singular or plural) lacks `unique` or `not_null`.
**Why:** keys must identify rows.
**Fix:** add both tests to the key column.
**Caveat:** only columns documented in the schema file are checked; key names are guessed from the model name.

## SK075-R03

**What:** a model in a `marts` folder calls `source()`.
**Why:** it skips the staging layer.
**Fix:** read the source in a staging model and use `ref()` in the mart.
**Caveat:** `source(` is searched as text.

## SK075-R04

**What:** `SELECT *` (also `SELECT DISTINCT t.*`) in a model outside `staging`.
**Why:** it scans every column and breaks when upstream columns change.
**Fix:** list the columns.
**Caveat:** `count(*)` is not flagged; stars after a comma are not checked.

## SK075-R05

**What:** `materialized='incremental'` in the SQL file without `unique_key=` or without `is_incremental()`.
**Why:** without a key rows duplicate; without the filter every run scans the whole table.
**Fix:** add `unique_key` and an `{% if is_incremental() %}` filter.
**Caveat:** configuration set only in `dbt_project.yml` or schema files is not seen.

## SK075-R06

**What:** `CROSS JOIN`, or a `JOIN` with no `ON` or `USING` before the next join or the end of the file.
**Why:** a join without a condition multiplies rows and cost.
**Fix:** add the join condition.
**Caveat:** `NATURAL JOIN` is accepted; an `on` word anywhere after the last join hides the finding.

## SK075-R07

**What:** a model has no description in a schema file, or is not listed in one.
**Why:** documentation is how others find and trust a model.
**Fix:** add `description:` to the model.
**Caveat:** descriptions in doc blocks count when the value is non-empty.

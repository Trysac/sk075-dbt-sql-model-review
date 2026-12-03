# Manual checklist

- Every model has at least one test; keys have `unique` and `not_null` (SK075-R01, R02).
- Marts read staging models with `ref()`, not `source()` (R03).
- No `SELECT *` outside staging (R04).
- Incremental models set `unique_key` and filter with `is_incremental()` (R05).
- No `CROSS JOIN`; every join has `ON` or `USING` (R06).
- Every model has a description in schema.yml (R07).

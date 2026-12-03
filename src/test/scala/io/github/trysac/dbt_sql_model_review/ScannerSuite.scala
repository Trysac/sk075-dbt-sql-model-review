package io.github.trysac.dbt_sql_model_review

import java.nio.file.{Files, Paths}

import TestProjects.*

/** One positive and one negative case per rule, parser cases and error paths. */
class ScannerSuite extends munit.FunSuite {

  private val okYml = yml(
    "version: 2",
    "models:",
    "  - name: m",
    "    description: \"A model\"",
    "    columns:",
    "      - name: id",
    "        tests:",
    "          - unique",
    "          - not_null",
  )

  private def ruleIds(files: (String, String)*): List[String] =
    Scanner.scan(project(files*)).map(_.rule)

  test("R01 positive: model without any test") {
    assert(ruleIds("models/marts/m.sql" -> "select 1 as x").contains("SK075-R01"))
  }

  test("R01 negative: model with column tests") {
    assert(
      !ruleIds("models/marts/m.sql" -> "select 1 as id", "models/schema.yml" -> okYml).contains(
        "SK075-R01",
      ),
    )
  }

  test("R01 negative: model-level data_tests") {
    val y = yml(
      "models:",
      "  - name: m",
      "    description: d",
      "    data_tests:",
      "      - dbt_utils.unique_combination_of_columns",
    )
    assert(!ruleIds("models/m.sql" -> "select 1", "models/schema.yaml" -> y).contains("SK075-R01"))
  }

  test("R02 positive: key column without unique") {
    val y = yml(
      "version: 2",
      "models:",
      "  - name: m",
      "    description: d",
      "    columns:",
      "      - name: id",
      "        tests:",
      "          - not_null",
    )
    val f = Scanner
      .scan(project("models/m.sql" -> "select 1 as id", "models/schema.yml" -> y))
      .filter(_.rule == "SK075-R02")
    assertEquals(f.map(x => (x.file, x.line)), List(("models/schema.yml", 6)))
    assert(f.head.message.contains("unique"))
    assertEquals(f.head.severity, "error")
  }

  test("R02 positive: key named after a singularised staging model") {
    val y = yml(
      "models:",
      "  - name: stg_orders",
      "    description: d",
      "    columns:",
      "      - name: order_id",
      "        tests: [not_null]",
    )
    assert(
      ruleIds("models/staging/stg_orders.sql" -> "select 1", "models/staging/s.yml" -> y).contains(
        "SK075-R02",
      ),
    )
  }

  test("R02 negative: key with unique and not_null") {
    assert(
      !ruleIds("models/m.sql" -> "select 1 as id", "models/schema.yml" -> okYml).contains(
        "SK075-R02",
      ),
    )
  }

  test("R02 negative: inline tests list and non-key columns") {
    val y = yml(
      "models:",
      "  - name: stg_orders",
      "    description: d",
      "    columns:",
      "      - name: order_id",
      "        tests: [unique, not_null]",
      "      - name: customer_id",
      "        tests: [not_null]",
    )
    assert(
      !ruleIds("models/staging/stg_orders.sql" -> "select 1", "models/staging/s.yml" -> y).contains(
        "SK075-R02",
      ),
    )
  }

  test("R03 positive: mart reads source() directly") {
    val f = Scanner.scan(
      project(
        "models/marts/m.sql" -> "select a\nfrom {{ source('s', 't') }}",
        "models/schema.yml" -> okYml,
      ),
    )
    assertEquals(f.filter(_.rule == "SK075-R03").map(_.line), List(2))
  }

  test("R03 negative: staging may use source() and marts may use ref()") {
    assert(
      !ruleIds(
        "models/staging/m.sql" -> "select a from {{ source('s', 't') }}",
        "models/schema.yml" -> okYml,
      ).contains("SK075-R03"),
    )
    assert(
      !ruleIds(
        "models/marts/m.sql" -> "select a from {{ ref('stg_t') }}",
        "models/schema.yml" -> okYml,
      ).contains("SK075-R03"),
    )
  }

  test("R04 positive: SELECT * in a mart and in a model outside layers") {
    assert(
      ruleIds("models/marts/m.sql" -> "select * from {{ ref('x') }}", "models/schema.yml" -> okYml)
        .contains("SK075-R04"),
    )
    assert(
      ruleIds("models/m.sql" -> "SELECT DISTINCT t.* from t", "models/schema.yml" -> okYml)
        .contains("SK075-R04"),
    )
  }

  test("R04 negative: staging, count(*), comments and explicit columns") {
    assert(
      !ruleIds("models/staging/m.sql" -> "select * from t", "models/schema.yml" -> okYml).contains(
        "SK075-R04",
      ),
    )
    assert(
      !ruleIds("models/marts/m.sql" -> "select count(*) as n from t", "models/schema.yml" -> okYml)
        .contains("SK075-R04"),
    )
    assert(
      !ruleIds(
        "models/marts/m.sql" -> "-- select * from t\n/* select * */ select a from t",
        "models/schema.yml" -> okYml,
      ).contains("SK075-R04"),
    )
  }

  test("R05 positive: incremental without unique_key and without filter") {
    val f = Scanner.scan(
      project(
        "models/marts/m.sql" -> "{{ config(materialized='incremental') }}\nselect 1 as id",
        "models/schema.yml" -> okYml,
      ),
    )
    assertEquals(f.filter(_.rule == "SK075-R05").length, 2)
  }

  test("R05 positive: unique_key present but filter missing") {
    val sql = "{{ config(materialized=\"incremental\", unique_key='id') }}\nselect 1 as id"
    val f = Scanner
      .scan(project("models/m.sql" -> sql, "models/schema.yml" -> okYml))
      .filter(_.rule == "SK075-R05")
    assertEquals(f.length, 1)
    assert(f.head.message.contains("is_incremental"))
  }

  test("R05 negative: complete incremental model and plain table") {
    val sql =
      "{{ config(materialized='incremental', unique_key='id') }}\nselect 1 as id\n{% if is_incremental() %}where id > 0{% endif %}"
    assert(!ruleIds("models/m.sql" -> sql, "models/schema.yml" -> okYml).contains("SK075-R05"))
    assert(
      !ruleIds(
        "models/m.sql" -> "{{ config(materialized='table') }}\nselect 1 as id",
        "models/schema.yml" -> okYml,
      ).contains("SK075-R05"),
    )
  }

  test("R06 positive: CROSS JOIN and join without condition") {
    assert(
      ruleIds("models/m.sql" -> "select 1 from a cross join b", "models/schema.yml" -> okYml)
        .contains("SK075-R06"),
    )
    assert(
      ruleIds(
        "models/m.sql" -> "select 1 from a join b where a.x = 1",
        "models/schema.yml" -> okYml,
      ).contains("SK075-R06"),
    )
  }

  test("R06 positive: only the second join lacks a condition") {
    val sql = "select 1\nfrom a\njoin b on a.i = b.i\nleft join c\nwhere 1 = 1"
    val f = Scanner
      .scan(project("models/m.sql" -> sql, "models/schema.yml" -> okYml))
      .filter(_.rule == "SK075-R06")
    assertEquals(f.map(_.line), List(4))
  }

  test("R06 negative: ON, USING and NATURAL joins") {
    assert(
      !ruleIds(
        "models/m.sql" -> "select 1 from a join b on a.i = b.i",
        "models/schema.yml" -> okYml,
      ).contains("SK075-R06"),
    )
    assert(
      !ruleIds(
        "models/m.sql" -> "select 1 from a inner join b using (i)",
        "models/schema.yml" -> okYml,
      ).contains("SK075-R06"),
    )
    assert(
      !ruleIds("models/m.sql" -> "select 1 from a natural join b", "models/schema.yml" -> okYml)
        .contains("SK075-R06"),
    )
    assert(
      !ruleIds("models/m.sql" -> "select 1 from a", "models/schema.yml" -> okYml).contains(
        "SK075-R06",
      ),
    )
  }

  test("R07 positive: model absent from schema, empty and missing description") {
    assert(ruleIds("models/m.sql" -> "select 1").contains("SK075-R07"))
    val empty = yml("models:", "  - name: m", "    description: ''", "    data_tests: [unique]")
    val f = Scanner
      .scan(project("models/m.sql" -> "select 1", "models/schema.yml" -> empty))
      .filter(_.rule == "SK075-R07")
    assertEquals(f.map(x => (x.file, x.line)), List(("models/schema.yml", 2)))
    val missing = yml("models:", "  - name: m", "    data_tests: [unique]")
    assert(
      ruleIds("models/m.sql" -> "select 1", "models/schema.yml" -> missing).contains("SK075-R07"),
    )
  }

  test("R07 negative: described model") {
    assert(
      !ruleIds("models/m.sql" -> "select 1", "models/schema.yml" -> okYml).contains("SK075-R07"),
    )
  }

  test("parser reads models, columns and nested test lists") {
    val text = yml(
      "version: 2",
      "sources:",
      "  - name: raw",
      "models:",
      "  - name: a",
      "    description: >",
      "      Long text",
      "    data_tests:",
      "      - dbt_utils.unique_combination_of_columns:",
      "          combination_of_columns: [x, y]",
      "    columns:",
      "      - name: order_id",
      "        description: \"key\" # comment",
      "        tests:",
      "          - unique",
      "          - accepted_values:",
      "              values:",
      "                - one",
      "      - name: other",
      "        tests: [not_null, \"unique\"]",
      "  - name: b",
      "    columns: []",
    )
    val docs = SchemaParser.parse(text, "s.yml")
    assertEquals(docs.map(_.name), List("a", "b"))
    assert(docs.head.hasDescription)
    assertEquals(docs.head.tests, Set("dbt_utils.unique_combination_of_columns"))
    assertEquals(docs.head.columns.map(_.name), List("order_id", "other"))
    assertEquals(docs.head.columns.head.tests, Set("unique", "accepted_values"))
    assertEquals(docs.head.columns(1).tests, Set("not_null", "unique"))
    assert(!docs(1).hasDescription)
    assertEquals(docs(1).columns, Nil)
  }

  test("parser returns nothing for a file without models") {
    assertEquals(SchemaParser.parse("version: 2\nsources:\n  - name: raw\n", "s.yml"), Nil)
  }

  test("Rules.finding rejects an unknown rule id") {
    intercept[UsageException](Rules.finding("X", "f", 1, "m"))
  }

  test("scan rejects a missing directory, a project without models/ and unreadable files") {
    val e = intercept[UsageException](Scanner.scan(Paths.get("no-such-dir-for-dbtrev")))
    assertEquals(e.code, "usage_error")
    intercept[UsageException](Scanner.scan(project("notes.txt" -> "x")))
    val dir = project("models/m.sql" -> "select 1")
    Files.write(dir.resolve("models/bad.sql"), Array(0xff.toByte, 0xfe.toByte, 0xfd.toByte))
    intercept[UsageException](Scanner.scan(dir))
  }

  test("scan rejects a file above the size limit") {
    val dir = project("models/m.sql" -> "select 1")
    Files.write(dir.resolve("models/big.sql"), new Array[Byte](Scanner.MaxFileBytes.toInt + 1))
    val e = intercept[InputLimitException](Scanner.scan(dir))
    assertEquals(e.code, "input_limit")
  }

  test("output is identical across 2 runs") {
    val dir = Paths.get("src/test/resources/fixtures/bad")
    assertEquals(Render.json(Scanner.scan(dir)), Render.json(Scanner.scan(dir)))
  }
}

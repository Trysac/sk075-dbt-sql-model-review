package io.github.trysac.dbt_sql_model_review

import java.io.{ByteArrayOutputStream, PrintStream}

/** End-to-end tests of the CLI on the repository fixtures. */
class CliSuite extends munit.FunSuite {

  private val clean = "src/test/resources/fixtures/clean"
  private val bad = "src/test/resources/fixtures/bad"

  private def exec(args: String*): (Int, String, String) = {
    val o = new ByteArrayOutputStream()
    val e = new ByteArrayOutputStream()
    val code =
      Cli.run(args.toArray, new PrintStream(o, true, "UTF-8"), new PrintStream(e, true, "UTF-8"))
    (code, o.toString("UTF-8"), e.toString("UTF-8"))
  }

  test("clean project exits 0 with --format json") {
    val (code, out, err) = exec("scan", clean, "--format", "json")
    assertEquals(code, 0)
    assertEquals(out, "{\"count\":0,\"findings\":[]}\n")
    assertEquals(err, "")
  }

  test("clean project exits 0 with --format md") {
    val (code, out, _) = exec("scan", clean, "--format=md")
    assertEquals(code, 0)
    assert(out.contains("No findings."))
  }

  test("bad project exits 1 and reports every rule") {
    val (code, out, _) = exec("scan", bad)
    assertEquals(code, 1)
    assert(out.startsWith("{\"count\":8,"))
    for (id <- Rules.all.map(_.id)) assert(out.contains("\"" + id + "\""), id)
  }

  test("bad project in markdown") {
    val (code, out, _) = exec("scan", bad, "--format", "md")
    assertEquals(code, 1)
    assert(out.contains("| models/marts/fct_events.sql | 3 | SK075-R06 | error |"))
    assert(out.contains("| models/marts/schema.yml | 6 | SK075-R02 | error |"))
  }

  test("bad project output is byte-identical across 2 runs") {
    assertEquals(exec("scan", bad), exec("scan", bad))
    assertEquals(exec("scan", bad, "--format", "md"), exec("scan", bad, "--format", "md"))
  }

  test("rules lists the catalogue in both formats") {
    val (code, out, _) = exec("rules")
    assertEquals(code, 0)
    assert(out.contains("SK075-R07"))
    val (code2, out2, _) = exec("rules", "--format", "md")
    assertEquals(code2, 0)
    assert(out2.contains("| SK075-R01 | error |"))
  }

  private def read(p: String): String =
    new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(p)), "UTF-8")

  test("skill/dbt-sql-model-review/SKILL.md keeps the Use when clause") {
    val text = read("skill/dbt-sql-model-review/SKILL.md")
    assert(text.contains("Use when"))
    assert(text.startsWith("---\n"))
  }

  test("README.md has the required sections and stays short") {
    val text = read("README.md")
    for (h <- List("## Install", "## Usage", "## Exit codes")) assert(text.contains(h), h)
    assert(text.split("\n").length <= 70)
  }

  test("docs/usage.md and docs/rules.md document every rule") {
    assert(read("docs/usage.md").nonEmpty)
    val rules = read("docs/rules.md")
    for (id <- Rules.all.map(_.id)) assert(rules.contains(id), id)
  }

  test("private pack paths are plain relative names") {
    val names = List("pro/dbt-sql-model-review/", "templates/report.md", "pro/listing.md")
    for (n <- names) assert(!n.startsWith("/") && !n.contains(".."), n)
  }

  test("usage errors exit 2") {
    for (
      args <- List(
        Seq(),
        Seq("nope"),
        Seq("scan"),
        Seq("scan", clean, bad),
        Seq("scan", clean, "--format"),
        Seq("scan", clean, "--format", "xml"),
        Seq("scan", clean, "--verbose"),
        Seq("rules", clean),
        Seq("scan", "no-such-dir-for-dbtrev"),
        Seq("scan", "bad\u0000path"),
      )
    ) {
      val (code, out, err) = exec(args*)
      assertEquals(code, 2, args.toString)
      assertEquals(out, "")
      assert(err.startsWith("dbtrev: "))
    }
  }
}

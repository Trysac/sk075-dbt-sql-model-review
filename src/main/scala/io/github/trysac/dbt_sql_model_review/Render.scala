package io.github.trysac.dbt_sql_model_review

/** Deterministic renderers of findings and rules (JSON and Markdown). */
object Render {

  /** Renders findings as one JSON line `{"count":N,"findings":[...]}` ending with a newline. */
  def json(findings: List[Finding]): String = {
    val items = findings.map { f =>
      s"""{"file":${jsonString(f.file)},"line":${f.line},"rule":${jsonString(
          f.rule,
        )},"severity":${jsonString(
          f.severity,
        )},"message":${jsonString(f.message)}}"""
    }
    s"""{"count":${findings.length},"findings":[${items.mkString(",")}]}""" + "\n"
  }

  /** Renders findings as a Markdown report. */
  def markdown(findings: List[Finding]): String =
    if (findings.isEmpty) "# dbt model review\n\nNo findings.\n"
    else {
      val rows = findings.map(f =>
        s"| ${cell(f.file)} | ${f.line} | ${f.rule} | ${f.severity} | ${cell(f.message)} |",
      )
      "# dbt model review\n\n" + s"${findings.length} finding(s).\n\n" +
        "| File | Line | Rule | Severity | Message |\n|---|---|---|---|---|\n" + rows.mkString(
          "\n",
        ) + "\n"
    }

  /** Renders the rule catalogue as JSON. */
  def rulesJson(rules: List[Rule]): String = {
    val items = rules.map(r =>
      s"""{"id":${jsonString(r.id)},"severity":${jsonString(r.severity)},"title":${jsonString(
          r.title,
        )}}""",
    )
    s"""{"rules":[${items.mkString(",")}]}""" + "\n"
  }

  /** Renders the rule catalogue as a Markdown table. */
  def rulesMarkdown(rules: List[Rule]): String =
    "| Id | Severity | Title |\n|---|---|---|\n" +
      rules.map(r => s"| ${r.id} | ${r.severity} | ${cell(r.title)} |").mkString("\n") + "\n"

  /** Quotes and escapes `s` as a JSON string. */
  def jsonString(s: String): String = {
    val sb = new StringBuilder("\"")
    s.foreach {
      case '"'          => sb.append("\\\"")
      case '\\'         => sb.append("\\\\")
      case '\n'         => sb.append("\\n")
      case '\r'         => sb.append("\\r")
      case '\t'         => sb.append("\\t")
      case c if c < ' ' => sb.append("\\u").append("%04x".format(c.toInt))
      case c            => sb.append(c)
    }
    sb.append('"').toString
  }

  private def cell(s: String): String = s.replace("|", "\\|").replace('\n', ' ').replace('\r', ' ')
}

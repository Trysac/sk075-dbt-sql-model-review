package io.github.trysac.dbt_sql_model_review

/** A review rule: stable id, severity (`error` or `warning`) and a one-line title. */
final case class Rule(id: String, severity: String, title: String)

/** One finding at `file:line`; the path is relative to the scanned directory and uses `/`. */
final case class Finding(file: String, line: Int, rule: String, severity: String, message: String)

/** The rule catalogue. */
object Rules {

  /** All rules in id order. */
  val all: List[Rule] = List(
    Rule("SK075-R01", "error", "Model has no test in schema.yml"),
    Rule("SK075-R02", "error", "Key column lacks unique or not_null"),
    Rule("SK075-R03", "warning", "Mart references source() directly, skipping staging"),
    Rule("SK075-R04", "warning", "SELECT * in a non-staging model"),
    Rule("SK075-R05", "error", "Incremental model lacks unique_key or is_incremental() filter"),
    Rule("SK075-R06", "error", "Join without condition or CROSS JOIN"),
    Rule("SK075-R07", "warning", "Model has no description"),
  )

  /** Builds a finding of rule `id`; the message is capped at 200 characters.
    *
    * @throws UsageException
    *   when `id` is not a known rule
    */
  def finding(id: String, file: String, line: Int, message: String): Finding = {
    val rule = all.find(_.id == id).getOrElse(throw UsageException("unknown rule"))
    Finding(file, line, id, rule.severity, message.take(200))
  }
}

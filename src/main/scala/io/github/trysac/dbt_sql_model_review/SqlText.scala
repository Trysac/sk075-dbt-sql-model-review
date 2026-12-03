package io.github.trysac.dbt_sql_model_review

import java.util.regex.Matcher
import scala.util.matching.Regex

/** Helpers that prepare SQL text for pattern checks. */
object SqlText {

  private val CommentRe: Regex =
    "--[^\\n]*|/\\*(?s:.*?)(?:\\*/|\\z)|\\{#(?s:.*?)(?:#\\}|\\z)".r

  /** Replaces `-- ...`, `/* ... */` and `{# ... #}` comments by spaces, keeping line breaks so line
    * numbers stay valid.
    */
  def stripComments(sql: String): String =
    CommentRe.replaceAllIn(
      sql,
      m => Matcher.quoteReplacement(m.matched.map(c => if (c == '\n') '\n' else ' ')),
    )
}

package io.github.trysac.dbt_sql_model_review

/** The input is empty or holds only whitespace; the message is `input is blank`. */
final class BlankInputException extends IllegalArgumentException("input is blank")

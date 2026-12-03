package io.github.trysac.dbt_sql_model_review

/** Base class of every error raised by this library; `code` is a stable machine-readable
  * identifier.
  */
class DbtrevException(val code: String, message: String) extends IllegalArgumentException(message)

/** Raised on invalid command-line usage or an unreadable project (the CLI exits with 2). */
final class UsageException(message: String) extends DbtrevException("usage_error", message)

/** Raised when an input exceeds a size limit (the CLI exits with 2). */
final class InputLimitException(message: String) extends DbtrevException("input_limit", message)

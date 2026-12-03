package io.github.trysac.dbt_sql_model_review

import java.io.IOException
import java.nio.file.{Files, Path}
import java.util.Locale
import scala.jdk.CollectionConverters.*
import scala.util.Using

/** Static review of a dbt project folder; it reads files only and never runs dbt or SQL. */
object Scanner {

  /** Maximum size in bytes of one model or schema file. */
  val MaxFileBytes: Long = 1048576L

  /** Maximum number of files read below `models/`. */
  val MaxFiles: Int = 10000

  private val SourceRe = """(?i)\bsource\s*\(""".r
  private val SelectStarRe = """(?i)\bselect\s+(?:distinct\s+)?(?:[A-Za-z_]\w*\.)?\*""".r
  private val IncrementalRe = """(?i)materialized\s*=\s*['"]incremental[\x27\x22]""".r
  private val UniqueKeyRe = """(?i)\bunique_key\s*=""".r
  private val IsIncrementalRe = """(?i)\bis_incremental\s*\(\s*\)""".r
  private val JoinRe = """(?i)\b(cross\s+)?join\b""".r
  private val ConditionRe = """(?i)\b(?:on|using)\b""".r

  /** Reviews the dbt project in `dir` (it must contain `models/`) and returns the findings in
    * stable order.
    *
    * @throws UsageException
    *   when `dir` is not a readable project
    * @throws InputLimitException
    *   when a file or the file count exceeds the limits
    */
  def scan(dir: Path): List[Finding] = {
    if (!Files.isDirectory(dir)) throw UsageException("not a directory: " + clip(dir.toString))
    val modelsDir = dir.resolve("models")
    if (!Files.isDirectory(modelsDir)) throw UsageException("no models/ directory in the project")
    val files = listFiles(modelsDir)
    val docs = files.filter(isYaml).flatMap(p => SchemaParser.parse(read(p), rel(dir, p)))
    val byName = docs.reverse.map(d => d.name -> d).toMap
    val findings = files.filter(_.toString.endsWith(".sql")).flatMap { p =>
      val name = p.getFileName.toString.stripSuffix(".sql")
      val dirs = modelsDir.relativize(p).iterator().asScala.map(_.toString).toList.dropRight(1)
      val layer =
        if (dirs.contains("staging")) "staging"
        else if (dirs.contains("marts")) "marts"
        else "other"
      review(name, rel(dir, p), layer, read(p), byName.get(name))
    }
    findings.sortBy(f => (f.file, f.line, f.rule, f.message))
  }

  private def review(
      name: String,
      relPath: String,
      layer: String,
      rawSql: String,
      doc: Option[ModelDoc],
  ): List[Finding] = {
    val sql = SqlText.stripComments(rawSql)
    val n = clip(name)
    r01(n, relPath, doc) ::: r02(name, n, doc) ::: r03(n, relPath, layer, sql) ::: r04(
      n,
      relPath,
      layer,
      sql,
    ) :::
      r05(n, relPath, sql) ::: r06(n, relPath, sql) ::: r07(n, relPath, doc)
  }

  private def r01(n: String, relPath: String, doc: Option[ModelDoc]): List[Finding] =
    if (doc.forall(d => d.tests.isEmpty && d.columns.forall(_.tests.isEmpty)))
      List(Rules.finding("SK075-R01", relPath, 1, s"model $n has no test in schema.yml"))
    else Nil

  private def r02(name: String, n: String, doc: Option[ModelDoc]): List[Finding] =
    doc.toList.flatMap { d =>
      d.columns.filter(c => isKey(name, c.name)).flatMap { c =>
        val missing = List("unique", "not_null").filterNot(c.tests.contains)
        if (missing.isEmpty) Nil
        else
          List(
            Rules.finding(
              "SK075-R02",
              d.file,
              c.line,
              s"key column ${clip(c.name)} of $n lacks ${missing.mkString(" and ")}",
            ),
          )
      }
    }

  private def r03(n: String, relPath: String, layer: String, sql: String): List[Finding] =
    if (layer != "marts") Nil
    else
      SourceRe
        .findFirstMatchIn(sql)
        .toList
        .map(m =>
          Rules.finding(
            "SK075-R03",
            relPath,
            lineOf(sql, m.start),
            s"mart $n references source() directly",
          ),
        )

  private def r04(n: String, relPath: String, layer: String, sql: String): List[Finding] =
    if (layer == "staging") Nil
    else
      SelectStarRe
        .findAllMatchIn(sql)
        .toList
        .map(m =>
          Rules.finding(
            "SK075-R04",
            relPath,
            lineOf(sql, m.start),
            s"SELECT * in non-staging model $n",
          ),
        )

  private def r05(n: String, relPath: String, sql: String): List[Finding] =
    IncrementalRe.findFirstMatchIn(sql).toList.flatMap { m =>
      val line = lineOf(sql, m.start)
      val noKey =
        if (UniqueKeyRe.findFirstIn(sql).isEmpty)
          List(Rules.finding("SK075-R05", relPath, line, s"incremental model $n has no unique_key"))
        else Nil
      val noFilter =
        if (IsIncrementalRe.findFirstIn(sql).isEmpty)
          List(
            Rules.finding(
              "SK075-R05",
              relPath,
              line,
              s"incremental model $n has no is_incremental() filter",
            ),
          )
        else Nil
      noKey ::: noFilter
    }

  private def r06(n: String, relPath: String, sql: String): List[Finding] = {
    val joins = JoinRe.findAllMatchIn(sql).toList
    joins.zipWithIndex.flatMap { case (m, i) =>
      val line = lineOf(sql, m.start)
      if (Option(m.group(1)).isDefined)
        List(Rules.finding("SK075-R06", relPath, line, s"CROSS JOIN in $n"))
      else {
        val end = if (i + 1 < joins.length) joins(i + 1).start else sql.length
        val segment = sql.substring(m.end, end)
        val natural = sql.substring(0, m.start).trim.toLowerCase(Locale.ROOT).endsWith("natural")
        if (natural || ConditionRe.findFirstIn(segment).isDefined) Nil
        else
          List(
            Rules.finding("SK075-R06", relPath, line, s"join without ON or USING condition in $n"),
          )
      }
    }
  }

  private def r07(n: String, relPath: String, doc: Option[ModelDoc]): List[Finding] =
    doc match {
      case None => List(Rules.finding("SK075-R07", relPath, 1, s"model $n has no description"))
      case Some(d) if !d.hasDescription =>
        List(Rules.finding("SK075-R07", d.file, d.line, s"model $n has no description"))
      case _ => Nil
    }

  private def isKey(model: String, column: String): Boolean = {
    val noPrefix = model.replaceFirst("^(stg|dim|fct|int|mart)_", "")
    val base = noPrefix.substring(noPrefix.lastIndexOf("__") + 1).stripPrefix("_")
    val singular = if (base.length > 1 && base.endsWith("s")) base.dropRight(1) else base
    val c = column.toLowerCase(Locale.ROOT)
    c == "id" || c == base + "_id" || c == singular + "_id"
  }

  private def lineOf(text: String, index: Int): Int = 1 + text.substring(0, index).count(_ == '\n')

  private def clip(s: String): String = s.take(80)

  private def isYaml(p: Path): Boolean = {
    val s = p.toString
    s.endsWith(".yml") || s.endsWith(".yaml")
  }

  private def rel(dir: Path, p: Path): String = dir.relativize(p).toString.replace('\\', '/')

  private def listFiles(root: Path): List[Path] = {
    val all =
      try
        Using.resource(Files.walk(root)) { s =>
          s.filter(p => Files.isRegularFile(p)).limit(MaxFiles + 1L).iterator().asScala.toList
        }
      catch {
        case _: IOException => throw UsageException("cannot list the models/ directory")
      }
    if (all.length > MaxFiles) throw InputLimitException(s"more than $MaxFiles files below models/")
    all.filter(p => p.toString.endsWith(".sql") || isYaml(p)).sortBy(_.toString)
  }

  private def read(p: Path): String =
    try {
      if (Files.size(p) > MaxFileBytes)
        throw InputLimitException(
          s"file larger than $MaxFileBytes bytes: " + clip(p.getFileName.toString),
        )
      Files.readString(p)
    } catch {
      case _: IOException =>
        throw UsageException("cannot read file: " + clip(p.getFileName.toString))
    }
}

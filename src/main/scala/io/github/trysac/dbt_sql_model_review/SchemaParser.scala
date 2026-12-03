package io.github.trysac.dbt_sql_model_review

import scala.annotation.tailrec

/** A column documented in a schema file. */
final case class ColumnDoc(name: String, line: Int, tests: Set[String])

/** A model documented in a schema file. */
final case class ModelDoc(
    name: String,
    file: String,
    line: Int,
    hasDescription: Boolean,
    tests: Set[String],
    columns: List[ColumnDoc],
)

/** Minimal line-based reader of the `models:` section of dbt schema files (no YAML library, no
  * Jinja).
  */
object SchemaParser {

  private final case class ColB(name: String, line: Int, indent: Int, tests: List[String])

  private final case class ModelB(
      name: String,
      line: Int,
      indent: Int,
      description: Boolean,
      tests: List[String],
      columns: Vector[ColB],
  )

  /** Parser state; the current model is the last one when `curActive`, the current column the last
    * column of that model when `colActive`.
    */
  private final case class St(
      models: Vector[ModelB],
      inModels: Boolean,
      curActive: Boolean,
      colActive: Boolean,
      testsIndent: Int,
      ownerIsColumn: Boolean,
      listIndent: Int,
  ) {
    def cur: Option[ModelB] = if (curActive) models.lastOption else None

    def col: Option[ColB] = if (colActive) cur.flatMap(_.columns.lastOption) else None

    def updateCur(f: ModelB => ModelB): St =
      if (curActive && models.nonEmpty) copy(models = models.init :+ f(models.last)) else this

    def addTest(name: String): St =
      if (ownerIsColumn)
        updateCur { m =>
          if (colActive && m.columns.nonEmpty)
            m.copy(columns =
              m.columns.init :+ m.columns.last.copy(tests = m.columns.last.tests :+ name),
            )
          else m
        }
      else updateCur(m => m.copy(tests = m.tests :+ name))
  }

  /** Reads the models of one schema file; `file` is only copied into the result. */
  def parse(text: String, file: String): List[ModelDoc] = {
    val init = St(Vector.empty, false, false, false, -1, false, -1)
    val end = text.linesIterator.zipWithIndex.foldLeft(init) { case (st, (raw, idx)) =>
      step(st, stripComment(raw), idx)
    }
    end.models.toList.map { m =>
      ModelDoc(
        m.name,
        file,
        m.line,
        m.description,
        m.tests.toSet,
        m.columns.toList.map(c => ColumnDoc(c.name, c.line, c.tests.toSet)),
      )
    }
  }

  private def step(st: St, line: String, idx: Int): St = {
    val t = line.trim
    val indent = line.length - line.stripLeading().length
    if (t.isEmpty) st
    else if (indent == 0 && !t.startsWith("- "))
      st.copy(
        inModels = t.startsWith("models:"),
        curActive = false,
        colActive = false,
        testsIndent = -1,
      )
    else if (!st.inModels) st
    else {
      val closed =
        st.testsIndent >= 0 &&
          !(indent > st.testsIndent || (indent == st.testsIndent && t.startsWith("- ")))
      val s = if (closed) st.copy(testsIndent = -1) else st
      if (s.testsIndent >= 0) {
        if (t.startsWith("- ")) {
          val li = if (s.listIndent < 0) indent else s.listIndent
          val s2 = s.copy(listIndent = li)
          if (indent == li) s2.addTest(itemName(t)) else s2
        } else s
      } else if (t.startsWith("- name:"))
        newItem(s, unquote(t.stripPrefix("- name:").trim), idx, indent)
      else if (s.cur.isDefined) attribute(s, t, indent)
      else s
    }
  }

  private def newItem(s: St, name: String, idx: Int, indent: Int): St =
    if (s.cur.forall(m => indent <= m.indent))
      s.copy(
        models = s.models :+ ModelB(name, idx + 1, indent, false, Nil, Vector.empty),
        curActive = true,
        colActive = false,
      )
    else {
      val c = ColB(name, idx + 1, indent, Nil)
      s.updateCur(m => m.copy(columns = m.columns :+ c)).copy(colActive = true)
    }

  private def attribute(s: St, t: String, indent: Int): St = {
    val inColumn = s.col.exists(c => indent > c.indent)
    if (t.startsWith("description:")) {
      val v = unquote(t.stripPrefix("description:").trim)
      if (!inColumn) s.updateCur(_.copy(description = v.nonEmpty)) else s
    } else if (t.startsWith("columns:")) s.copy(colActive = false)
    else if (t.startsWith("tests:") || t.startsWith("data_tests:")) {
      val value = t.substring(t.indexOf(':') + 1).trim
      val s2 = s.copy(ownerIsColumn = inColumn)
      if (value.startsWith("["))
        value
          .stripPrefix("[")
          .stripSuffix("]")
          .split(",")
          .map(x => unquote(x.trim))
          .filter(_.nonEmpty)
          .foldLeft(s2)((acc, name) => acc.addTest(name))
      else s2.copy(testsIndent = indent, listIndent = -1)
    } else s
  }

  private def itemName(t: String): String =
    unquote(t.drop(2).trim.takeWhile(_ != ':').trim)

  private def unquote(s: String): String =
    if (s.length >= 2 && (s.head == '"' || s.head == '\'') && s.last == s.head)
      s.substring(1, s.length - 1)
    else s

  private def stripComment(raw: String): String = {
    @tailrec
    def go(i: Int, quote: Char): Int =
      if (i >= raw.length) raw.length
      else {
        val ch = raw.charAt(i)
        if (quote != ' ') go(i + 1, if (ch == quote) ' ' else quote)
        else if (ch == '"' || ch == '\'') go(i + 1, ch)
        else if (ch == '#' && (i == 0 || raw.charAt(i - 1).isWhitespace)) i
        else go(i + 1, quote)
      }
    raw.substring(0, go(0, ' '))
  }
}

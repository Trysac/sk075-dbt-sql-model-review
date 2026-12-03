package io.github.trysac.dbt_sql_model_review

import java.io.PrintStream
import java.nio.file.{InvalidPathException, Path, Paths}
import scala.annotation.tailrec

/** Command-line logic of `dbtrev`; it reads no environment variable and uses no network. */
object Cli {

  private val Usage = "usage: dbtrev scan DIR [--format json|md] | dbtrev rules [--format json|md]"

  /** Runs a command and returns the exit code: 0 no findings, 1 findings, 2 usage error. */
  def run(args: Array[String], out: PrintStream, err: PrintStream): Int =
    try {
      args.toList match {
        case "scan" :: rest =>
          val (paths, format) = options(rest)
          paths match {
            case List(dir) =>
              val findings = Scanner.scan(toPath(dir))
              out.print(if (format == "md") Render.markdown(findings) else Render.json(findings))
              if (findings.isEmpty) 0 else 1
            case _ => throw UsageException("scan expects exactly one DIR")
          }
        case "rules" :: rest =>
          val (paths, format) = options(rest)
          if (paths.nonEmpty) throw UsageException("rules takes no argument")
          out.print(
            if (format == "md") Render.rulesMarkdown(Rules.all) else Render.rulesJson(Rules.all),
          )
          0
        case _ => throw UsageException(Usage)
      }
    } catch {
      case e: DbtrevException =>
        err.println(s"dbtrev: ${e.getMessage} [${e.code}]")
        2
    }

  private def toPath(s: String): Path =
    try Paths.get(s)
    catch {
      case _: InvalidPathException => throw UsageException("invalid path")
    }

  private def checkFormat(value: String): String =
    if (value == "json" || value == "md") value
    else throw UsageException("--format must be json or md")

  private def options(args: List[String]): (List[String], String) = {
    @tailrec def loop(
        rest: List[String],
        paths: List[String],
        format: String,
    ): (List[String], String) =
      rest match {
        case Nil                         => (paths.reverse, format)
        case "--format" :: Nil           => throw UsageException("--format needs a value")
        case "--format" :: value :: tail => loop(tail, paths, checkFormat(value))
        case flag :: tail if flag.startsWith("--format=") =>
          loop(tail, paths, checkFormat(flag.stripPrefix("--format=")))
        case flag :: _ if flag.startsWith("-") =>
          throw UsageException(s"unknown option: ${flag.take(40)}")
        case path :: tail => loop(tail, path :: paths, format)
      }
    loop(args, Nil, "json")
  }
}

/** Process entry point of `dbtrev`. */
object Main {

  /** Runs the CLI on the process streams and exits with its code. */
  def main(args: Array[String]): Unit = sys.exit(Cli.run(args, System.out, System.err))
}

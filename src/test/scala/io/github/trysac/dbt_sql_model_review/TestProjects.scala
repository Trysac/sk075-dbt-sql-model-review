package io.github.trysac.dbt_sql_model_review

import java.nio.file.{Files, Path}

/** Test helpers that build throw-away dbt projects in temporary folders. */
object TestProjects {

  def project(files: (String, String)*): Path = {
    val dir = Files.createTempDirectory("dbtrev")
    dir.toFile.deleteOnExit()
    files.foreach { case (name, content) =>
      val target = dir.resolve(name)
      Files.createDirectories(target.getParent)
      Files.writeString(target, content)
    }
    dir
  }

  def yml(lines: String*): String = lines.mkString("\n") + "\n"
}

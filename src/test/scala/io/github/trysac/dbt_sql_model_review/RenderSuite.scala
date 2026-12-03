package io.github.trysac.dbt_sql_model_review

import org.scalacheck.Prop.forAll

/** Tests and properties of the renderers. */
class RenderSuite extends munit.ScalaCheckSuite {

  test("jsonString escapes quotes, backslashes and control characters") {
    assertEquals(Render.jsonString("a\"b"), "\"a\\\"b\"")
    assertEquals(Render.jsonString("a\\b"), "\"a\\\\b\"")
    assertEquals(Render.jsonString("x\ny\rz\tw"), "\"x\\ny\\rz\\tw\"")
    assertEquals(Render.jsonString(1.toChar.toString), "\"\\u0001\"")
  }

  test("markdown escapes pipes in cells") {
    val out = Render.markdown(List(Finding("a|b.sql", 3, "SK075-R01", "error", "m\nn")))
    assert(out.contains("a\\|b.sql"))
    assert(out.contains("m n"))
  }

  property("jsonString never emits a raw control character") {
    forAll((s: String) => Render.jsonString(s).forall(_ >= ' '))
  }
}

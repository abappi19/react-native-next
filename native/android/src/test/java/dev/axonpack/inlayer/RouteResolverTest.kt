package dev.axonpack.inlayer

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** Runs RouteResolver against the shared fixtures in `spec/fixtures/routes`, like every other port. */
class RouteResolverTest {
  @Test fun next() = check("next.json")

  @Test fun spa() = check("spa.json")

  @Test fun static() = check("static.json")

  private fun check(name: String) {
    val json = JSONObject(javaClass.classLoader!!.getResource("routes/$name")!!.readText())
    val filesJson = json.getJSONArray("files")
    val files = (0 until filesJson.length()).map { filesJson.getString(it) }.toSet()
    val table = parseRouteTable(json.getJSONObject("table").toString())
    val cases = json.getJSONArray("cases")
    for (i in 0 until cases.length()) {
      val case = cases.getJSONObject(i)
      val want = Resolution(case.getString("file"), case.getInt("status"), case.optString("value").ifEmpty { null })
      assertEquals("$name ${case.getString("path")}", want, RouteResolver.resolve(case.getString("path"), table) { it in files })
    }
  }
}

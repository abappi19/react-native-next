package dev.abappi19.reactnativenext

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** Runs RouteResolver against the shared fixtures, like the TypeScript and Swift tests. */
class RouteResolverTest {
  @Test
  fun matchesTheSharedFixtures() {
    val json = JSONObject(javaClass.classLoader!!.getResource("resolve-route.json")!!.readText())
    val filesJson = json.getJSONArray("files")
    val files = (0 until filesJson.length()).map { filesJson.getString(it) }.toSet()
    val table = RouteTable.parse(json.getJSONObject("table"))
    val cases = json.getJSONArray("cases")
    for (i in 0 until cases.length()) {
      val case = cases.getJSONObject(i)
      val want = Resolution(case.getString("file"), case.getInt("status"), case.optString("value").ifEmpty { null })
      assertEquals(case.getString("path"), want, RouteResolver.resolve(case.getString("path"), table) { it in files })
    }
  }
}

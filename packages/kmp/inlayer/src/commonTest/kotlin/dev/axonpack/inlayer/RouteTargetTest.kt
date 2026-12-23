package dev.axonpack.inlayer

import kotlin.test.Test
import kotlin.test.assertEquals

class RouteTargetTest {
    private val origin = "https://inlayer.localhost"
    private val rules =
        listOf(RouteRule(Regex("^/native/"), RouteTarget.Native), RouteRule(Regex("^/docs"), RouteTarget.External))

    @Test
    fun ownOriginIsWebUnlessARuleMatches() {
        assertEquals(RouteTarget.Web to "/items/1", routeTarget("$origin/items/1", origin, rules))
        assertEquals(RouteTarget.Web to "/", routeTarget(origin, origin, rules))
        assertEquals(RouteTarget.Native to "/native/cart", routeTarget("$origin/native/cart", origin, rules))
        assertEquals(RouteTarget.External to "/docs/a", routeTarget("$origin/docs/a", origin, rules))
    }

    @Test
    fun otherOriginsAreExternalUnlessARuleMatches() {
        assertEquals(RouteTarget.External to "https://example.com/", routeTarget("https://example.com/", origin, rules))
        assertEquals(
            RouteTarget.External to "https://inlayer.localhost.evil.com/",
            routeTarget("https://inlayer.localhost.evil.com/", origin, rules),
        )
        assertEquals(RouteTarget.Web to "about:blank", routeTarget("about:blank", origin, rules))
    }
}

package com.android.purebilibili.feature.settings

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AboutDevelopersHoneycombPolicyTest {

    @Test
    fun buildHoneycombNodes_centersClusterAndFillsMirroredOuterGrooves() {
        val developers = List(27) { index ->
            val login = "developer-$index"
            AboutDeveloper(name = login, githubLogin = login)
        }
        val nodes = buildHoneycombNodes(developers)

        assertEquals(developers, nodes.map { it.developer })
        assertEquals(0, nodes.first().ring)
        assertEquals(Offset.Zero, nodes.first().baseUnitOffset)

        val uniqueCoords = nodes.map { it.axial }.toSet()
        assertEquals(nodes.size, uniqueCoords.size)

        val ring1 = nodes.filter { it.ring == 1 }
        assertEquals(6, ring1.size)
        ring1.forEach { node ->
            val dist = hypot(node.baseUnitOffset.x, node.baseUnitOffset.y)
            assertTrue(abs(dist - 1f) < 1e-4f, "Ring 1 node distance should be 1.0, was $dist")
        }

        val ring2 = nodes.filter { it.ring == 2 }
        assertEquals(12, ring2.size)

        val rowSizes = nodes.groupBy { it.axial.r }.toSortedMap().values.map { it.size }
        assertEquals(listOf(2, 5, 4, 5, 4, 5, 2), rowSizes)
        uniqueCoords.forEach { (q, r) ->
            assertTrue(HexAxialCoord(-q - r, r) in uniqueCoords, "Missing left-right mirror for ($q, $r)")
            assertTrue(HexAxialCoord(q + r, -r) in uniqueCoords, "Missing top-bottom mirror for ($q, $r)")
        }
        nodes.filter { it.ring == 3 }.forEach { node ->
            val neighbors = ring2.count { inner ->
                abs((inner.baseUnitOffset - node.baseUnitOffset).getDistance() - 1f) < 1e-4f
            }
            assertEquals(2, neighbors, "Outer avatar should sit between two inner neighbors")
        }
    }

    @Test
    fun resolveHoneycombNodeFrame_linksFisheyeAndOverviewZoomWithoutOverlap() {
        val nodes = buildHoneycombNodes(AboutDevelopers)
        val baseDiameterPx = 100f
        val pitchPx = baseDiameterPx * HONEYCOMB_PITCH_RATIO

        val centerFocused = resolveHoneycombNodeFrame(
            baseUnitOffset = nodes[0].baseUnitOffset,
            panPx = Offset.Zero,
            zoom = 1f,
            pitchPx = pitchPx,
        )
        val ring1Focused = resolveHoneycombNodeFrame(
            baseUnitOffset = nodes[1].baseUnitOffset,
            panPx = Offset.Zero,
            zoom = 1f,
            pitchPx = pitchPx,
        )
        val ring3Focused = resolveHoneycombNodeFrame(
            baseUnitOffset = nodes.last().baseUnitOffset,
            panPx = Offset.Zero,
            zoom = 1f,
            pitchPx = pitchPx,
        )

        assertTrue(centerFocused.scale > ring1Focused.scale * 1.2f)
        assertTrue(ring3Focused.scale < centerFocused.scale * 0.6f)
        assertEquals(1f, centerFocused.alpha)
        assertEquals(1f, ring3Focused.alpha)

        // Overview zoom levels out scale differences.
        val centerOverview = resolveHoneycombNodeFrame(
            baseUnitOffset = nodes[0].baseUnitOffset,
            panPx = Offset.Zero,
            zoom = HONEYCOMB_CARD_MIN_ZOOM,
            pitchPx = pitchPx,
        )
        val ring3Overview = resolveHoneycombNodeFrame(
            baseUnitOffset = nodes.last().baseUnitOffset,
            panPx = Offset.Zero,
            zoom = HONEYCOMB_CARD_MIN_ZOOM,
            pitchPx = pitchPx,
        )
        val focusedSpread = centerFocused.scale - ring3Focused.scale
        val overviewSpread = centerOverview.scale - ring3Overview.scale
        assertTrue(overviewSpread < focusedSpread)

        // Adjacent bubbles stay non-overlapping across card and fullscreen zoom bounds.
        listOf(
            HONEYCOMB_FULLSCREEN_MIN_ZOOM,
            HONEYCOMB_CARD_MIN_ZOOM,
            1f,
            HONEYCOMB_CARD_MAX_ZOOM,
            HONEYCOMB_FULLSCREEN_MAX_ZOOM,
        ).forEach { zoom ->
            val pans = listOf(
                Offset.Zero,
                Offset(0.5f, 0f) * (pitchPx * zoom),
                Offset(1.5f, -0.75f) * (pitchPx * zoom),
            )
            pans.forEach { pan ->
                val frames = nodes.map {
                    resolveHoneycombNodeFrame(
                        baseUnitOffset = it.baseUnitOffset,
                        panPx = pan,
                        zoom = zoom,
                        pitchPx = pitchPx,
                    )
                }
                for (i in frames.indices) {
                    for (j in i + 1 until frames.size) {
                        val dist = hypot(
                            frames[i].offsetX - frames[j].offsetX,
                            frames[i].offsetY - frames[j].offsetY,
                        )
                        val minNonOverlap = (frames[i].scale + frames[j].scale) * (baseDiameterPx * 0.5f)
                        assertTrue(
                            dist >= minNonOverlap,
                            "Nodes $i and $j overlap at zoom=$zoom and pan=$pan",
                        )
                    }
                }
            }
        }
    }

    @Test
    fun mapHoneycombPan_preservesFocusedDeveloperWhenPitchAndZoomChange() {
        val nodes = buildHoneycombNodes(AboutDevelopers)
        val sourcePitch = 42f
        val sourceZoom = 0.72f
        val targetPitch = 76f
        val targetZoom = 0.78f
        val targetIndex = nodes.lastIndex
        val sourcePan = resolveHoneycombPanForNodeCenter(nodes[targetIndex], sourceZoom, sourcePitch)
        val fullscreenPan = mapHoneycombPan(sourcePan, sourcePitch, sourceZoom, targetPitch, targetZoom)

        assertEquals(targetIndex, resolveNearestHoneycombNodeIndex(nodes, fullscreenPan, targetZoom, targetPitch))
        val targetPan = resolveHoneycombPanForNodeCenter(nodes[targetIndex], targetZoom, targetPitch)
        assertTrue((fullscreenPan - targetPan).getDistance() < 0.001f)

        val returnedPan = mapHoneycombPan(fullscreenPan, targetPitch, targetZoom, sourcePitch, sourceZoom)
        assertTrue((returnedPan - sourcePan).getDistance() < 0.001f)
    }

    @Test
    fun panToNodeCenter_makesTargetNodeNearestAndCentered() {
        val nodes = buildHoneycombNodes(AboutDevelopers)
        val pitchPx = 120f
        val zoom = 1.15f
        val targetIndex = 8
        val targetPan = resolveHoneycombPanForNodeCenter(
            node = nodes[targetIndex],
            zoom = zoom,
            pitchPx = pitchPx,
        )

        assertEquals(
            targetIndex,
            resolveNearestHoneycombNodeIndex(
                nodes = nodes,
                panPx = targetPan,
                zoom = zoom,
                pitchPx = pitchPx,
            ),
        )
        val centeredFrame = resolveHoneycombNodeFrame(
            baseUnitOffset = nodes[targetIndex].baseUnitOffset,
            panPx = targetPan,
            zoom = zoom,
            pitchPx = pitchPx,
        )
        assertTrue(centeredFrame.distanceToCenterPx < 0.01f)
    }

    @Test
    fun panBounds_clampAndIncrementalRubberBandBehaveAsExpected() {
        val maxRadius = 200f
        val inside = Offset(60f, -80f)
        assertEquals(inside, clampHoneycombPan(inside, maxRadius))
        assertEquals(inside + Offset(10f, 0f), stepHoneycombRubberBandPan(inside, Offset(10f, 0f), maxRadius))

        val outside = Offset(300f, 400f) // magnitude 500
        val clamped = clampHoneycombPan(outside, maxRadius)
        assertTrue(abs(clamped.getDistance() - maxRadius) < 1e-3f)
        assertTrue(clamped.x > 0f && clamped.y > 0f)

        // Pulling further outside gets damped; pulling back inward stays 1:1.
        val edge = Offset(240f, 0f)
        val outwardStep = Offset(40f, 0f)
        val dampedOutward = stepHoneycombRubberBandPan(edge, outwardStep, maxRadius)
        assertTrue(dampedOutward.x > edge.x)
        assertTrue(dampedOutward.x < edge.x + outwardStep.x)

        val inwardStep = Offset(-40f, 0f)
        val exactInward = stepHoneycombRubberBandPan(edge, inwardStep, maxRadius)
        assertEquals(edge + inwardStep, exactInward)
    }

    @Test
    fun displayMode_listsHoneycombFirstAsDefault() {
        assertEquals(AboutDevelopersDisplayMode.HONEYCOMB, AboutDevelopersDisplayMode.entries.first())
    }
}

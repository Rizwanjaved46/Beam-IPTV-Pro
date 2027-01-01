package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Beam's own nav icon family (Rizwan's concepts, 2026-12-31).
 *
 * One system for every tab: 24dp grid, 2dp stroke, round caps and
 * joins, monochrome. Inactive is the outline drawing; selected is
 * the filled drawing with its cutouts preserved (ticket perforation,
 * home door, gear bore), tinted accent by the
 * caller under the hover lens. No PNGs, no third-party glyphs.
 *
 * Optical sizing: every glyph occupies roughly the same visual
 * weight inside the 24 grid (ticket is wide and short, home tall,
 * live arcs wide), so no tab looks bigger than its neighbours in
 * the uniform 68dp capsule slots.
 */
object BeamNavIcons {

    private val ink = SolidColor(Color.Black)

    private fun icon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    /** 2dp outline stroke, round cap/join — the inactive drawing. */
    private fun ImageVector.Builder.stroke(
        width: Float = 2f,
        block: PathBuilder.() -> Unit
    ) = path(
        fill = null,
        stroke = ink,
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block
    )

    /** Filled drawing; EvenOdd keeps cutouts transparent. */
    private fun ImageVector.Builder.fill(
        block: PathBuilder.() -> Unit
    ) = path(
        fill = ink,
        stroke = null,
        pathFillType = PathFillType.EvenOdd,
        pathBuilder = block
    )

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx + r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx - r, cy)
        close()
    }

    // ---- Home: pitched roof, walls, centred arched door -----------

    val HomeOutline: ImageVector = icon("BeamHomeOutline") {
        stroke {
            // Roof, overhanging the walls slightly like the concept.
            moveTo(4.4f, 11.1f)
            lineTo(12f, 4.3f)
            lineTo(19.6f, 11.1f)
            // Walls inset under the eaves, rounded bottom corners.
            moveTo(6.3f, 9.4f)
            lineTo(6.3f, 18.6f)
            arcTo(1.4f, 1.4f, 0f, false, false, 7.7f, 20f)
            lineTo(16.3f, 20f)
            arcTo(1.4f, 1.4f, 0f, false, false, 17.7f, 18.6f)
            lineTo(17.7f, 9.4f)
            // Arched door, centred, opening at the floor line.
            moveTo(10.2f, 20f)
            lineTo(10.2f, 15.4f)
            arcTo(1.8f, 1.8f, 0f, false, true, 13.8f, 15.4f)
            lineTo(13.8f, 20f)
        }
    }

    val HomeFilled: ImageVector = icon("BeamHomeFilled") {
        fill {
            // House silhouette; door punched out via EvenOdd.
            moveTo(12f, 3.7f)
            lineTo(19.9f, 10.7f)
            lineTo(18.4f, 10.7f)
            lineTo(18.4f, 18.8f)
            arcTo(1.4f, 1.4f, 0f, false, true, 17f, 20.2f)
            lineTo(7f, 20.2f)
            arcTo(1.4f, 1.4f, 0f, false, true, 5.6f, 18.8f)
            lineTo(5.6f, 10.7f)
            lineTo(4.1f, 10.7f)
            close()
            // Arched door cutout.
            moveTo(10.1f, 20.2f)
            lineTo(10.1f, 15.3f)
            arcTo(1.9f, 1.9f, 0f, false, true, 13.9f, 15.3f)
            lineTo(13.9f, 20.2f)
            close()
        }
    }

    // ---- Live TV: solid core, symmetrical concentric arcs ---------

    private fun PathBuilder.liveArcs() {
        // Inner arcs, radius 4.6, +/-52 degrees.
        moveTo(14.83f, 8.37f)
        arcTo(4.6f, 4.6f, 0f, false, true, 14.83f, 15.63f)
        moveTo(9.17f, 8.37f)
        arcTo(4.6f, 4.6f, 0f, false, false, 9.17f, 15.63f)
        // Outer arcs, radius 7.8, +/-52 degrees.
        moveTo(16.8f, 5.85f)
        arcTo(7.8f, 7.8f, 0f, false, true, 16.8f, 18.15f)
        moveTo(7.2f, 5.85f)
        arcTo(7.8f, 7.8f, 0f, false, false, 7.2f, 18.15f)
    }

    val LiveOutline: ImageVector = icon("BeamLiveOutline") {
        stroke { liveArcs() }
        fill { circle(12f, 12f, 2.1f) }
    }

    val LiveFilled: ImageVector = icon("BeamLiveFilled") {
        // Selected: arcs thicken and the core grows — the filled
        // state of a broadcast glyph.
        stroke(width = 2.7f) { liveArcs() }
        fill { circle(12f, 12f, 2.6f) }
    }

    // ---- Movies: cinema ticket ------------------------------------

    private fun PathBuilder.ticketOutline() {
        moveTo(5f, 7f)
        lineTo(19f, 7f)
        arcTo(2f, 2f, 0f, false, true, 21f, 9f)
        lineTo(21f, 10f)
        // Right semicircular cutout, bowing into the ticket.
        arcTo(2f, 2f, 0f, false, false, 21f, 14f)
        lineTo(21f, 15f)
        arcTo(2f, 2f, 0f, false, true, 19f, 17f)
        lineTo(5f, 17f)
        arcTo(2f, 2f, 0f, false, true, 3f, 15f)
        lineTo(3f, 14f)
        // Left semicircular cutout.
        arcTo(2f, 2f, 0f, false, false, 3f, 10f)
        lineTo(3f, 9f)
        arcTo(2f, 2f, 0f, false, true, 5f, 7f)
        close()
    }

    val MoviesOutline: ImageVector = icon("BeamMoviesOutline") {
        stroke {
            ticketOutline()
            // Perforation: dashed line right of centre.
            moveTo(16f, 8.6f); lineTo(16f, 10.1f)
            moveTo(16f, 11.25f); lineTo(16f, 12.75f)
            moveTo(16f, 13.9f); lineTo(16f, 15.4f)
        }
    }

    val MoviesFilled: ImageVector = icon("BeamMoviesFilled") {
        fill {
            ticketOutline()
            // Perforation dashes punched out of the fill.
            moveTo(15.3f, 8.6f); lineTo(16.7f, 8.6f)
            lineTo(16.7f, 10.1f); lineTo(15.3f, 10.1f); close()
            moveTo(15.3f, 11.25f); lineTo(16.7f, 11.25f)
            lineTo(16.7f, 12.75f); lineTo(15.3f, 12.75f); close()
            moveTo(15.3f, 13.9f); lineTo(16.7f, 13.9f)
            lineTo(16.7f, 15.4f); lineTo(15.3f, 15.4f); close()
        }
    }

    // ---- Favorites: star ------------------------------------------

    private fun PathBuilder.star() {
        moveTo(12f, 4.1f)
        lineTo(14.03f, 9.61f)
        lineTo(19.89f, 9.84f)
        lineTo(15.28f, 13.47f)
        lineTo(16.88f, 19.11f)
        lineTo(12f, 15.85f)
        lineTo(7.12f, 19.11f)
        lineTo(8.72f, 13.47f)
        lineTo(4.11f, 9.84f)
        lineTo(9.97f, 9.61f)
        close()
    }

    val FavoritesOutline: ImageVector = icon("BeamFavoritesOutline") {
        stroke { star() }
    }

    val FavoritesFilled: ImageVector = icon("BeamFavoritesFilled") {
        fill { star() }
    }

    // ---- Refresh: circular arrow ----------------------------------

    val Refresh: ImageVector = icon("BeamRefresh") {
        stroke {
            // Open arc, gap at top-right where the arrowhead sits.
            moveTo(18.9f, 8.6f)
            arcTo(7.4f, 7.4f, 0f, true, false, 17.6f, 16.9f)
            // Arrowhead pointing back into the arc.
            moveTo(19.6f, 4.6f)
            lineTo(18.9f, 8.6f)
            lineTo(15.1f, 7.4f)
        }
    }

    // ---- Settings: gear -------------------------------------------

    private fun PathBuilder.gear() {
        moveTo(10.62f, 5.99f)
        lineTo(10.9f, 4.16f); lineTo(13.1f, 4.16f); lineTo(13.38f, 5.99f)
        lineTo(15.26f, 6.77f); lineTo(16.76f, 5.68f)
        lineTo(18.32f, 7.24f); lineTo(17.23f, 8.74f)
        lineTo(18.01f, 10.62f); lineTo(19.84f, 10.9f)
        lineTo(19.84f, 13.1f); lineTo(18.01f, 13.38f)
        lineTo(17.23f, 15.26f); lineTo(18.32f, 16.76f)
        lineTo(16.76f, 18.32f); lineTo(15.26f, 17.23f)
        lineTo(13.38f, 18.01f); lineTo(13.1f, 19.84f)
        lineTo(10.9f, 19.84f); lineTo(10.62f, 18.01f)
        lineTo(8.74f, 17.23f); lineTo(7.24f, 18.32f)
        lineTo(5.68f, 16.76f); lineTo(6.77f, 15.26f)
        lineTo(5.99f, 13.38f); lineTo(4.16f, 13.1f)
        lineTo(4.16f, 10.9f); lineTo(5.99f, 10.62f)
        lineTo(6.77f, 8.74f); lineTo(5.68f, 7.24f)
        lineTo(7.24f, 5.68f); lineTo(8.74f, 6.77f)
        close()
    }

    val SettingsOutline: ImageVector = icon("BeamSettingsOutline") {
        stroke {
            gear()
            circle(12f, 12f, 3.1f)
        }
    }

    val SettingsFilled: ImageVector = icon("BeamSettingsFilled") {
        fill {
            gear()
            circle(12f, 12f, 3.1f)
        }
    }
}

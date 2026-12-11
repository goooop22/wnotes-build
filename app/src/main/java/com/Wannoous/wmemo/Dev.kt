package com.Wannoous.wmemo

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.PathParser

// The developer page is the same page as W Player's, line for line: the ring, the
// handle pill and the nine brand tiles come from that app's source, not from a
// measurement of a screenshot. Its accent is the page's own blue, kept literal.
private val DevBlue = Color(0xFF3B82F6)

private fun open(ctx: android.content.Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: Exception) {
    }
}

@Composable
fun DevScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val card = Card
    val ink = Ink
    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("عن المطور", "About the developer"), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberedScroll("dev"))
                .padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ring: 150dp, black fill, 3dp blue ring, avatar inset 4dp and clipped to a circle
            Box(
                Modifier
                    .size(150.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(3.dp, DevBlue, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.dev_skull),
                    contentDescription = s("شعار Wannoous", "Wannoous logo"),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(142.dp)
                        .clip(CircleShape)
                )
            }
            Spacer(Modifier.height(18.dp))
            // the handle pill: 18/10/14/10 padding, radius 22, blue wash with a blue edge
            Row(
                Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(DevBlue.copy(alpha = 0.13f))
                    .border(1.dp, DevBlue, RoundedCornerShape(22.dp))
                    .clickable { open(ctx, "https://linktr.ee/wannoous") }
                    .padding(start = 14.dp, top = 10.dp, end = 18.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // The arrow sits to the right of the handle, the side the pill opens towards.
                Canvas(Modifier.size(22.dp)) { drawExtLink(DevBlue) }
                Spacer(Modifier.width(8.dp))
                // The handle is Latin: it stays left to right inside an Arabic page.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        "@Wannoous",
                        fontSize = 18.sp,
                        color = DevBlue,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
            // 3 x 3 tiles, 78dp tall, 5dp margins, 16dp corners, icon at half the tile
            val rows = listOf(
                listOf(
                    "facebook" to "https://www.facebook.com/Wannoous",
                    "instagram" to "https://www.instagram.com/Wannoous",
                    "x" to "https://x.com/Wannoous"
                ),
                listOf(
                    "telegram" to "https://t.me/Wannoous",
                    "whatsapp" to "https://wa.me/Wannoous",
                    "tiktok" to "https://www.tiktok.com/@Wannoous"
                ),
                listOf(
                    "threads" to "https://www.threads.net/@Wannoous",
                    "youtube" to "https://www.youtube.com/@Wannoous",
                    "github" to "https://github.com/Wannoous"
                )
            )
            Column(Modifier.fillMaxWidth()) {
                for (r in rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for ((n, u) in r) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .padding(5.dp)
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(card)
                                    .clickable { open(ctx, u) },
                                contentAlignment = Alignment.Center
                            ) {
                                BrandLogo(n, 54.dp, ink)
                            }
                        }
                    }
                }
            }
        }
    }
}

// The nine brand marks, drawn the way W Player draws them: the same 24x24 path,
// scaled to half the tile and centred, with the same colours and layering.
@Composable
private fun BrandLogo(name: String, size: Dp, fg: Color) {
    Canvas(Modifier.size(size)) {
        val data = Logos.paths[name] ?: return@Canvas
        val androidPath = try {
            PathParser.createPathFromPathData(data)
        } catch (e: Exception) {
            null
        } ?: return@Canvas
        val path: Path = androidPath.asComposePath()
        val sz = minOf(this.size.width, this.size.height) * 0.5f
        val sc = sz / 24f
        withTransform({
            translate((this.size.width - sz) / 2f, (this.size.height - sz) / 2f)
            scale(sc, sc, pivot = Offset.Zero)
        }) {
            if (name == "facebook" || name == "youtube") {
                // the glyph is a hole in the shape, so a white shape goes underneath it
                if (name == "facebook") {
                    drawCircle(Color.White, radius = 11f, center = Offset(12f, 12f))
                } else {
                    drawRect(Color.White, topLeft = Offset(9f, 8.5f), size = Size(7.6f, 7f))
                }
            }
            when (name) {
                "instagram" -> drawPath(
                    path,
                    Brush.linearGradient(
                        listOf(
                            Color(0xFFFEDA75),
                            Color(0xFFFA7E1E),
                            Color(0xFFD62976),
                            Color(0xFF962FBF),
                            Color(0xFF4F5BD5)
                        ),
                        start = Offset(0f, 24f),
                        end = Offset(24f, 0f)
                    )
                )
                "tiktok" -> {
                    translate(0.55f, 0.55f) { drawPath(path, Color(0xFFFE2C55)) }
                    translate(-0.55f, -0.55f) { drawPath(path, Color(0xFF25F4EE)) }
                    drawPath(path, Color.White)
                }
                "facebook" -> drawPath(path, Color(0xFF1877F2))
                "telegram" -> drawPath(path, Color(0xFF26A5E4))
                "whatsapp" -> drawPath(path, Color(0xFF25D366))
                "youtube" -> drawPath(path, Color(0xFFFF0000))
                else -> drawPath(path, fg)
            }
        }
    }
}

// The external-link mark beside the handle: a box with an arrow leaving it, on the
// same 24x24 grid as the icon in W Player's source.
private fun DrawScope.drawExtLink(c: Color) {
    val s = size.minDimension / 24f
    val w = 1.9f * s
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(
        color = c,
        start = Offset(x1 * s, y1 * s),
        end = Offset(x2 * s, y2 * s),
        strokeWidth = w,
        cap = StrokeCap.Round
    )
    line(10f, 6f, 6f, 6f)
    line(6f, 6f, 6f, 18f)
    line(6f, 18f, 18f, 18f)
    line(18f, 18f, 18f, 14f)
    line(12f, 12f, 19f, 5f)
    line(14f, 5f, 19f, 5f)
    line(19f, 5f, 19f, 10f)
}

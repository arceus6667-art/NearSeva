package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LocalityGeoAnchor
import com.example.core.ShirpurServiceability
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoftSurface
import com.example.ui.theme.OnMintContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SevaOrange
import com.example.ui.theme.SurfaceMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShirpurServiceZoneCard(
    highlightedLocalityIds: List<String>,
    title: String = stringResource(R.string.service_zone_coverage_title),
    subtitle: String = stringResource(R.string.service_zone_coverage_subtitle),
    onOpenInGoogleMaps: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val anchors = remember { ShirpurServiceability.localityAnchors }
    val highlightedSet = remember(highlightedLocalityIds) {
        if (highlightedLocalityIds.isEmpty()) anchors.map { it.localityId }.toSet()
        else highlightedLocalityIds.toSet()
    }
    val highlightedAnchors = remember(anchors, highlightedSet) {
        anchors.filter { it.localityId in highlightedSet }.ifEmpty { anchors }
    }
    val mapQuery = remember(highlightedAnchors) {
        val primary = highlightedAnchors.firstOrNull()?.nameEn ?: "Shirpur"
        "$primary, Shirpur, Maharashtra 425405"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("shirpur_service_zone_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        color = MintSoftSurface,
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = null,
                                tint = MintPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                        )
                        Text(
                            text = "Shirpur • 21.35° N, 74.88° E • 425405",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                }
                Surface(
                    color = MintContainer,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = "${highlightedAnchors.size}/${anchors.size} zones",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = OnMintContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Interactive stylized geographic coverage canvas using exact Shirpur locality anchors
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF1F7F4)),
            ) {
                ShirpurCoverageCanvas(
                    anchors = anchors,
                    highlightedSet = highlightedSet,
                    modifier = Modifier.fillMaxSize(),
                )

                // Top-left scale / coverage badge
                Surface(
                    color = PureWhite.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = MintPrimary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "~15 km Shirpur radius",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                // Bottom-right legend
                Surface(
                    color = PureWhite.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MintPrimary),
                            )
                            Text(
                                text = "Covered",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF94A3B8)),
                            )
                            Text(
                                text = "Nearby",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                            )
                        }
                    }
                }
            }

            // Covered locality chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                anchors.forEach { anchor ->
                    val covered = anchor.localityId in highlightedSet
                    Surface(
                        color = if (covered) MintSoftSurface else SurfaceMuted,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (covered) MintPrimary.copy(alpha = 0.4f) else BorderHairline),
                    ) {
                        Text(
                            text = anchor.nameEn,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (covered) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (covered) OnMintContainer else InkMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
            )

            if (onOpenInGoogleMaps != null) {
                OutlinedButton(
                    onClick = { onOpenInGoogleMaps(mapQuery) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_service_zone_maps_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = MintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.open_in_google_maps),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MintPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShirpurCoverageCanvas(
    anchors: List<LocalityGeoAnchor>,
    highlightedSet: Set<String>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padX = w * 0.14f
        val padY = h * 0.22f

        // Subtle topographic map grid lines
        val gridColor = Color(0xFFDDE9E3)
        for (i in 1..5) {
            val gx = w * (i / 6f)
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.dp.toPx())
        }
        for (j in 1..3) {
            val gy = h * (j / 4f)
            drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.dp.toPx())
        }

        // Stylized NH-52 / arterial Shirpur roads
        val roadColor = Color(0xFFFFFFFF)
        drawLine(
            color = roadColor,
            start = Offset(0f, h * 0.62f),
            end = Offset(w, h * 0.36f),
            strokeWidth = 6.dp.toPx(),
        )
        drawLine(
            color = roadColor,
            start = Offset(w * 0.42f, 0f),
            end = Offset(w * 0.54f, h),
            strokeWidth = 5.dp.toPx(),
        )

        val minLat = anchors.minOf { it.lat } - 0.0025
        val maxLat = anchors.maxOf { it.lat } + 0.0025
        val minLng = anchors.minOf { it.lng } - 0.0030
        val maxLng = anchors.maxOf { it.lng } + 0.0030

        fun toOffset(anchor: LocalityGeoAnchor): Offset {
            val xNorm = ((anchor.lng - minLng) / (maxLng - minLng)).toFloat().coerceIn(0f, 1f)
            val yNorm = (1.0 - (anchor.lat - minLat) / (maxLat - minLat)).toFloat().coerceIn(0f, 1f)
            return Offset(
                x = padX + xNorm * (w - padX * 2f),
                y = padY + yNorm * (h - padY * 2f),
            )
        }

        val highlightedOffsets = anchors.filter { it.localityId in highlightedSet }.map { toOffset(it) }
        val center = if (highlightedOffsets.isNotEmpty()) {
            Offset(
                x = highlightedOffsets.map { it.x }.average().toFloat(),
                y = highlightedOffsets.map { it.y }.average().toFloat(),
            )
        } else {
            Offset(w / 2f, h / 2f)
        }

        val maxDist = highlightedOffsets.maxOfOrNull { pt ->
            kotlin.math.hypot((pt.x - center.x).toDouble(), (pt.y - center.y).toDouble()).toFloat()
        } ?: (minOf(w, h) * 0.25f)
        val zoneRadius = (maxDist + 24.dp.toPx()).coerceIn(34.dp.toPx(), minOf(w, h) * 0.45f)

        // Approximate service zone fill + dashed boundary
        drawCircle(
            color = MintPrimary.copy(alpha = 0.14f),
            radius = zoneRadius,
            center = center,
        )
        drawCircle(
            color = MintPrimary.copy(alpha = 0.65f),
            radius = zoneRadius,
            center = center,
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
            ),
        )

        // Plot each Shirpur locality anchor pin
        anchors.forEach { anchor ->
            val pt = toOffset(anchor)
            val covered = anchor.localityId in highlightedSet
            if (covered) {
                drawCircle(
                    color = MintPrimary.copy(alpha = 0.24f),
                    radius = 12.dp.toPx(),
                    center = pt,
                )
                drawCircle(
                    color = PureWhite,
                    radius = 6.5.dp.toPx(),
                    center = pt,
                )
                drawCircle(
                    color = if (anchor.localityId == highlightedSet.firstOrNull()) SevaOrange else MintPrimary,
                    radius = 4.5.dp.toPx(),
                    center = pt,
                )
            } else {
                drawCircle(
                    color = PureWhite,
                    radius = 5.dp.toPx(),
                    center = pt,
                )
                drawCircle(
                    color = Color(0xFF94A3B8),
                    radius = 3.5.dp.toPx(),
                    center = pt,
                )
            }
        }
    }
}

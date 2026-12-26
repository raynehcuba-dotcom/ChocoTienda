package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.chocoColors
import java.io.File

@Composable
fun StockProgressBar(
    current: Double,
    minOrTarget: Double,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
) {
    val choco = MaterialTheme.chocoColors
    val safeTarget = if (minOrTarget > 0.0) minOrTarget else 10.0
    val scaleMax = safeTarget * 2.0
    val rawRatio = if (current <= 0.0) 0f else (current / scaleMax).toFloat().coerceIn(0.05f, 1f)
    val animatedRatio by animateFloatAsState(
        targetValue = rawRatio,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "stock_progress",
    )
    val barColor = when {
        current <= 0.0 -> MaterialTheme.colorScheme.error
        current <= minOrTarget -> choco.warning
        else -> choco.success
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        if (animatedRatio > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedRatio)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor),
            )
        }
    }
}

@Composable
fun RatioProgressBar(
    label: String,
    valueLabel: String,
    ratio: Float,
    tone: BadgeTone,
    modifier: Modifier = Modifier,
) {
    val choco = MaterialTheme.chocoColors
    val clamped = ratio.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "ratio_progress",
    )
    val barColor = when (tone) {
        BadgeTone.SUCCESS -> choco.success
        BadgeTone.WARNING -> choco.warning
        BadgeTone.ERROR -> MaterialTheme.colorScheme.error
        BadgeTone.SECONDARY -> MaterialTheme.colorScheme.secondary
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.outline
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = valueLabel,
                style = MonoTextStyle,
                color = barColor,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            if (animated > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animated)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(barColor),
                )
            }
        }
    }
}

@Composable
fun ProductThumbnail(
    photoPath: String,
    productName: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val file = if (photoPath.isNotBlank()) File(photoPath) else null
    val hasPhoto = file != null && file.exists()
    val shape = MaterialTheme.shapes.small

    if (hasPhoto) {
        AsyncImage(
            model = file,
            contentDescription = "Foto de $productName",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        )
    } else {
        val initials = productName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "CT" }
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
            )
        }
    }
}

data class ImpactRow(
    val label: String,
    val value: String,
    val tone: BadgeTone = BadgeTone.NEUTRAL,
)

@Composable
fun ImpactConfirmationDialog(
    kicker: String,
    title: String,
    description: String,
    impactRows: List<ImpactRow>,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    extraContent: (@Composable () -> Unit)? = null,
    isDestructive: Boolean = true,
) {
    val choco = MaterialTheme.chocoColors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = kicker.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "IMPACTO EN INVENTARIO Y CAJA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        impactRows.forEachIndexed { idx, row ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val valueColor: Color = when (row.tone) {
                                BadgeTone.SUCCESS -> choco.success
                                BadgeTone.WARNING -> choco.warning
                                BadgeTone.ERROR -> MaterialTheme.colorScheme.error
                                BadgeTone.SECONDARY -> MaterialTheme.colorScheme.secondary
                                BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = row.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = row.value,
                                    style = MonoTextStyle,
                                    color = valueColor,
                                )
                            }
                        }
                    }
                }
                if (extraContent != null) {
                    extraContent()
                }
            }
        },
        confirmButton = {
            CaramelPrimaryButton(
                text = confirmLabel,
                containerColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                contentColor = if (isDestructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSecondary,
                onClick = onConfirm,
            )
        },
        dismissButton = {
            AtelierSecondaryButton(text = "Volver", onClick = onDismiss)
        },
    )
}

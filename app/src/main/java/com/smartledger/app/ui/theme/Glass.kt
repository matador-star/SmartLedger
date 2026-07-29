package com.smartledger.app.ui.theme

import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import com.smartledger.app.ui.appearance.BuiltInBackground
import com.smartledger.app.ui.appearance.UiAppearance

/**
 * 流光玻璃主题的背景与共用表面组件。
 *
 * @author liujunjie
 */
@Composable
fun SmartLedgerBackdrop(
    appearance: UiAppearance,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.background,
                        colors.primaryContainer.copy(alpha = 0.42f),
                        colors.tertiaryContainer.copy(alpha = 0.48f),
                        colors.background
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = colors.primary.copy(alpha = 0.12f),
                radius = size.minDimension * 0.54f,
                center = Offset(size.width * 1.04f, size.height * 0.08f)
            )
            drawCircle(
                color = colors.tertiary.copy(alpha = 0.11f),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.02f, size.height * 0.68f)
            )
            drawCircle(
                color = colors.secondary.copy(alpha = 0.08f),
                radius = size.minDimension * 0.35f,
                center = Offset(size.width * 0.86f, size.height * 0.90f)
            )
        }
        if (appearance.backgroundImageUri == null) {
            BuiltInBackground.fromId(appearance.builtInBackgroundId)?.let { background ->
                Image(
                    painter = painterResource(background.drawableResId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = appearance.backgroundImageOpacity,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        appearance.backgroundImageUri?.let { uriText ->
            val context = LocalContext.current
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(0.dp)),
                factory = {
                    ImageView(it).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        alpha = appearance.backgroundImageOpacity
                    }
                },
                update = { view ->
                    view.alpha = appearance.backgroundImageOpacity
                    runCatching { view.setImageURI(Uri.parse(uriText)) }
                        .onFailure { view.setImageDrawable(null) }
                }
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor.copy(alpha = 0.88f),
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

@Composable
fun CompactTopBar(
    title: String,
    subtitle: String? = null,
    prominent: Boolean = false,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (prominent) 64.dp else 40.dp)
            .padding(horizontal = if (prominent) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        navigationIcon?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = if (prominent) {
                    MaterialTheme.typography.headlineSmall
                } else {
                    MaterialTheme.typography.titleMedium
                },
                fontWeight = if (prominent) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = if (prominent) (-0.3).sp else 0.sp
            )
            subtitle?.let {
                Text(
                    it,
                    style = if (prominent) {
                        MaterialTheme.typography.bodySmall
                    } else {
                        MaterialTheme.typography.labelSmall
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        actions()
    }
}

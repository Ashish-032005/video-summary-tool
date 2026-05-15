package com.smartvideo.summarization.presentation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.smartvideo.summarization.domain.model.FrameItem
import java.io.File

/** A single frame row: small thumbnail + caption / processing text. */
@Composable
fun FrameRow(item: FrameItem, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val thumb = item.thumbnailPath
        if (thumb != null) {
            AsyncImage(
                model = File(thumb),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFE0E0E0))
            )
        } else {
            Box(
                Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFE0E0E0))
            )
        }
        Spacer(Modifier.width(12.dp))
        when (item) {
            is FrameItem.Captioned -> Text(
                item.caption,
                style = MaterialTheme.typography.bodyMedium
            )
            is FrameItem.Processing -> Text(
                "Processing...",
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.tertiary
            )
            is FrameItem.Skipped -> Text(
                "Skipped",
                fontStyle = FontStyle.Italic,
                color = Color(0xFFC62828)
            )
        }
    }
}

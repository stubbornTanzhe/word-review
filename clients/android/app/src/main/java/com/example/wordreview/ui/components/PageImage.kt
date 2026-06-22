package com.example.wordreview.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import coil.compose.AsyncImage
import com.example.wordreview.di.ImageUrlResolver
import com.example.wordreview.domain.model.ReviewItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ImageResolverViewModel @Inject constructor(
    val resolver: ImageUrlResolver,
) : ViewModel()

@Composable
fun PageImage(
    item: ReviewItem,
    viewModel: ImageResolverViewModel = hiltViewModel(),
) {
    val path = item.imagePath
    if (path.isNullOrBlank()) {
        Text(
            text = "（这张卡没有配图）",
            color = MaterialTheme.colorScheme.outline,
        )
        return
    }
    val url = viewModel.resolver.resolve(path)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val targetHeight = (screenHeight * TARGET_HEIGHT_FRACTION).coerceIn(MIN_HEIGHT, MAX_HEIGHT)
    val targetWidth = targetHeight * PAGE_ASPECT

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = url,
            contentDescription = "page ${item.page ?: ""}",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = targetWidth, height = targetHeight)
                .clip(RoundedCornerShape(16.dp)),
        )
    }
}

// Page images are 611x864 (w/h = 0.707). Match the container to that aspect so
// the image fills its own box instead of sitting in a wide letterboxed frame.
private val PAGE_ASPECT = 0.707f

// Take ~half the viewport height, clamped so the image stays reasonable on
// very short (landscape phone) and very tall (portrait tablet) screens.
private val TARGET_HEIGHT_FRACTION = 0.5f
private val MIN_HEIGHT = 320.dp
private val MAX_HEIGHT = 700.dp

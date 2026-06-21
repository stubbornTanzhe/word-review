package com.example.wordreview.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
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
    AsyncImage(
        model = url,
        contentDescription = "page ${item.page ?: ""}",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(16.dp)),
    )
}

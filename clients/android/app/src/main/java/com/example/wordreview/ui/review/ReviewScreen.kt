package com.example.wordreview.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.wordreview.domain.model.Rating
import com.example.wordreview.domain.model.ReviewItem
import com.example.wordreview.ui.components.AudioControls
import com.example.wordreview.ui.components.PageImage
import com.example.wordreview.ui.components.RatingBar
import com.example.wordreview.ui.components.SentenceCard

@Composable
fun ReviewScreen() {
    val viewModel: ReviewViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissError()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            when (state.status) {
                LoadStatus.Loading, LoadStatus.Idle -> CircularProgressIndicator()
                LoadStatus.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("无法连接到 server。请在设置页确认地址。", textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { viewModel.loadSession() }) { Text("重试") }
                }
                LoadStatus.Ready -> Body(state, viewModel)
            }
        }
    }
}

@Composable
private fun Body(state: ReviewUiState, viewModel: ReviewViewModel) {
    if (state.finished || state.queue.isEmpty()) {
        EmptyOrFinished(state, viewModel)
        return
    }
    val item = state.currentItem ?: return
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(state)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    item.word,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                PageImage(item)
                AudioControls(item = item)
                if (state.revealAnswer) {
                    AnswerPanel(item)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (state.revealAnswer) {
            RatingBar(
                enabled = !state.submitting,
                onRate = { rating -> viewModel.rate(rating) },
                onSkip = { viewModel.skip() },
            )
        } else {
            Button(
                onClick = { viewModel.reveal() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("看答案") }
        }
    }
}

@Composable
private fun Header(state: ReviewUiState) {
    val total = state.queue.size
    val progress = state.currentIndex + 1
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "今日 $progress / $total",
            style = MaterialTheme.typography.titleMedium,
        )
        state.session?.stats?.let { stats ->
            Text(
                text = "待复习 ${stats.due} · 已学 ${stats.learned}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
private fun AnswerPanel(item: ReviewItem) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SentenceCard(
            title = "剧情提问",
            body = item.sceneHint.ifBlank { item.question },
            speaker = item.speaker,
            contextLines = item.contextLines,
        )
        SentenceCard(
            title = "故事原句",
            body = item.sentence,
        )
        SentenceCard(
            title = "故事义",
            body = item.storyAnswer.ifBlank { "（请补充）" },
        )
    }
}

@Composable
private fun EmptyOrFinished(state: ReviewUiState, viewModel: ReviewViewModel) {
    val message = if (state.queue.isEmpty()) "今天没有待复习的词" else "今日复习完成 🎉"
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(message, style = MaterialTheme.typography.headlineSmall)
        OutlinedButton(onClick = { viewModel.loadSession() }) { Text("刷新") }
    }
}

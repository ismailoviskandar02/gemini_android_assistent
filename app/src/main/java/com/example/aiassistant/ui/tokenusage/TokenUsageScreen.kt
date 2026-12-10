package com.example.aiassistant.ui.tokenusage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun TokenUsageScreen(
    viewModel: TokenUsageViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Text("Использование токенов", style = MaterialTheme.typography.titleLarge)

        Row(modifier = Modifier.padding(top = 16.dp).fillMaxWidth()) {
            UsageStatCard(label = "Сегодня", value = state.today, modifier = Modifier)
            UsageStatCard(label = "Неделя", value = state.thisWeek, modifier = Modifier)
        }
        Row(modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) {
            UsageStatCard(label = "Месяц", value = state.thisMonth, modifier = Modifier)
            UsageStatCard(label = "Всего", value = state.allTime, modifier = Modifier)
        }

        Text(
            modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
            text = "Разбивка по функциям (текущий месяц)",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "Оценка цены — не точная сумма; сверено с прайсингом Gemini на ${state.pricingLastVerifiedDate}.",
            style = MaterialTheme.typography.labelSmall,
        )

        LazyColumn(modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) {
            items(state.breakdownByFeature) { row ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(row.feature, modifier = Modifier)
                    Text("${row.totalTokens} токенов", modifier = Modifier.padding(start = 12.dp))
                }
            }
        }

        OutlinedButton(modifier = Modifier.padding(top = 16.dp), onClick = onBack) {
            Text("Назад")
        }
    }
}

@Composable
private fun UsageStatCard(label: String, value: Int, modifier: Modifier) {
    Card(modifier = modifier.padding(end = 8.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text("$value", style = MaterialTheme.typography.titleMedium)
        }
    }
}

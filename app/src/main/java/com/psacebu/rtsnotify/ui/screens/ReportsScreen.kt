package com.psacebu.rtsnotify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.psacebu.rtsnotify.data.local.entity.CallStatus
import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import com.psacebu.rtsnotify.data.local.entity.SmsStatus
import com.psacebu.rtsnotify.ui.components.SummaryCard
import com.psacebu.rtsnotify.ui.theme.PsaBlue
import com.psacebu.rtsnotify.ui.theme.PsaGreen
import com.psacebu.rtsnotify.ui.theme.PsaOrange
import com.psacebu.rtsnotify.ui.theme.PsaRed

@Composable
fun ReportsScreen(clientsState: State<List<ClientEntity>>) {
    val clients by clientsState

    val totalCalled = clients.count { it.callStatus != CallStatus.NOT_CALLED }
    val answered = clients.count { it.callStatus == CallStatus.ANSWERED }
    val wrongNumber = clients.count { it.callStatus == CallStatus.WRONG_NUMBER }
    val smsSent = clients.count { it.smsStatus == SmsStatus.SENT }

    val perCity = clients.groupBy { it.cityMunicipality }
        .map { (city, items) ->
            CityReportRow(
                city = city,
                total = items.size,
                called = items.count { it.callStatus != CallStatus.NOT_CALLED },
                answered = items.count { it.callStatus == CallStatus.ANSWERED },
                smsSent = items.count { it.smsStatus == SmsStatus.SENT },
                pending = items.count { it.callStatus == CallStatus.NOT_CALLED || it.smsStatus == SmsStatus.NOT_SENT },
            )
        }
        .sortedByDescending { it.pending }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Reports & Monitoring", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Quick view of call and SMS accomplishment by city.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryCard(
                    title = "Total Called",
                    value = totalCalled.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaBlue,
                    contentColor = Color.White,
                )
                SummaryCard(
                    title = "Answered",
                    value = answered.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaGreen,
                    contentColor = Color.White,
                )
                SummaryCard(
                    title = "Wrong Number",
                    value = wrongNumber.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaOrange,
                    contentColor = Color.White,
                )
            }
        }

        item {
            SummaryCard(
                title = "SMS Sent",
                value = smsSent.toString(),
                modifier = Modifier.fillMaxWidth(),
                containerColor = PsaBlue.copy(alpha = 0.92f),
                contentColor = Color.White,
            )
        }

        items(perCity) { row ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(row.city, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Pending ${row.pending}",
                            color = if (row.pending > 0) PsaRed else PsaGreen,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Text(
                        text = "Total ${row.total} | Called ${row.called} | Answered ${row.answered} | SMS ${row.smsSent}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearProgressIndicator(
                        progress = if (row.total == 0) 0f else row.called.toFloat() / row.total.toFloat(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

data class CityReportRow(
    val city: String,
    val total: Int,
    val called: Int,
    val answered: Int,
    val smsSent: Int,
    val pending: Int,
)

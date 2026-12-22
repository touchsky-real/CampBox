package com.inonvation.campbox.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.inonvation.campbox.data.OrderHistoryItem
import com.inonvation.campbox.data.WaterDayBar
import com.inonvation.campbox.data.WaterTimeBucket
import com.inonvation.campbox.data.WaterUsageStats
import com.inonvation.campbox.data.calculateWaterSpending
import com.inonvation.campbox.data.moneyText
import com.inonvation.campbox.ui.theme.extraColors
import com.inonvation.campbox.ui.theme.Spacings
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 接水统计底部弹层：累计大字 + 今日/本月 + 近 7 天柱状图 + 时段分布 + 最近接水列表。
 * 用 LazyColumn 承载全部内容：高度被弹层约束（不超屏），滚动与拖拽手势由弹层原生联动，
 * 内容再长也能滚动到底；不用 verticalScroll 的 Column（会按内容原始高度撑开导致全面屏截断）。
 * 图表用 Canvas 自绘，不引入图表库，保持安装包体积。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterStatsBottomSheet(
    stats: WaterUsageStats,
    recentOrders: List<OrderHistoryItem>,
    hapticEnabled: Boolean,
    onDismiss: () -> Unit,
    onShowHistory: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = com.inonvation.campbox.ui.theme.CardShapes.sheetCorner,
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp, end = 20.dp, bottom = 24.dp,
            ),
        ) {
            // ── 标题行 ──
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("接水统计", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row {
                        TextButton(onClick = {
                            scope.launch { sheetState.hide() }
                            onDismiss()
                        }) { Text("关闭", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }

            // ── 累计大字 ──
            item(key = "total") {
                Column {
                    Spacer(Modifier.height(Spacings.sm))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "¥",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        Text(
                            stats.totalSpending.moneyText(),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "累计 ${stats.totalCount} 次",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 7.dp),
                        )
                    }
                    Text(
                        if (stats.hasData) "平均每次 ¥${stats.avgSpending.moneyText()}"
                        else "接水完成后数据会自动记录在这里",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                    )
                }
            }

            // ── 今日 / 本月 ──
            item(key = "tiles") {
                Row(modifier = Modifier.fillMaxWidth()) {
                    StatTile(
                        title = "今日",
                        value = "¥${stats.todaySpending.moneyText()}",
                        sub = "${stats.todayCount} 次",
                        modifier = Modifier.weight(1f),
                    )
                    // 竖分隔线代替卡片底色，视觉更轻
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(46.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    )
                    StatTile(
                        title = "本月",
                        value = "¥${stats.monthSpending.moneyText()}",
                        sub = "${stats.monthCount} 次",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // ── 近 7 天柱状图 ──
            item(key = "weekly_title") {
                SectionTitle("近 7 天（元）")
            }
            item(key = "weekly_chart") {
                WeeklyBarChart(daily = stats.daily, peakIndex = stats.peakDayIndex)
            }

            // ── 时段分布 ──
            item(key = "bucket_title") {
                SectionTitle("接水时段")
            }
            item(key = "bucket_chart") {
                TimeBucketChart(buckets = stats.buckets, peakIndex = stats.peakBucketIndex)
            }

            // ── 最近接水 ──
            item(key = "recent_title") {
                Column {
                    Spacer(Modifier.height(Spacings.lg))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionTitle("最近接水", topPadding = false)
                        Text(
                            "全部记录",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable(onClick = onShowHistory)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            if (recentOrders.isEmpty()) {
                item(key = "recent_empty") {
                    Text(
                        "还没有接水记录",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            } else {
                itemsIndexed(recentOrders, key = { _, item -> "recent_${item.orderNo}" }) { _, item ->
                    RecentOrderRow(item)
                }
            }
        }
    }
}

/** 图表小节标题（带顶部间距；弹层 LazyColumn 的 item 间需要手动留白） */
@Composable
private fun SectionTitle(text: String, topPadding: Boolean = true) {
    Column {
        if (topPadding) Spacer(Modifier.height(Spacings.lg))
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
    }
}

/** 最近接水单行：状态点 + 设备名 + 时间 + 金额 */
@Composable
private fun RecentOrderRow(item: OrderHistoryItem) {
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }
    val confirmed = item.usageConfirmed && item.originPrice != "-" && !item.abandoned
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (confirmed) Icons.Outlined.CheckCircleOutline else Icons.Outlined.Info,
            contentDescription = if (confirmed) "已完成" else "待确认",
            tint = if (confirmed) MaterialTheme.extraColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(Spacings.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                item.goodsName,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                dateFormat.format(Date(item.completedAt)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            if (item.abandoned) "无账单"
            else if (!confirmed) "待确认"
            else "¥${calculateWaterSpending(item.toUnlockResult())}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            color = if (confirmed) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 今日 / 本月小块：无底色，靠中间竖线与留白分区 */
@Composable
private fun StatTile(title: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 14.dp, vertical = 4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 近 7 天柱状图：上方金额文字 + Canvas 柱子 + 星期轴；最高的一天用主题色强调 */
@Composable
private fun WeeklyBarChart(daily: List<WaterDayBar>, peakIndex: Int) {
    val highlightColor = MaterialTheme.colorScheme.primary
    val normalColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val emptyColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    // 每日金额文字行（无消费不显示，避免一行 0 干扰；精确到分，单位见小节标题）
    Row(modifier = Modifier.fillMaxWidth()) {
        daily.forEachIndexed { index, bar ->
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = if (bar.spending.signum() <= 0) ""
                    else bar.spending.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    color = if (index == peakIndex) highlightColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp),
    ) {
        val max = daily.maxOfOrNull { it.spending } ?: java.math.BigDecimal.ZERO
        // 柱子与上方文字同格：每格宽 = 总宽 / 天数，柱子在格内居中，中心与文字完全重合
        val cellWidth = size.width / daily.size
        val gap = 12.dp.toPx()
        val barWidth = (cellWidth - gap).coerceAtLeast(8.dp.toPx())
        val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        val stubHeight = 4.dp.toPx()
        daily.forEachIndexed { index, bar ->
            val left = index * cellWidth + (cellWidth - barWidth) / 2f
            if (max.signum() == 0 || bar.spending.signum() == 0) {
                // 无消费的日子画一条矮桩占位，保持节奏
                drawRoundRect(
                    color = emptyColor,
                    topLeft = Offset(left, size.height - stubHeight),
                    size = Size(barWidth, stubHeight),
                    cornerRadius = corner,
                )
            } else {
                val h = bar.spending.toDouble() / max.toDouble() * (size.height - stubHeight).toDouble()
                drawRoundRect(
                    color = if (index == peakIndex) highlightColor else normalColor,
                    topLeft = Offset(left, (size.height - h).toFloat()),
                    size = Size(barWidth, h.toFloat()),
                    cornerRadius = corner,
                )
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
        daily.forEach { bar ->
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = bar.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bar.isToday) highlightColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

/** 时段分布：六行水平条形图，右侧标注次数；接水最多的时段用主题色强调 */
@Composable
private fun TimeBucketChart(buckets: List<WaterTimeBucket>, peakIndex: Int) {
    val highlightColor = MaterialTheme.colorScheme.primary
    val normalColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
    val maxCount = buckets.maxOfOrNull { it.count } ?: 0

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        buckets.forEachIndexed { index, bucket ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(40.dp),
                )
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp),
                ) {
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                    if (maxCount > 0 && bucket.count > 0) {
                        val w = size.width * bucket.count / maxCount.toFloat()
                        drawRoundRect(
                            color = if (index == peakIndex) highlightColor else normalColor,
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }
                }
                Text(
                    text = if (bucket.count > 0) "${bucket.count} 次" else "—",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.End,
                    color = if (index == peakIndex) highlightColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(40.dp),
                )
            }
        }
    }
}

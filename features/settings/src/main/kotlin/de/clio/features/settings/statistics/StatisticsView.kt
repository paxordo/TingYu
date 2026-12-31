package de.clio.features.settings.statistics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavEntry
import coil.compose.AsyncImage
import de.clio.core.common.rootGraphAs
import de.clio.core.ui.LocalIsDarkTheme
import de.clio.core.ui.icons.ClioCustomIcons
import de.clio.core.ui.icons.ClioIcons
import de.clio.core.ui.softWarmCoverShadow
import de.clio.navigation.Destination
import de.clio.navigation.NavEntryProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import de.clio.core.strings.R as StringsR
import de.clio.core.ui.R as UiR

private const val MAX_PREVIEW_BOOKS = 5

@Composable
internal fun StatisticsView(
  viewState: StatisticsViewState,
  viewModel: StatisticsViewModel,
  showBackButton: Boolean = true,
) {
  val snackbarHostState = remember { SnackbarHostState() }
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  var showAllBooksSheet by remember { mutableStateOf(false) }

  LaunchedEffect(viewModel) {
    viewModel.viewEffects.collect { effect ->
      when (effect) {
        is StatisticsViewEffect.ShowMessage -> {
          snackbarHostState.showSnackbar(effect.message)
        }
      }
    }
  }

  Scaffold(
    modifier = Modifier
      .fillMaxSize()
      .nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = if (showBackButton) {
      ScaffoldDefaults.contentWindowInsets
    } else {
      WindowInsets(0, 0, 0, 0)
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          scrolledContainerColor = MaterialTheme.colorScheme.background,
        ),
        title = {
          Text(
            text = stringResource(StringsR.string.nav_tab_summary),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          if (showBackButton) {
            IconButton(onClick = viewModel::close) {
              Icon(
                imageVector = ClioIcons.ArrowBack,
                contentDescription = stringResource(StringsR.string.common_action_close),
              )
            }
          }
        },
      )
    },
  ) { paddingValues ->
    if (viewState.isLoading) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(paddingValues),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator()
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(paddingValues),
        contentPadding = PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = 8.dp,
          bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // 1. Fixed 3 KPI Cards: 今天 / 近 7 天 / 累计
        item(key = "kpi_row") {
          KpiSummaryRow(
            todayKpi = viewState.todayKpi,
            last7DaysKpi = viewState.last7DaysKpi,
            totalKpi = viewState.totalKpi,
          )
        }

        if (!viewState.hasAnyData) {
          item(key = "empty_hint") {
            EmptySummaryCard()
          }
        } else {
          // 2. Interactive Trend Bar Chart (近 7 天 / 近 30 天 / 年度 / 全部)
          item(key = "trend_card") {
            TrendChartCard(
              selectedRange = viewState.selectedRange,
              availableYears = viewState.availableYears,
              selectedYear = viewState.selectedYear,
              bars = viewState.trendBars,
              selectedIndex = viewState.selectedTrendIndex,
              detailText = viewState.selectedTrendDetail,
              rangeTotalFormatted = viewState.rangeTotalFormatted,
              rangeAverageFormatted = viewState.rangeAverageFormatted,
              axisTicks = viewState.trendAxisTicks,
              onRangeSelect = viewModel::selectRange,
              onYearSelect = viewModel::selectYear,
              onBarSelect = viewModel::selectTrendBar,
              onClearDrilldown = viewModel::clearTrendSelection,
            )
          }

          // 3. Linked 24-Hour Distribution Card (pure bars by default; tap/drag to view share & duration)
          item(key = "hourly_card") {
            HourlyDistributionCard(
              bars = viewState.hourlyBars,
              selectedHour = viewState.selectedHour,
              selectedHourDetail = viewState.selectedHourDetail,
              drilldownScopeLabel = viewState.drilldownScopeLabel,
              onHourSelect = viewModel::selectHour,
            )
          }

          // 4. Linked Book Listening Ranking Card (Top 5 + View All searchable sheet)
          item(key = "books_card") {
            BookRankingCard(
              bookStats = viewState.bookStats,
              drilldownScopeLabel = viewState.drilldownScopeLabel,
              onViewAllClick = { showAllBooksSheet = true },
            )
          }
        }
      }
    }
  }

  if (showAllBooksSheet) {
    AllBookRankingSheet(
      bookStats = viewState.bookStats,
      scopeLabel = viewState.drilldownScopeLabel ?: viewState.rangeScopeLabel,
      onDismiss = { showAllBooksSheet = false },
    )
  }

  if (viewState.showClearDialog) {
    AlertDialog(
      onDismissRequest = viewModel::onDismissClearDialog,
      title = { Text(stringResource(StringsR.string.statistics_clear_all)) },
      text = { Text(stringResource(StringsR.string.statistics_clear_confirm)) },
      confirmButton = {
        TextButton(onClick = viewModel::onConfirmClear) {
          Text(stringResource(StringsR.string.common_action_delete))
        }
      },
      dismissButton = {
        TextButton(onClick = viewModel::onDismissClearDialog) {
          Text(stringResource(StringsR.string.common_dialog_cancel))
        }
      },
    )
  }
}

@Composable
private fun KpiSummaryRow(
  todayKpi: StatisticsViewState.KpiDuration,
  last7DaysKpi: StatisticsViewState.KpiDuration,
  totalKpi: StatisticsViewState.KpiDuration,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    KpiCard(
      label = stringResource(StringsR.string.statistics_kpi_today),
      kpi = todayKpi,
      modifier = Modifier.weight(1f),
    )
    KpiCard(
      label = stringResource(StringsR.string.statistics_kpi_last_7_days),
      kpi = last7DaysKpi,
      modifier = Modifier.weight(1f),
    )
    KpiCard(
      label = stringResource(StringsR.string.statistics_kpi_total),
      kpi = totalKpi,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun KpiCard(
  label: String,
  kpi: StatisticsViewState.KpiDuration,
  modifier: Modifier = Modifier,
) {
  val primaryUnitText = kpi.primaryUnit.resolveLabel()
  val secondaryValue = kpi.secondaryValue
  val secondaryUnitText = kpi.secondaryUnit?.resolveLabel()
  val primaryColor = MaterialTheme.colorScheme.onSurface
  val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

  val hasSecondary = secondaryValue != null && secondaryUnitText != null
  val totalDigits = kpi.primaryValue.length + (secondaryValue?.length ?: 0)
  val primaryFontSize = when {
    !hasSecondary -> 22.sp
    totalDigits >= 4 -> 17.5.sp
    totalDigits == 3 -> 19.sp
    else -> 20.5.sp
  }
  val secondaryFontSize = when {
    totalDigits >= 4 -> 14.5.sp
    totalDigits == 3 -> 15.5.sp
    else -> 16.5.sp
  }
  val unitFontSize = if (hasSecondary && totalDigits >= 4) 10.sp else 11.sp

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(
      width = 0.75.dp,
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 11.dp, vertical = 12.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = mutedColor,
        maxLines = 1,
        softWrap = false,
      )
      Spacer(modifier = Modifier.height(6.dp))
      val valueText = buildAnnotatedString {
        withStyle(
          SpanStyle(
            fontSize = primaryFontSize,
            fontWeight = FontWeight.Bold,
            color = primaryColor,
            fontFeatureSettings = "tnum",
          ),
        ) {
          append(kpi.primaryValue)
        }
        withStyle(
          SpanStyle(
            fontSize = unitFontSize,
            fontWeight = FontWeight.Normal,
            color = mutedColor,
          ),
        ) {
          append(if (hasSecondary) primaryUnitText else " $primaryUnitText")
        }
        if (secondaryValue != null && secondaryUnitText != null) {
          append(" ")
          withStyle(
            SpanStyle(
              fontSize = secondaryFontSize,
              fontWeight = FontWeight.SemiBold,
              color = primaryColor.copy(alpha = 0.88f),
              fontFeatureSettings = "tnum",
            ),
          ) {
            append(secondaryValue)
          }
          withStyle(
            SpanStyle(
              fontSize = unitFontSize,
              fontWeight = FontWeight.Normal,
              color = mutedColor,
            ),
          ) {
            append(secondaryUnitText)
          }
        }
      }
      Text(
        text = valueText,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun StatisticsViewState.KpiUnit.resolveLabel(): String = when (this) {
  StatisticsViewState.KpiUnit.HOUR_SHORT -> stringResource(StringsR.string.statistics_unit_hour_short)
  StatisticsViewState.KpiUnit.HOURS -> stringResource(StringsR.string.statistics_unit_hours)
  StatisticsViewState.KpiUnit.MINUTE_SHORT -> stringResource(StringsR.string.statistics_unit_minute_short)
  StatisticsViewState.KpiUnit.SECOND_SHORT -> stringResource(StringsR.string.statistics_unit_second_short)
}

@Composable
private fun TrendChartCard(
  selectedRange: StatisticsTimeRange,
  availableYears: List<Int>,
  selectedYear: Int,
  bars: List<StatisticsViewState.TrendBarItem>,
  selectedIndex: Int?,
  detailText: String,
  rangeTotalFormatted: String,
  rangeAverageFormatted: String,
  axisTicks: List<String>,
  onRangeSelect: (StatisticsTimeRange) -> Unit,
  onYearSelect: (Int) -> Unit,
  onBarSelect: (Int, Boolean) -> Unit,
  onClearDrilldown: () -> Unit,
) {
  val accentColor = MaterialTheme.colorScheme.primary
  val accentSoft = accentColor.copy(alpha = 0.16f)
  val barOverviewColor = accentColor.copy(alpha = 0.56f)
  val barInactiveColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val barZeroColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(
      width = 0.75.dp,
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      // 4-segment range selector
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(
          width = 0.75.dp,
          color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(3.dp),
        ) {
          val ranges = listOf(
            StatisticsTimeRange.LAST_7_DAYS to stringResource(StringsR.string.statistics_range_7d),
            StatisticsTimeRange.LAST_30_DAYS to stringResource(StringsR.string.statistics_range_30d),
            StatisticsTimeRange.YEAR to stringResource(StringsR.string.statistics_range_year),
            StatisticsTimeRange.ALL to stringResource(StringsR.string.statistics_range_all),
          )
          ranges.forEach { (range, title) ->
            val isSelected = range == selectedRange
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(9.dp))
                .background(if (isSelected) accentSoft else MaterialTheme.colorScheme.background)
                .clickable { onRangeSelect(range) }
                .padding(vertical = 7.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
              )
            }
          }
        }
      }

      // Optional year selector when in YEAR mode with multiple years
      if (selectedRange == StatisticsTimeRange.YEAR && availableYears.size > 1) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          availableYears.take(5).forEach { year ->
            val isSelected = year == selectedYear
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                  if (isSelected) accentSoft else MaterialTheme.colorScheme.background,
                )
                .clickable { onYearSelect(year) }
                .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
              Text(
                text = "$year",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Single clean summary/drilldown header (no repeated range label or tutorial hint)
      val leftLabel = if (selectedIndex != null && detailText.isNotBlank()) {
        detailText
      } else {
        stringResource(StringsR.string.statistics_range_total, rangeTotalFormatted)
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = leftLabel,
          style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.5.sp,
            fontFeatureSettings = "tnum",
          ),
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        if (selectedIndex != null) {
          Row(
            modifier = Modifier
              .clip(CircleShape)
              .background(accentSoft)
              .clickable(onClick = onClearDrilldown)
              .padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = stringResource(StringsR.string.statistics_drilldown_clear),
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
              fontWeight = FontWeight.Medium,
              color = accentColor,
              maxLines = 1,
            )
            Icon(
              imageVector = ClioIcons.Close,
              contentDescription = stringResource(StringsR.string.common_action_close),
              tint = accentColor,
              modifier = Modifier.size(11.dp),
            )
          }
        } else if (rangeAverageFormatted.isNotBlank()) {
          Text(
            text = stringResource(StringsR.string.statistics_daily_average, rangeAverageFormatted),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Interactive Bar Area (tap to toggle drill-down, horizontal drag to scrub)
      val barSpacing = when {
        bars.size >= 24 -> 3.dp
        bars.size >= 10 -> 6.dp
        else -> 10.dp
      }
      val cornerRadius = if (bars.size >= 24) 3.dp else 6.dp
      var chartWidthPx by remember { mutableIntStateOf(1) }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(96.dp)
          .onSizeChanged { chartWidthPx = it.width.coerceAtLeast(1) }
          .pointerInput(bars.size) {
            detectTapGestures { offset ->
              if (bars.isNotEmpty()) {
                val idx = ((offset.x / chartWidthPx.toFloat()) * bars.size)
                  .toInt()
                  .coerceIn(0, bars.lastIndex)
                onBarSelect(idx, true)
              }
            }
          }
          .pointerInput(bars.size) {
            detectHorizontalDragGestures { change, _ ->
              if (bars.isNotEmpty()) {
                val idx = ((change.position.x / chartWidthPx.toFloat()) * bars.size)
                  .toInt()
                  .coerceIn(0, bars.lastIndex)
                onBarSelect(idx, false)
              }
            }
          },
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(barSpacing),
          verticalAlignment = Alignment.Bottom,
        ) {
          bars.forEachIndexed { index, bar ->
            val isSelected = selectedIndex == index
            val animatedHeight by animateFloatAsState(
              targetValue = bar.heightFraction,
              animationSpec = tween(durationMillis = 220),
              label = "trend_bar_${bar.key}",
            )
            val barColor = when {
              selectedIndex == null -> when {
                bar.totalSeconds > 0L && bar.isHighlightedAccent -> accentColor
                bar.totalSeconds > 0L -> barOverviewColor
                else -> barZeroColor
              }
              isSelected -> accentColor
              bar.totalSeconds > 0L -> barInactiveColor
              else -> barZeroColor
            }
            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
              contentAlignment = Alignment.BottomCenter,
            ) {
              if (bar.totalSeconds > 0L) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(fraction = animatedHeight.coerceIn(0.08f, 1f))
                    .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius))
                    .background(barColor),
                )
              } else {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius))
                    .background(if (isSelected) accentColor.copy(alpha = 0.55f) else barZeroColor),
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // X-Axis Labels
      if (axisTicks.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          axisTicks.forEachIndexed { i, tick ->
            Text(
              text = tick,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontFeatureSettings = "tnum",
              ),
              color = if (i == axisTicks.lastIndex) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = if (i == axisTicks.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
            )
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(barSpacing),
        ) {
          bars.forEachIndexed { index, bar ->
            val isSelected = selectedIndex == index
            val highlightLabel = isSelected || (selectedIndex == null && bar.isHighlightedAccent)
            Text(
              text = bar.axisLabel,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontFeatureSettings = "tnum",
              ),
              fontWeight = if (highlightLabel) FontWeight.SemiBold else FontWeight.Normal,
              color = if (highlightLabel) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              maxLines = 1,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HourlyDistributionCard(
  bars: List<StatisticsViewState.HourBarItem>,
  selectedHour: Int?,
  selectedHourDetail: String?,
  drilldownScopeLabel: String?,
  onHourSelect: (Int, Boolean) -> Unit,
) {
  val accentColor = MaterialTheme.colorScheme.primary
  val barDefaultActiveColor = accentColor.copy(alpha = 0.72f)
  val barInactiveColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val barZeroColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
  var chartWidthPx by remember { mutableIntStateOf(1) }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(
      width = 0.75.dp,
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(StringsR.string.statistics_hourly_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (drilldownScopeLabel != null) {
            Text(
              text = drilldownScopeLabel,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontFeatureSettings = "tnum",
              ),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }
        if (selectedHourDetail != null) {
          Text(
            text = selectedHourDetail,
            style = MaterialTheme.typography.labelMedium.copy(
              fontSize = 12.sp,
              fontFeatureSettings = "tnum",
            ),
            fontWeight = FontWeight.Medium,
            color = accentColor,
            maxLines = 1,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(56.dp)
          .onSizeChanged { chartWidthPx = it.width.coerceAtLeast(1) }
          .pointerInput(Unit) {
            detectTapGestures { offset ->
              val hour = ((offset.x / chartWidthPx.toFloat()) * 24f)
                .toInt()
                .coerceIn(0, 23)
              onHourSelect(hour, true)
            }
          }
          .pointerInput(Unit) {
            detectHorizontalDragGestures { change, _ ->
              val hour = ((change.position.x / chartWidthPx.toFloat()) * 24f)
                .toInt()
                .coerceIn(0, 23)
              onHourSelect(hour, false)
            }
          },
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          verticalAlignment = Alignment.Bottom,
        ) {
          bars.forEach { bar ->
            val isSelected = selectedHour == bar.hour
            val animatedHeight by animateFloatAsState(
              targetValue = bar.heightFraction,
              animationSpec = tween(durationMillis = 220),
              label = "hour_bar_${bar.hour}",
            )
            val color = when {
              selectedHour == null -> if (bar.totalSeconds > 0L) barDefaultActiveColor else barZeroColor
              isSelected && bar.totalSeconds > 0L -> accentColor
              isSelected -> accentColor.copy(alpha = 0.50f)
              bar.totalSeconds > 0L -> barInactiveColor
              else -> barZeroColor
            }
            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
              contentAlignment = Alignment.BottomCenter,
            ) {
              if (bar.totalSeconds > 0L) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(fraction = animatedHeight.coerceIn(0.12f, 1f))
                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                    .background(color),
                )
              } else {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                    .background(color),
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(5.dp))

      val tickMarks = listOf(0, 6, 12, 18, 24).map { h ->
        h to stringResource(StringsR.string.statistics_hour_tick, h)
      }
      val tickColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
      val tickLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
      androidx.compose.ui.layout.Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
          tickMarks.forEach { (_, label) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Box(
                modifier = Modifier
                  .width(1.dp)
                  .height(3.dp)
                  .background(tickColor),
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.sp,
                  fontFeatureSettings = "tnum",
                ),
                color = tickLabelColor,
                maxLines = 1,
              )
            }
          }
        },
      ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val totalWidth = constraints.maxWidth
        val totalHeight = placeables.maxOfOrNull { it.height } ?: 0
        layout(totalWidth, totalHeight) {
          placeables.forEachIndexed { index, placeable ->
            val fraction = tickMarks[index].first / 24f
            val idealX = (totalWidth * fraction).toInt()
            val x = when (index) {
              0 -> 0
              placeables.lastIndex -> (totalWidth - placeable.width).coerceAtLeast(0)
              else -> (idealX - placeable.width / 2).coerceIn(0, (totalWidth - placeable.width).coerceAtLeast(0))
            }
            placeable.placeRelative(x, 0)
          }
        }
      }
    }
  }
}

@Composable
private fun BookRankingCard(
  bookStats: List<StatisticsViewState.BookStatItem>,
  drilldownScopeLabel: String?,
  onViewAllClick: () -> Unit,
) {
  val previewBooks = remember(bookStats) { bookStats.take(MAX_PREVIEW_BOOKS) }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(
      width = 0.75.dp,
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(StringsR.string.statistics_books_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (drilldownScopeLabel != null) {
            Text(
              text = drilldownScopeLabel,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontFeatureSettings = "tnum",
              ),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }
        if (bookStats.isNotEmpty()) {
          Text(
            text = stringResource(StringsR.string.statistics_books_count, bookStats.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (bookStats.isEmpty()) {
        Text(
          text = stringResource(StringsR.string.statistics_range_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 8.dp),
        )
      } else {
        previewBooks.forEach { item ->
          BookStatRow(item = item)
        }

        if (bookStats.size > MAX_PREVIEW_BOOKS) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 2.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerHigh)
              .clickable(onClick = onViewAllClick)
              .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stringResource(StringsR.string.statistics_books_view_all, bookStats.size),
              style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun BookStatRow(
  item: StatisticsViewState.BookStatItem,
  rankIndex: Int? = null,
) {
  val isDark = LocalIsDarkTheme.current
  val accentColor = MaterialTheme.colorScheme.primary
  val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val coverShape = RoundedCornerShape(10.dp)

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (rankIndex != null) {
      Text(
        text = "${rankIndex + 1}",
        style = MaterialTheme.typography.labelMedium.copy(
          fontSize = 12.sp,
          fontFeatureSettings = "tnum",
        ),
        fontWeight = if (rankIndex < 3) FontWeight.Bold else FontWeight.Normal,
        color = if (rankIndex < 3) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(24.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
    }

    AsyncImage(
      modifier = Modifier
        .size(44.dp)
        .softWarmCoverShadow(
          cornerRadius = 10.dp,
          isDark = isDark,
          blurRadius = 4.5.dp,
          offsetY = 1.dp,
          lightAlpha = 0.10f,
        )
        .clip(coverShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
      model = item.coverUrl,
      error = painterResource(id = UiR.drawable.album_art),
      fallback = painterResource(id = UiR.drawable.album_art),
      contentScale = ContentScale.Crop,
      contentDescription = null,
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = item.bookTitle,
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = item.formattedDuration,
          style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 12.sp,
            fontFeatureSettings = "tnum",
          ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
      }

      Spacer(modifier = Modifier.height(7.dp))

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(4.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(trackColor),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth(fraction = item.progressFraction.coerceIn(0.05f, 1f))
            .fillMaxHeight()
            .clip(RoundedCornerShape(999.dp))
            .background(accentColor),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllBookRankingSheet(
  bookStats: List<StatisticsViewState.BookStatItem>,
  scopeLabel: String,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  val filtered = remember(bookStats, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) {
      bookStats
    } else {
      bookStats.filter { it.bookTitle.lowercase().contains(q) }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 620.dp)
        .navigationBarsPadding()
        .padding(horizontal = 20.dp),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(StringsR.string.statistics_books_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (scopeLabel.isNotBlank()) {
            Text(
              text = scopeLabel,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Text(
          text = stringResource(StringsR.string.statistics_books_count, filtered.size),
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Inline search input for 100+ books
      val searchShape = RoundedCornerShape(14.dp)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(42.dp)
          .clip(searchShape)
          .background(MaterialTheme.colorScheme.background)
          .border(
            width = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
            shape = searchShape,
          )
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = ClioCustomIcons.SearchFlat,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(17.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
          if (searchQuery.isEmpty()) {
            Text(
              text = stringResource(StringsR.string.statistics_books_search_hint),
              fontSize = 13.5.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
              maxLines = 1,
            )
          }
          BasicTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            textStyle = TextStyle(
              color = MaterialTheme.colorScheme.onSurface,
              fontSize = 13.5.sp,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        if (searchQuery.isNotEmpty()) {
          IconButton(
            onClick = { searchQuery = "" },
            modifier = Modifier.size(26.dp),
          ) {
            Icon(
              imageVector = ClioIcons.Close,
              contentDescription = stringResource(StringsR.string.common_action_close),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(15.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      if (filtered.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = stringResource(StringsR.string.statistics_books_search_empty, searchQuery.trim()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth(),
          contentPadding = PaddingValues(bottom = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          itemsIndexed(
            items = filtered,
            key = { _, item -> item.bookTitle },
          ) { index, item ->
            BookStatRow(item = item, rankIndex = index)
          }
        }
      }
    }
  }
}

@Composable
private fun EmptySummaryCard() {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(
      width = 0.75.dp,
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 36.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(
        imageVector = ClioIcons.Analytics,
        contentDescription = null,
        modifier = Modifier.size(44.dp),
        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
      )
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = stringResource(StringsR.string.statistics_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@ContributesTo(AppScope::class)
interface StatisticsGraph {
  val statisticsViewModel: StatisticsViewModel
}

@ContributesTo(AppScope::class)
interface StatisticsProvider {

  @Provides
  @IntoSet
  fun statisticsNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.Statistics> { key ->
    NavEntry(key) {
      StatisticsScreen()
    }
  }
}

@Composable
fun StatisticsScreen(showBackButton: Boolean = true) {
  val viewModel = retain<StatisticsViewModel> { rootGraphAs<StatisticsGraph>().statisticsViewModel }
  val viewState = viewModel.viewState()
  StatisticsView(viewState, viewModel, showBackButton)
}

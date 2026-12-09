package com.expensetracker.ui.share

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.expensetracker.R
import com.expensetracker.data.AppCurrency
import com.expensetracker.data.ExpenseRepository
import com.expensetracker.data.SettingsRepository
import com.expensetracker.domain.Analytics
import com.expensetracker.domain.Period
import com.expensetracker.domain.PeriodSummary
import com.expensetracker.domain.PeriodType
import com.expensetracker.ui.AppLocale
import com.expensetracker.ui.AppViewModelProvider
import com.expensetracker.ui.analytics.comparedToText
import com.expensetracker.ui.analytics.periodLabelText
import com.expensetracker.ui.components.EmptyState
import com.expensetracker.ui.title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

data class ShareUiState(
    val loading: Boolean = true,
    val type: PeriodType = PeriodType.MONTH,
    val today: LocalDate = LocalDate.now(),
    val currency: AppCurrency = AppCurrency.USD,
    val summary: PeriodSummary? = null,
) {
    val hasSpending: Boolean get() = (summary?.total ?: 0.0) > 0.0
}

/** The spending of the period chosen in Analytics (passed as "type" and "offset"). */
class ShareViewModel(
    savedStateHandle: SavedStateHandle,
    expenses: ExpenseRepository,
    settings: SettingsRepository,
) : ViewModel() {
    private val type = PeriodType.entries.firstOrNull { it.name == savedStateHandle.get<String>("type") } ?: PeriodType.MONTH
    private val offset = savedStateHandle.get<Int>("offset") ?: 0

    val state: StateFlow<ShareUiState> = combine(expenses.expenses, settings.settings, AppLocale.current) { entries, prefs, locale ->
        val today = LocalDate.now()
        val period = Period.of(type, today, offset)
        ShareUiState(
            loading = false,
            type = type,
            today = today,
            currency = prefs.currency,
            summary = Analytics.summarize(Analytics.spending(entries), period, today, locale),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShareUiState(type = type))
}

private enum class Action { SHARE, SAVE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    onBack: () -> Unit,
    viewModel: ShareViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exporter = remember { ShareExporter(context.applicationContext) }
    val renderer = remember { ShareCardRenderer(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val styles = ShareStyle.entries
    val pager = rememberPagerState { styles.size }
    val style = styles[pager.currentPage]
    var chosenFormat by rememberSaveable { mutableStateOf(ShareFormat.PNG) }
    // A sticker has no background, which only PNG can carry well.
    val format = if (style.transparent) ShareFormat.PNG else chosenFormat
    var showAmounts by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf<Action?>(null) }

    // Each style plays its animation once a swipe settles on it (and on "Play again").
    val progress = remember { Animatable(1f) }
    var replays by remember { mutableIntStateOf(0) }
    LaunchedEffect(pager.settledPage, replays) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 1400, easing = LinearEasing))
    }

    val summary = state.summary
    val texts = summary?.let { shareTexts(state.type, state.today, it) }
    val card = summary?.let { shareCard(state.currency, it, showAmounts) }
    val failed = stringResource(R.string.export_failed)
    val saved = stringResource(R.string.saved_to_photos)
    val chooserTitle = stringResource(R.string.share_chooser)

    fun run(action: Action) {
        if (card == null || texts == null || busy != null) return
        busy = action
        scope.launch {
            val message = try {
                val file = exporter.export(style, format, card, texts)
                when (action) {
                    Action.SHARE -> {
                        context.startActivity(exporter.shareIntent(file, format, chooserTitle))
                        null
                    }
                    Action.SAVE -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && exporter.saveToPhotos(file, format) != null) saved else failed
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed
            }
            busy = null
            message?.let { snackbar.showSnackbar(it) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.share_title))
                        texts?.let { Text(it.period, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!state.loading && !state.hasSpending) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Rounded.Share,
                    title = stringResource(R.string.share_nothing),
                    message = stringResource(R.string.share_nothing_hint),
                )
            }
            return@Scaffold
        }
        if (card == null || texts == null) return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(horizontal = 56.dp),
                pageSpacing = 16.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("share_pager"),
            ) { page ->
                val pageStyle = styles[page]
                // Every page takes a card's 4:5 shape, so the square sticker doesn't make the row jump.
                Box(Modifier.fillMaxWidth().aspectRatio(4f / 5f), contentAlignment = Alignment.Center) {
                    CardPreview(renderer, pageStyle, card, texts, if (page == pager.settledPage) progress.value else 1f, Modifier.fillMaxWidth())
                }
            }
            // One dot per style; tapping a dot jumps to that style.
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                styles.forEachIndexed { i, dotStyle ->
                    val selected = i == pager.currentPage
                    val name = dotStyle.title()
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { scope.launch { pager.animateScrollToPage(i) } }
                            .semantics { contentDescription = name; this.selected = selected }
                            .testTag("style_${dotStyle.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(if (selected) 10.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(style.title(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("share_style_name"))
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { replays++ }) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.replay))
                }
            }

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                ShareFormat.entries.forEachIndexed { i, f ->
                    SegmentedButton(
                        selected = format == f,
                        onClick = { chosenFormat = f },
                        enabled = !style.transparent || f == ShareFormat.PNG,
                        shape = SegmentedButtonDefaults.itemShape(i, ShareFormat.entries.size),
                        modifier = Modifier.testTag("format_${f.name.lowercase()}"),
                    ) { Text(stringResource(if (f == ShareFormat.PNG) R.string.format_image else R.string.format_gif)) }
                }
            }
            if (style.transparent) {
                Text(
                    stringResource(R.string.sticker_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                )
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { showAmounts = !showAmounts }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.show_amounts), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.show_amounts_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = showAmounts, onCheckedChange = { showAmounts = it }, modifier = Modifier.testTag("show_amounts"))
            }

            Button(
                onClick = { run(Action.SHARE) },
                enabled = busy == null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp).testTag("share_export"),
            ) {
                if (busy == Action.SHARE) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                }
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.share_title), style = MaterialTheme.typography.titleMedium)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                OutlinedButton(
                    onClick = { run(Action.SAVE) },
                    enabled = busy == null,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(52.dp).testTag("share_save"),
                ) {
                    if (busy == Action.SAVE) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.save_to_photos))
                }
            }
        }
    }
}

/** The card drawn by the same renderer as the exported image; a sticker sits on a checkerboard. */
@Composable
private fun CardPreview(renderer: ShareCardRenderer, style: ShareStyle, card: ShareCard, texts: ShareTexts, progress: Float, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .aspectRatio(style.width / style.height.toFloat())
            .shadow(if (style.transparent) 0.dp else 8.dp, shape)
            .clip(shape)
            .then(if (style.transparent) Modifier.drawBehind { checkerboard() } else Modifier),
    ) {
        Canvas(Modifier.fillMaxSize().testTag("share_preview_${style.name.lowercase()}")) {
            drawIntoCanvas { renderer.draw(it.nativeCanvas, style, card, texts, size.width.roundToInt(), size.height.roundToInt(), progress) }
        }
    }
}

private fun DrawScope.checkerboard() {
    val cell = 12.dp.toPx()
    drawRect(Color(0xFF2B3245))
    var y = 0f
    var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) 0f else cell
        while (x < size.width) {
            drawRect(Color(0xFF39425A), Offset(x, y), Size(cell, cell))
            x += cell * 2
        }
        y += cell
        row++
    }
}

@Composable
private fun ShareStyle.title(): String = stringResource(
    when (this) {
        ShareStyle.CLASSIC -> R.string.style_classic
        ShareStyle.OCEAN -> R.string.style_ocean
        ShareStyle.NIGHT -> R.string.style_night
        ShareStyle.RECEIPT -> R.string.style_receipt
        ShareStyle.STICKER -> R.string.style_sticker
    },
)

@Composable
private fun shareTexts(type: PeriodType, today: LocalDate, summary: PeriodSummary): ShareTexts {
    val compared = comparedToText(type)
    val change = summary.changePercent?.let { percent ->
        val n = abs(percent).roundToInt()
        when {
            n == 0 -> stringResource(R.string.rate_same, compared)
            percent > 0 -> stringResource(R.string.share_change_up, n, compared)
            else -> stringResource(R.string.share_change_down, n, compared)
        }
    }
    return ShareTexts(
        appName = stringResource(R.string.app_name),
        period = periodLabelText(type, summary.period, today),
        spent = stringResource(R.string.total_spent),
        change = change,
        chartTitle = stringResource(if (type == PeriodType.YEAR) R.string.share_monthly else R.string.share_daily),
        topCategories = stringResource(R.string.top_categories),
        transactions = stringResource(R.string.transactions),
        dailyAverage = stringResource(R.string.daily_average),
        topCategory = stringResource(R.string.share_top_category),
        total = stringResource(R.string.share_total),
        thanks = stringResource(R.string.share_thanks),
        other = stringResource(R.string.cat_other),
    )
}

@Composable
private fun shareCard(currency: AppCurrency, summary: PeriodSummary, showAmounts: Boolean): ShareCard = ShareCard(
    currency = currency,
    total = summary.total,
    changePercent = summary.changePercent,
    count = summary.count,
    dailyAverage = summary.dailyAverage,
    categories = summary.byCategory.map { ShareCategory(it.category, it.category.title(), it.total, it.share) },
    series = summary.series.map { it.value },
    showAmounts = showAmounts,
)

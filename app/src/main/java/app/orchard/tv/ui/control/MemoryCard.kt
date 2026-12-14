package app.orchard.tv.ui.control

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.system.CleanupState
import app.orchard.tv.system.Memory
import app.orchard.tv.system.MemoryReading
import app.orchard.tv.system.PanelCleaner
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.smoothBorder
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.ui.wallpaper.PersonalizationCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun MemoryCard(cleaner: PanelCleaner, active: Boolean) {
    val context = LocalContext.current
    val state = cleaner.state
    val sample by produceState<MemoryReading?>(null, active, state) {
        if (!active || state == CleanupState.Running) return@produceState
        if (state is CleanupState.Done) {
            value = state.after
            return@produceState
        }
        while (true) {
            value = withContext(Dispatchers.IO) { MemoryReading.read(context) }
            delay(5000)
        }
    }
    MemoryCardContent(sample, state, active) {
        if (cleaner.state != CleanupState.Running) {
            PersonalizationCache.clear()
            cleaner.start()
        }
    }
}

@Composable
internal fun MemoryCardContent(sample: MemoryReading?, state: CleanupState, active: Boolean, clean: () -> Unit) {
    val accent = controlAccent()
    val busy = state == CleanupState.Running
    val complete = state is CleanupState.Done
    val headline = when (state) {
        CleanupState.Idle -> stringResource(R.string.sofa_free_ram)
        CleanupState.Running -> stringResource(R.string.cc_mem_clearing)
        CleanupState.Failed -> stringResource(R.string.sofa_clean_failed)
        is CleanupState.Done -> {
            val gained = state.gainedBytes
            when {
                gained != null && gained >= 1_048_576L -> stringResource(R.string.sofa_ram_delta, Memory.text(gained))
                state.cacheBytes >= 1_048_576L -> stringResource(R.string.sofa_cache_delta, Memory.text(state.cacheBytes))
                else -> stringResource(R.string.sofa_clean_done)
            }
        }
    }
    val capacity = sample?.let { stringResource(R.string.st_mem_of, Memory.text(it.available), Memory.text(it.total)) }
    Pressable(onClick = { if (active && !busy) clean() }, modifier = Modifier.fillMaxWidth(), focusedScale = TvUi.rowScale) { press ->
        val ink = if (press.focused) controlInk() else Palette.Label
        val track = if (press.focused) ink else accent
        val simple = Editions.current.custom && state == CleanupState.Idle && sample != null
        val fill = if (press.focused) accent else Palette.Label.copy(alpha = if (simple) 0f else .075f)
        Row(
            Modifier.fillMaxWidth().height(49.dp).focusFill(press.focused, fill, RoundedCornerShape(13.dp))
                .smoothBorder(1.dp, if (press.focused) ink.copy(.4f) else Palette.Hairline, 13.dp)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (simple) {
                if (Editions.current != Edition.Coast) MemoryDial(sample.percent, false, track, ink)
                BasicText(headline, Modifier.weight(1f), style = Type.Headline.copy(color = ink, fontSize = TvUi.detail),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(Memory.text(sample.available), style = Type.Headline.copy(color = ink, fontSize = TvUi.body))
            } else {
                MemoryDial(sample?.percent, busy && active, track, ink)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    BasicText(headline, style = Type.Headline.copy(color = ink, fontSize = TvUi.detail),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(capacity ?: "—", style = Type.Caption.copy(color = ink.copy(.82f), fontSize = 12.sp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                Modifier.widthIn(max = 85.dp).background(track.copy(.14f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!simple) GlyphIcon(if (complete) Glyph.Check else Glyph.Trash, track, 13.dp)
                BasicText(stringResource(R.string.cc_clean), style = Type.Callout.copy(color = track, fontSize = 12.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MemoryDial(percent: Int?, busy: Boolean, color: Color, ink: Color) {
    val reduced = LocalReducedMotion.current
    val sweep by animateFloatAsState((percent ?: 0) * 3.6f,
        tween(if (reduced) 0 else 400, easing = Motion.EaseOut), label = "free-ram")
    // Indeterminate only during the actual operation. The number always denotes available RAM.
    val turn = if (busy && !reduced) rememberInfiniteTransition(label = "clean").animateFloat(
        0f, 360f, infiniteRepeatable(tween(950, easing = LinearEasing)), label = "clean-angle",
    ) else null
    val arc = remember(color) { Brush.linearGradient(listOf(color.copy(.56f), color)) }
    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(2.dp)) {
            val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(color.copy(.18f), style = stroke)
            drawArc(arc, (turn?.value ?: 0f) - 90f, if (busy) 105f else sweep, false, style = stroke)
        }
        BasicText(if (percent != null) stringResource(R.string.cc_scale_value, percent) else "—", style = Type.Headline.copy(color = ink, fontSize = 10.sp))
    }
}

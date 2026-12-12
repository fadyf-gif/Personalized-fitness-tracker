package com.fady.fitness.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.fady.fitness.shared.FitnessProfile
import com.fady.fitness.shared.TrainingTemplate
import com.fady.fitness.shared.WorkoutLog
import com.fady.fitness.shared.trainingTemplates

private val tabNames = listOf("Profile", "Training", "Progress")
private val tabEyebrows = listOf("ATHLETE PROFILE", "TRAINING LOG", "PERFORMANCE ANALYTICS")
private val tabTitles = listOf("Your baseline", "Record every session", "Progress over time")

@Composable
private fun Header(tab: Int, compact: Boolean, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tabEyebrows[tab], color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text(tabTitles[tab], color = InkWhite, fontSize = if (compact) 22.sp else 28.sp, fontWeight = FontWeight.Bold)
        }
        if (!compact) {
            Text("PERSONALIZED FITNESS TRACKER", color = MutedText, fontSize = 10.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun Sidebar(tab: Int, onTab: (Int) -> Unit, profileName: String) {
    val itemHeight = 54.dp
    val gap = 8.dp
    val indicatorY by animateDpAsState((itemHeight + gap) * tab, spring(stiffness = Spring.StiffnessMediumLow), label = "navIndicator")
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.width(240.dp).fillMaxHeight()
            .background(Brush.verticalGradient(listOf(Color(0xCC0B1A3D), Color(0xCC050C20))))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NavIcon(1, AccentCyan, Modifier.size(34.dp))
            Column {
                Text("PERSONALIZED", color = InkWhite, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text("FITNESS TRACKER", color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier.offset(y = indicatorY).fillMaxWidth().height(itemHeight).clip(shape)
                    .background(Brush.horizontalGradient(listOf(AccentBlue.copy(alpha = 0.55f), AccentCyan.copy(alpha = 0.14f))))
                    .border(1.dp, AccentCyan.copy(alpha = 0.55f), shape)
            )
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                tabNames.forEachIndexed { index, name ->
                    val color by animateColorAsState(if (tab == index) InkWhite else MutedText, tween(220), label = "navColor")
                    Row(
                        Modifier.fillMaxWidth().height(itemHeight).clip(shape).clickable { onTab(index) }.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        NavIcon(index, if (tab == index) AccentCyan else MutedText)
                        Text(name, color = color, fontWeight = if (tab == index) FontWeight.Bold else FontWeight.Medium, fontSize = 15.sp)
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Stronger", color = AccentCyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("Every Day", color = AccentCyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(profileName.ifBlank { "Athlete profile" }, color = InkWhite, fontWeight = FontWeight.SemiBold)
        Text("Local data • This PC", color = MutedText, fontSize = 11.sp)
    }
}

@Composable
private fun BottomNav(tab: Int, onTab: (Int) -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(68.dp)
            .background(Brush.verticalGradient(listOf(Color(0xCC0B1A3D), Color(0xEE050C20))))
    ) {
        val itemWidth = maxWidth / tabNames.size
        val x by animateDpAsState(itemWidth * tab, spring(stiffness = Spring.StiffnessMediumLow), label = "bottomIndicator")
        val shape = RoundedCornerShape(16.dp)
        Box(
            Modifier.offset(x = x).width(itemWidth).fillMaxHeight().padding(8.dp).clip(shape)
                .background(Brush.horizontalGradient(listOf(AccentBlue.copy(alpha = 0.5f), AccentCyan.copy(alpha = 0.15f))))
                .border(1.dp, AccentCyan.copy(alpha = 0.5f), shape)
        )
        Row(Modifier.fillMaxSize()) {
            tabNames.forEachIndexed { index, name ->
                val selected = tab == index
                val color by animateColorAsState(if (selected) AccentCyan else MutedText, tween(220), label = "bottomColor")
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable { onTab(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    NavIcon(index, color, Modifier.size(22.dp))
                    Text(name, color = color, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

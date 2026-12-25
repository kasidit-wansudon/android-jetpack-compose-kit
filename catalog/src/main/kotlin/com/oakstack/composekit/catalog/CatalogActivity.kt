package com.oakstack.composekit.catalog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.oakstack.composekit.RevealAction
import com.oakstack.composekit.SwipeToReveal
import com.oakstack.composekit.charts.BarChart
import com.oakstack.composekit.charts.DonutChart
import com.oakstack.composekit.charts.LineChart
import com.oakstack.composekit.charts.Series
import com.oakstack.composekit.charts.Slice
import com.oakstack.composekit.forms.KitTextField
import com.oakstack.composekit.forms.matches
import com.oakstack.composekit.forms.rememberFieldState
import com.oakstack.composekit.forms.rememberFormState
import com.oakstack.composekit.forms.required
import com.oakstack.composekit.rememberRevealGroup
import com.oakstack.composekit.skeleton
import com.oakstack.composekit.theme.KitTheme
import com.oakstack.composekit.theme.ThemeMode
import com.oakstack.composekit.theme.ThemePreferences
import com.oakstack.composekit.theme.ThemeStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SEEDS = mapOf(
    "Teal" to Color(0xFF00695C),
    "Indigo" to Color(0xFF283593),
    "Brick" to Color(0xFFA63D2F),
    "Olive" to Color(0xFF6B7A1E),
    "Gray" to Color(0xFF666666),
)
private const val USER = "demo"

class CatalogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = ThemeStore(this, default = ThemePreferences(seed = SEEDS.getValue("Teal")))
        setContent {
            val preferences by remember { store.watch(USER) }.collectAsState(store.load(USER))
            val dark = when (preferences.mode) {
                ThemeMode.System -> isSystemInDarkTheme()
                else -> preferences.mode == ThemeMode.Dark
            }
            SideEffect {
                val clear = Color.Transparent.toArgb()
                val bars = SystemBarStyle.auto(clear, clear) { dark }
                enableEdgeToEdge(bars, bars)
            }
            KitTheme(preferences) {
                Surface {
                    Column(
                        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ThemeSection(preferences) { store.save(USER, it) }
                        FormSection()
                        ListSection()
                        ChartSection()
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Card(
    Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun ThemeSection(preferences: ThemePreferences, save: (ThemePreferences) -> Unit) = Section("Theme from one color") {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((name, seed) in SEEDS) {
            val selected = preferences.seed == seed
            Box(
                Modifier
                    .size(48.dp)
                    .selectable(selected, role = Role.RadioButton) { save(preferences.copy(seed = seed)) }
                    .semantics { contentDescription = name }
                    .padding(6.dp)
                    .border(2.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                    .padding(4.dp)
                    .background(seed, CircleShape),
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (mode in ThemeMode.entries) {
            FilterChip(preferences.mode == mode, { save(preferences.copy(mode = mode)) }, { Text(mode.name) })
        }
    }
    var fontScale by remember(preferences.fontScale) { mutableFloatStateOf(preferences.fontScale) }
    Text("Font size ${(fontScale * 100).toInt()} %")
    Slider(
        value = fontScale,
        onValueChange = { fontScale = it },
        onValueChangeFinished = { save(preferences.copy(fontScale = fontScale)) },
        valueRange = ThemePreferences.FONT_SCALES,
        modifier = Modifier.semantics { contentDescription = "Font size" },
    )
}

@Composable
private fun FormSection() = Section("Form") {
    val form = rememberFormState()
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf("") }
    val email = rememberFieldState(required("Enter your address"), matches(Regex("[^@ ]+@[^@ ]+"), "This is not an address"))
    val name = rememberFieldState(
        required("Choose a name"),
        remoteCheck = {
            delay(800) // Stands for a call to a server.
            if (it.lowercase() == "somchai") "This name is taken" else null
        },
    )
    KitTextField(email, "Email", form = form, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
    KitTextField(name, "User name", form = form, hint = "“somchai” is taken")
    Button(onClick = {
        scope.launch { result = if (form.submit()) "Account for ${name.text} would be created now" else "" }
    }) { Text("Create account") }
    if (result.isNotEmpty()) Text(result)
}

private data class Order(val number: Int, val customer: String, val total: String)

@Composable
private fun ListSection() = Section("List: swipe a row to the left") {
    val orders = remember {
        mutableStateListOf(Order(1041, "Table 4", "฿320"), Order(1042, "Table 9", "฿185"), Order(1043, "Take away", "฿540"))
    }
    var loads by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(loads) {
        loading = true
        delay(2500)
        loading = false
    }
    val group = rememberRevealGroup()
    val colors = MaterialTheme.colorScheme
    Column {
        for (order in orders) key(order.number) {
            SwipeToReveal(
                actions = listOf(
                    RevealAction("Delete", colors.error, colors.onError) { orders -= order },
                ),
                group = group,
            ) {
                Row(
                    Modifier.fillMaxWidth().background(colors.surfaceContainerLow).padding(horizontal = 12.dp, vertical = 14.dp),
                    Arrangement.SpaceBetween,
                    Alignment.CenterVertically,
                ) {
                    Text("${order.number}  ${order.customer}", Modifier.skeleton(loading))
                    Text(order.total, Modifier.skeleton(loading))
                }
            }
            HorizontalDivider()
        }
    }
    TextButton(onClick = { loads++ }) { Text("Load again") }
}

@Composable
private fun ChartSection() = Section("Charts, tap to read a value") {
    Text("Water temperature in °C, sensor off on Thursday")
    LineChart(
        labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
        series = listOf(
            Series("Pool", listOf(27.5f, 28.1f, 28.6f, null, 27.9f, 28.8f, 29.2f)),
            Series("Sea", listOf(26.2f, 26.4f, 26.3f, null, 26.9f, 27.1f, 27.0f)),
        ),
    )
    Text("Stock movement")
    BarChart(
        labels = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun"),
        series = listOf(Series("Boxes", listOf(120f, 85f, -40f, 60f, -15f, 140f))),
        height = 160.dp,
    )
    Text("Orders by kind")
    DonutChart(listOf(Slice("Eat in", 62f), Slice("Take away", 31f), Slice("Delivery", 17f), Slice("Catering", 4f)))
}

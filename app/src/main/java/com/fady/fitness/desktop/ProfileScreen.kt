package com.fady.fitness.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fady.fitness.shared.FitnessProfile
import com.fady.fitness.shared.weightEditText
import com.fady.fitness.shared.weightRangeMessage
import android.graphics.BitmapFactory

private class ProfileMetrics(val bmi: Double?, val bmr: Int?, val active: Int?, val daily: Int?)

@Composable
internal fun ProfileScreen(
    profile: FitnessProfile,
    form: ProfileForm,
    mainScroll: ScrollState,
    sideScroll: ScrollState,
    portrait: Boolean,
    onSave: (FitnessProfile) -> Unit,
    onChoosePhoto: () -> Unit = {},
    onTakePhoto: () -> Unit = {},
    extra: @Composable () -> Unit = {}
) {
    var editing by remember(profile.id) { mutableStateOf(false) }
    // When the global unit changes, an untouched weight box re-opens in the new unit (stored kg unchanged).
    // A weigh-in logged elsewhere also refreshes an untouched box.
    LaunchedEffect(UnitPrefs.unit, profile.weightKg) {
        val orig = form.weightOriginalKg
        val untouched = orig == null || form.weight == weightEditText(orig, form.weightUnit)
        if (untouched && profile.weightKg > 0 && (orig != profile.weightKg || form.weightUnit != UnitPrefs.unit)) {
            form.weightOriginalKg = profile.weightKg
            form.weight = weightEditText(profile.weightKg, UnitPrefs.unit); form.weightUnit = UnitPrefs.unit
        }
    }
    val age = form.age.toIntOrNull() ?: 0
    val height = form.height.toDoubleOrNull() ?: 0.0
    // Calculations always use kilograms, whatever unit the box is in.
    val weight = form.weightKg ?: 0.0
    val bmr = basalMetabolicRate(age, form.sex, weight, height)
    val active = form.activeCalories.toIntOrNull()
    val metrics = ProfileMetrics(
        bmi = bmiValue(weight, height),
        bmr = bmr,
        active = active,
        daily = if (bmr != null && active != null && active in 0..10000) bmr + active else null
    )
    val photoPath = profile.photos.firstOrNull().orEmpty()
    val photoBitmap: ImageBitmap? = remember(photoPath) {
        if (photoPath.isBlank()) null
        else runCatching { BitmapFactory.decodeFile(photoPath)?.asImageBitmap() }.getOrNull()
    }
    val avatarKey = resolveAvatarKey(profile.avatarId, form.sex)

    val choosePhoto = onChoosePhoto
    val takePhoto = onTakePhoto
    val pickAvatar: (String) -> Unit = { key ->
        onSave(profile.copy(avatarId = key, photos = emptyList()))
        form.message = "Avatar saved."
    }

    if (portrait) {
        Column(Modifier.fillMaxSize().verticalScroll(mainScroll), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            HeroCard(form, photoBitmap, avatarKey, true)
            StatsBlock(metrics, true)
            GlowButton(if (editing) "Close profile editor" else "Edit profile", Modifier.fillMaxWidth()) { editing = !editing }
            if (editing) {
                AvatarPanel(avatarKey, form.message, choosePhoto, takePhoto, pickAvatar)
                EditPanel(form, profile, true, onSave)
            }
            UnitsPanel()
            extra()
            Explainer()
        }
    } else {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(mainScroll),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                HeroCard(form, photoBitmap, avatarKey, false)
                StatsBlock(metrics, false)
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(sideScroll),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlowButton(if (editing) "Close profile editor" else "Edit profile", Modifier.fillMaxWidth()) { editing = !editing }
                if (editing) {
                    AvatarPanel(avatarKey, form.message, choosePhoto, takePhoto, pickAvatar)
                    EditPanel(form, profile, false, onSave)
                }
                UnitsPanel()
                extra()
                Explainer()
            }
        }
    }
}

@Composable
private fun HeroCard(form: ProfileForm, photo: ImageBitmap?, avatarKey: String, portrait: Boolean) {
    GlassPanel(Modifier.fillMaxWidth()) {
        val avatar: @Composable (Dp) -> Unit = { size ->
            Box(
                Modifier.size(size).clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(AccentBlue.copy(alpha = 0.5f), Color(0x33071634))))
                    .border(2.dp, AccentCyan, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (photo != null) {
                    Image(photo, contentDescription = "Profile photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    AvatarImage(avatarKey, Modifier.fillMaxSize(), ContentScale.Crop)
                }
            }
        }
        val details: @Composable (Boolean) -> Unit = { centered ->
            Column(
                horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    form.name.ifBlank { "Your profile" }, color = InkWhite,
                    fontSize = 26.sp, fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoChip("Age", form.age.ifBlank { "—" })
                    InfoChip("Gender", form.sex.takeIf { it == "Male" || it == "Female" } ?: "—")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoChip("Height", if (form.height.isBlank()) "—" else "${form.height} cm")
                    InfoChip("Weight", form.weightKg?.takeIf { it > 0 }?.let { fmtWeight(it) } ?: "—")
                }
            }
        }
        if (portrait) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                avatar(150.dp)
                details(true)
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                avatar(150.dp)
                details(false)
            }
        }
    }
}

@Composable
private fun InfoChip(label: String, value: String) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.clip(shape).background(Color(0x1AFFFFFF)).padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, color = MutedText, fontSize = 12.sp)
        Text(value, color = InkWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatsBlock(m: ProfileMetrics, portrait: Boolean) {
    val bmiCard: @Composable (Modifier) -> Unit = { mod ->
        StatCard(
            label = "BODY MASS INDEX", value = m.bmi, format = { String.format("%.1f", it) },
            unit = "", caption = m.bmi?.let(::bmiLabel) ?: "Enter height and weight",
            modifier = mod, pill = m.bmi != null
        )
    }
    val bmrCard: @Composable (Modifier) -> Unit = { mod ->
        StatCard(
            label = "BASAL METABOLIC RATE", value = m.bmr?.toDouble(), format = { it.toInt().toString() },
            unit = "kcal", caption = "Mifflin–St Jeor estimate", modifier = mod
        )
    }
    val calCard: @Composable (Modifier) -> Unit = { mod ->
        StatCard(
            label = "ESTIMATED DAILY CALORIES", value = m.daily?.toDouble(), format = { it.toInt().toString() },
            unit = "kcal", caption = "BMR + ${m.active?.let { "$it kcal active" } ?: "active calories (not entered)"}",
            modifier = mod
        )
    }
    if (portrait) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            bmiCard(Modifier.fillMaxWidth()); bmrCard(Modifier.fillMaxWidth()); calCard(Modifier.fillMaxWidth())
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                bmiCard(Modifier.weight(1f)); bmrCard(Modifier.weight(1f))
            }
            calCard(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: Double?,
    format: (Double) -> String,
    unit: String,
    caption: String,
    modifier: Modifier = Modifier,
    pill: Boolean = false
) {
    GlassPanel(modifier) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AnimatedNumber(value, format, fontSize = 34.sp)
                if (value != null && unit.isNotBlank()) Text(unit, color = MutedText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            if (pill) {
                Text(
                    caption, color = Color(0xFF1A1100), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(GoldPill).padding(horizontal = 10.dp, vertical = 3.dp)
                )
            } else {
                Text(caption, color = AccentCyan, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun AvatarPanel(
    selectedKey: String,
    message: String,
    onChoosePhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickAvatar: (String) -> Unit
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SectionLabel("AVATAR & PHOTO")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlowButton("Choose photo", primary = false, onClick = onChoosePhoto)
                GlowButton("Take photo", onClick = onTakePhoto)
            }
            Text("OR CHOOSE A BUILT-IN AVATAR", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            AvatarPicker(selectedKey, onPickAvatar)
            Text(message, color = MutedText, fontSize = 11.sp)
        }
    }
}

@Composable
private fun EditPanel(form: ProfileForm, profile: FitnessProfile, portrait: Boolean, onSave: (FitnessProfile) -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("PERSONAL DATA")
            NeonField(form.name, { form.name = it }, "Name", Modifier.fillMaxWidth())
            Text("GENDER", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SelectChip("Male", form.sex == "Male", Modifier.weight(1f)) { form.sex = "Male" }
                SelectChip("Female", form.sex == "Female", Modifier.weight(1f)) { form.sex = "Female" }
            }
            val ageField: @Composable (Modifier) -> Unit = { mod ->
                NeonField(form.age, { form.age = it.filter(Char::isDigit) }, "Age (years)", mod)
            }
            val heightField: @Composable (Modifier) -> Unit = { mod ->
                NeonField(form.height, { form.height = it.filter { c -> c.isDigit() || c == '.' } }, "Height (cm)", mod)
            }
            val weightField: @Composable (Modifier) -> Unit = { mod ->
                WeightField(form.weight, form.weightUnit, { form.weight = it }, { form.weightUnit = it }, "Body weight", mod)
            }
            if (portrait) {
                ageField(Modifier.fillMaxWidth()); heightField(Modifier.fillMaxWidth()); weightField(Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ageField(Modifier.weight(1f)); heightField(Modifier.weight(1f)); weightField(Modifier.weight(1f))
                }
            }
            NeonField(
                form.activeCalories, { form.activeCalories = it.filter(Char::isDigit) },
                "Average daily active calories (kcal)", Modifier.fillMaxWidth(),
                supporting = "Use the average ACTIVE calories from your watch or fitness tracker, excluding resting calories."
            )
            GlowButton("Save profile", Modifier.fillMaxWidth()) {
                val pAge = form.age.toIntOrNull() ?: 0
                val pHeight = form.height.toDoubleOrNull() ?: 0.0
                val pWeight = form.weightKg ?: 0.0
                val pActive = form.activeCalories.toIntOrNull()
                if (form.name.isBlank() || form.sex !in listOf("Male", "Female") || pAge !in 18..110 ||
                    pHeight !in 100.0..250.0 || pWeight !in 25.0..350.0 ||
                    (form.activeCalories.isNotBlank() && (pActive == null || pActive !in 0..10000))
                ) {
                    form.message = "Check the name, age (18–110), height (100–250 cm), weight (${weightRangeMessage(25.0, 350.0, form.weightUnit)}) and active-calorie average."
                } else {
                    onSave(
                        profile.copy(
                            name = form.name.trim(), age = pAge, sex = form.sex,
                            heightCm = pHeight, weightKg = pWeight,
                            averageDailyActiveCalories = pActive
                        )
                    )
                    form.weightOriginalKg = pWeight
                    form.message = "Profile saved."
                }
            }
            Text(form.message, color = MutedText, fontSize = 11.sp)
        }
    }
}

@Composable
private fun UnitsPanel() {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("UNITS")
            UnitPreferenceSelector()
            Text(
                "Applies to every screen: body weight, goals, lifts, history and graphs. Values are always stored in kilograms, " +
                    "so switching never changes your records or calculations. You can still type any weight in either unit using the selector beside each box.",
                color = MutedText, fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun Explainer() {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("HOW THE ESTIMATES WORK")
            Text(
                "BMI = weight (kg) ÷ height (m)²; a weight entered in pounds is converted to kg first (1 lb = 0.45359237 kg). Adult BMI categories are screening ranges, not a body-fat measurement.",
                color = MutedText, fontSize = 12.sp
            )
            Text(
                "BMR is estimated with the Mifflin–St Jeor equation. Daily calorie maintenance = BMR + your average daily ACTIVE calories " +
                    "from a wearable or other tracker. Enter active calories excluding resting energy; this is an estimate, not a weight-loss target.",
                color = MutedText, fontSize = 12.sp
            )
        }
    }
}

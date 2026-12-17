# Calorie, energy-balance and progress methodology

Everything below is implemented in plain Kotlin under `app/src/main/java/com/fady/fitness/shared/`
and covered by unit tests in `app/src/test/java/com/fady/fitness/shared/CalculationTests.kt`.
All values are **estimates**. Nothing here is a measurement or medical advice.

## 1. Sources

| What | Source |
|---|---|
| Activity MET values | 2024 Adult Compendium of Physical Activities — Herrmann SD, Willis EA, Ainsworth BE, et al. *J Sport Health Sci* 2024;13(1):6–12. Tables at <https://pacompendium.com>. Each intensity in `ActivityLibrary.kt` records its Compendium code. Values the Compendium marks as estimated are tagged `(est.)`. Where no exact row exists, the closest row is used and tagged `closest: <code>`. |
| Resistance-training METs | Compendium conditioning codes 02054 (3.5), 02052 (5.0), 02050 (6.0), circuit 02034 (3.5), 02035 (5.0), 02055 (5.8), 02040 (7.5). |
| Walking/running from speed and grade | ACSM metabolic equations (*ACSM's Guidelines for Exercise Testing and Prescription*): walking VO₂ = 3.5 + 0.1·S + 1.8·S·G; running VO₂ = 3.5 + 0.2·S + 0.9·S·G (S in m/min, G as a fraction). MET = VO₂ ÷ 3.5. |
| BMR | Mifflin–St Jeor (1990). |
| Activity factors | Conventional multipliers: 1.2, 1.375, 1.55, 1.725, 1.9. |
| Weight-change approximation | 7,700 kcal ≈ 1 kg; 3,500 kcal ≈ 1 lb. A planning rule only. |
| Estimated 1RM | Epley: load × (1 + reps/30). |

## 2. Activity calories (always a range)

`kcal/min = MET × 3.5 × body weight (kg) ÷ 200`

1. **Choose the MET.** The most specific information wins:
   - Treadmill walking/running with speed (and incline): the ACSM equation.
   - Outdoor walking, running or cycling with distance and duration: speed is calculated and the matching Compendium speed row is interpolated.
   - Otherwise: the MET of the intensity the user selected (each activity offers 1–15 intensities).
2. **Body weight.** The weight recorded on the log. For older logs without one, the latest weigh-in on or before that date is used. New weigh-ins change estimates for later activities; the weight at logging time is kept on each log.
3. **Range.** Compendium METs describe an average adult. Individual costs vary with fitness, technique, economy and terrain, so the estimate is reported as **MET × 0.85 to MET × 1.15**.
4. **Gross vs net.** Gross includes resting energy. Net subtracts 1 MET for the same duration (energy above rest). Net is what counts in the energy balance, so resting energy is not counted twice.

Example: brisk walking (Compendium 17200, 4.8 MET), 30 min, 85 kg → 214 kcal central, shown as **182–246 kcal gross** (137–202 kcal net).

## 3. Resistance training (session-level range)

Per-set calorie numbers would be falsely precise. All resistance exercises logged on a day form **one session estimate**:

- **Time.** Uses the minutes the user entered. Otherwise: sets × (40 s work + rest seconds).
- **Base MET band** by effort and style:

| Style | Light | Moderate | Vigorous |
|---|---|---|---|
| Traditional sets | 3.0–3.5 | 3.5–5.0 | 5.0–6.0 |
| Circuit / supersets | 3.5–5.0 | 5.0–5.8 | 5.8–7.5 |

- **Exercise mix.** The share of time spent on compound lifts places the session within the band (all isolation = low end, all compound = high end).
- **Density.** Rest ≤60 s × 1.10, ≥180 s × 0.85, linear in between.
- **Uncertainty.** The resulting MET is widened to ±20% because resistance-training cost is much less certain than steady cardio.

## 4. Food logging

Calories come only from what the user enters: per serving × servings, per 100 g × grams ÷ 100, or a typed total. Protein, carbohydrate and fat are optional. If they are left blank they stay blank, and macro totals are shown only for entries that have values. Users can flag their own values as estimated, and these are labelled "(est.)". There is no food database and no network access.

## 5. Energy balance — two methods, never mixed

| Method | Maintenance | Logged exercise |
|---|---|---|
| **Sedentary baseline + logged exercise** (default) | BMR × 1.2 | **Net** exercise calories are added to expenditure |
| **Activity-adjusted TDEE** | BMR × activity factor, or BMR + the wearable's average active calories if entered | Shown for information only. **Not added** |

`deficit = (maintenance + credited exercise) − intake`. A positive value is a deficit and a negative value is a surplus. `exerciseCreditedToExpenditure()` is the single place that applies the rule, and the unit tests confirm that the TDEE method credits zero exercise.

**The daily target never increases with exercise.** Under the baseline method exercise deepens the deficit rather than adding to the food allowance, so users are not prompted to eat back estimated exercise calories.

## 6. Goal plan

- Planned daily deficit = weekly rate (kg) × 7,700 ÷ 7.
- The weekly rate is capped at 1% of body weight or 1 kg, whichever is lower.
- Target = maintenance − deficit, with a floor of 1,200 kcal (women) or 1,500 kcal (men). If the floor applies, the plan is flagged as restrictive. A deficit above 25% of maintenance is also flagged.
- Time to goal = kg to lose × 7,700 ÷ daily deficit. This is labelled approximate. Real loss usually slows because of metabolic adaptation, changes in body size and water shifts.

## 7. Progress feedback

`evaluateProgress()` uses the last 7 days of food logs and estimated balance, training days, a least-squares weight trend (≥3 weigh-ins over ≥10 days in the last 5 weeks), waist change over 8 weeks, and e1RM trends over 6 weeks. Possible results:

- **Needs attention** — average intake below the floor, average deficit above 1,000 kcal/day, weight loss faster than ~1.25% of body weight per week, or a consistent surplus while trying to lose weight. These messages never celebrate and never use guilt language.
- **Not enough information** — fewer than 3 logged food days and fewer than 2 weigh-ins.
- **Making progress, slower than planned** — the scale is flat but other indicators exist (waist ↓, strength ↑). These are worded as *possibilities*: the app never claims fat loss or muscle gain without measurements.
- **On track** — within target on ≥4 logged days and/or a downward weight trend. Celebration messages need the matching evidence: target adherence, the planned weekly deficit reached (while staying within limits), or rising strength.

## 8. Graph definitions

- **Training volume** = Σ load (kg) × reps over externally loaded sets, using each set's own load when a workout session recorded different weights per set. Bodyweight-only sets are excluded.
- **Estimated 1RM** = the best Epley value across a log's sets (each set with its own load).
- **Workout sessions** store the session's real elapsed time, split across exercises in proportion to their set counts. Sessions shorter than 1 minute fall back to the sets × (work + rest) estimate.
- **Sessions**: all resistance work on a day = 1 session; each duration activity = 1 session.
- **Calories consumed** (weekly/monthly view) = average of *logged* days. Unlogged days are never counted as zero.
- **Trend lines** are 5-point moving averages, drawn dashed and labelled "smoothed".

## 9. Weight units (kg / lbs)

- **Storage and calculation unit: kilograms only.** Every saved field (`weightKg`, `loadKg`, `goalWeightKg`, weigh-ins, `bodyWeightKg`) holds kg, and every calculation (BMR, TDEE, BMI, calorie estimates, projections, volume, e1RM) uses kg.
- Conversion constants: 1 lb = 0.45359237 kg (exact by definition) and 1 kg = 2.2046226218 lb. Logic is in `shared/Units.kt`.
- Input: every weight box has a kg/lbs selector beside it. Pounds are converted to kg when the value is saved. Changing the selector relabels the number you typed rather than converting it.
- Reopening: a stored value is shown in the current display unit (rounded to 2 decimals). If that text is left unchanged, the original kg value is kept exactly, so re-saving never introduces rounding drift.
- Display: the global preference (Profile → Units, also on the Goals tab) only affects how kg values are formatted. It is saved in `settings.json`; switching it never rewrites any record.
- Lengths (waist, body measurements) and distance stay metric (cm / km).

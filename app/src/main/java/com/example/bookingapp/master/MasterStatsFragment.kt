package com.example.bookingapp.master

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.example.bookingapp.R
import com.example.bookingapp.databinding.FragmentMasterStatsBinding
import com.example.bookingapp.model.Appointment
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MasterStatsFragment : Fragment() {

    private var _binding: FragmentMasterStatsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MasterViewModel by viewModels()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentMasterStatsBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.allAppointments.observe(viewLifecycleOwner) { appointments ->
            renderStats(appointments)
        }

        viewModel.loadAllAppointments()
    }

    // ── Главный рендер ──────────────────────────────────────────────────────

    private fun renderStats(all: List<Appointment>) {
        val thirtyDaysAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -30) }
        val recent = all.filter { it.dateTime?.toDate()?.after(thirtyDaysAgo.time) == true }

        // Карточка 1: Записей за 30 дней
        binding.tvTotalCount.text = if (all.isNotEmpty()) recent.size.toString() else "0"

        // Карточка 2: Заработок за 30 дней (только completed)
        val earnings = recent.filter { it.status == "completed" }.sumOf { it.price }
        binding.tvEarnings.text = formatMoney(earnings)

        // Карточка 3: % завершённых (из всех, кроме отменённых)
        val nonCancelled = all.filter { it.status != "cancelled" }
        val completed    = all.count  { it.status == "completed" }
        val rate = if (nonCancelled.isNotEmpty())
            "${(completed * 100 / nonCancelled.size)}%" else "—"
        binding.tvCompletionRate.text = rate

        // Бар-чарт: последние 7 дней (рисуем всегда — данные могут быть нулевыми)
        setupBarChart(all)

        // Топ услуги
        setupTopServices(all)

        // По статусам
        setupStatuses(all)
    }

    // ── Бар-чарт 7 дней ─────────────────────────────────────────────────────

    private fun setupBarChart(all: List<Appointment>) {
        val ctx = requireContext()
        val container = binding.llBarChart
        container.removeAllViews()

        val dayFmt = SimpleDateFormat("EE", Locale("ru"))
        val days = (6 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -daysAgo) }
            val label = dayFmt.format(cal.time)
                .take(2).replaceFirstChar { it.uppercase() }
            val count = all.count { apt ->
                apt.dateTime?.toDate()?.let { d ->
                    val ac = Calendar.getInstance().apply { time = d }
                    ac.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR) &&
                    ac.get(Calendar.YEAR)        == cal.get(Calendar.YEAR)
                } == true
            }
            Pair(label, count)
        }

        val maxCount = days.maxOfOrNull { it.second }.takeIf { it != null && it > 0 } ?: 1
        val primaryColor  = ContextCompat.getColor(ctx, R.color.primary)
        val hintColor     = ContextCompat.getColor(ctx, R.color.text_hint)
        val dimColor      = ContextCompat.getColor(ctx, R.color.dark_stroke)
        val maxBarDp      = 62  // max bar height in dp

        days.forEach { (day, count) ->
            // Column — vertical LinearLayout, равная ширина через weight
            val col = LinearLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
                )
                orientation = LinearLayout.VERTICAL
                gravity     = Gravity.CENTER_HORIZONTAL
            }

            // Spacer: занимает всё свободное место сверху, толкая бар вниз
            col.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                )
            })

            // Count label above bar (only if > 0)
            val countLabel = TextView(ctx).apply {
                text      = if (count > 0) count.toString() else ""
                textSize  = 10f
                setTextColor(primaryColor)
                gravity   = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(2) }
            }
            col.addView(countLabel)

            // Bar
            val barHeightDp = if (count > 0) (maxBarDp * count / maxCount).coerceAtLeast(6) else 3
            val bar = View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(barHeightDp)).apply {
                    bottomMargin = dp(4)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(4).toFloat()
                    setColor(if (count > 0) primaryColor else dimColor)
                }
            }
            col.addView(bar)

            // Day label
            val dayLabel = TextView(ctx).apply {
                text      = day
                textSize  = 10f
                setTextColor(hintColor)
                gravity   = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            col.addView(dayLabel)

            container.addView(col)
        }
    }

    // ── Топ услуги ───────────────────────────────────────────────────────────

    private fun setupTopServices(all: List<Appointment>) {
        val ctx       = requireContext()
        val container = binding.llTopServices
        container.removeAllViews()

        val grouped = all.groupBy { it.serviceName }
            .mapValues { it.value.size }
            .entries.sortedByDescending { it.value }
            .take(5)

        val maxCount = grouped.firstOrNull()?.value?.takeIf { it > 0 } ?: 1
        val primaryColor = ContextCompat.getColor(ctx, R.color.primary)
        val hintColor    = ContextCompat.getColor(ctx, R.color.text_hint)
        val dimColor     = ContextCompat.getColor(ctx, R.color.dark_stroke)

        if (grouped.isEmpty()) {
            container.addView(TextView(ctx).apply {
                text      = "Нет данных"
                textSize  = 13f
                setTextColor(hintColor)
            })
            return
        }

        grouped.forEach { (name, count) ->
            // Row: name | bar | count
            val row = LinearLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                orientation = LinearLayout.VERTICAL
            }

            // Label row
            val labelRow = LinearLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(4) }
                orientation = LinearLayout.HORIZONTAL
                gravity     = Gravity.CENTER_VERTICAL
            }
            labelRow.addView(TextView(ctx).apply {
                text      = name.ifBlank { "Услуга" }
                textSize  = 13f
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            labelRow.addView(TextView(ctx).apply {
                text      = "$count зап."
                textSize  = 12f
                setTextColor(primaryColor)
                setPadding(dp(8), 0, 0, 0)
            })
            row.addView(labelRow)

            // Progress bar
            val trackBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(4).toFloat()
                setColor(dimColor)
            }
            val fillBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(4).toFloat()
                setColor(primaryColor)
            }
            // Track
            val track = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(6)
                )
                background = trackBg
            }
            // Fill (width set as fraction of total)
            val fillWidth = (count.toFloat() / maxCount)
            val fill = View(ctx).apply {
                background = fillBg
            }
            track.addView(fill)
            // Set fill width after layout
            track.post {
                val totalWidth = track.width
                fill.layoutParams = FrameLayout.LayoutParams(
                    (totalWidth * fillWidth).toInt().coerceAtLeast(dp(4)), dp(6)
                )
            }
            row.addView(track)

            container.addView(row)
        }
    }

    // ── По статусам ─────────────────────────────────────────────────────────

    private fun setupStatuses(all: List<Appointment>) {
        val ctx       = requireContext()
        val container = binding.llStatuses
        container.removeAllViews()

        data class StatusRow(val label: String, val status: String, val colorRes: Int, val emoji: String)

        val rows = listOf(
            StatusRow("Завершено",    "completed", R.color.status_confirmed, "✅"),
            StatusRow("Подтверждено", "confirmed", R.color.status_confirmed, "🟢"),
            StatusRow("Ожидает",      "pending",   R.color.status_pending,   "🟡"),
            StatusRow("Отменено",     "cancelled", R.color.status_cancelled, "🔴")
        )

        val total = all.size.takeIf { it > 0 } ?: 1

        rows.forEach { info ->
            val count   = all.count { it.status == info.status }
            val percent = count * 100 / total
            val color   = ContextCompat.getColor(ctx, info.colorRes)

            val row = LinearLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
                orientation = LinearLayout.HORIZONTAL
                gravity     = Gravity.CENTER_VERTICAL
            }

            // Dot
            row.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                    marginEnd = dp(10)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                }
            })

            // Label
            row.addView(TextView(ctx).apply {
                text      = info.label
                textSize  = 13f
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })

            // Count + percent
            row.addView(TextView(ctx).apply {
                text      = "$count ($percent%)"
                textSize  = 13f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(color)
                gravity   = Gravity.END
            })

            container.addView(row)
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun formatMoney(amount: Double): String {
        return when {
            amount >= 1_000_000 -> "${(amount / 1_000_000).let { "%.1f".format(it) }}M"
            amount >= 1_000     -> "${(amount / 1_000).let { "%.0f".format(it) }}K"
            else                -> "${amount.toInt()}"
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

package com.example.bookingapp.admin

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import com.example.bookingapp.model.Appointment
import com.example.bookingapp.model.Master
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

/**
 * Генерирует PDF-отчёт по мастеру за период.
 * Использует встроенный android.graphics.pdf.PdfDocument — без внешних библиотек.
 */
class MasterReportGenerator(
    private val context: Context,
    private val businessName: String
) {

    // ─── Константы страницы ──────────────────────────────────────────────────
    companion object {
        private const val PAGE_W    = 595
        private const val PAGE_H    = 842
        private const val MARGIN    = 40f
        private const val USABLE_W  = PAGE_W - 2 * MARGIN   // 515
        private const val HEADER_H  = 135f
        private const val ROW_H     = 28f
        private const val FOOTER_H  = 32f
    }

    // ─── Цвета ───────────────────────────────────────────────────────────────
    private val cHeader   = Color.parseColor("#0F0C29")
    private val cAccent   = Color.parseColor("#7C4DFF")
    private val cAccentLt = Color.parseColor("#EDE8FF")
    private val cDark     = Color.parseColor("#111827")
    private val cGray     = Color.parseColor("#6B7280")
    private val cDivider  = Color.parseColor("#E5E7EB")
    private val cStatsBg  = Color.parseColor("#F9FAFB")
    private val cGreen    = Color.parseColor("#10B981")
    private val cRed      = Color.parseColor("#EF4444")
    private val cYellow   = Color.parseColor("#F59E0B")
    private val cBlue     = Color.parseColor("#3B82F6")

    // ─── Форматы дат ─────────────────────────────────────────────────────────
    private val fmtDate     = SimpleDateFormat("dd.MM.yyyy", Locale("ru"))
    private val fmtDateTime = SimpleDateFormat("dd.MM.yy HH:mm", Locale("ru"))

    // ─── Колонки таблицы (ширина в px) ───────────────────────────────────────
    data class Col(val title: String, val width: Float)
    private val cols = listOf(
        Col("ДАТА И ВРЕМЯ", 105f),
        Col("КЛИЕНТ",       115f),
        Col("УСЛУГА",       155f),
        Col("СУММА",         80f),
        Col("СТАТУС",        60f)
    )

    // ─── Публичный метод генерации ────────────────────────────────────────────
    fun generate(
        master: Master,
        appointments: List<Appointment>,
        periodStart: Date,
        periodEnd:   Date
    ): File {
        val doc = PdfDocument()
        val sorted = appointments.sortedBy { it.dateTime?.toDate() }

        var pageNum = 1
        var page = newPage(doc, pageNum)
        var cv   = page.canvas

        // Шапка — только на первой странице
        var y = drawHeader(cv, master, periodStart, periodEnd)
        y = drawStats(cv, y, appointments)
        y = drawTableHead(cv, y)

        // Строки таблицы с пагинацией
        sorted.forEachIndexed { idx, appt ->
            if (y + ROW_H > PAGE_H - FOOTER_H - 10f) {
                drawFooter(cv, businessName, pageNum)
                doc.finishPage(page)
                pageNum++
                page = newPage(doc, pageNum)
                cv   = page.canvas
                y    = drawTableHead(cv, 30f)
            }
            y = drawRow(cv, y, appt, idx % 2 == 0)
        }

        // Пустое состояние
        if (sorted.isEmpty()) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = cGray; p.textSize = 11f; p.typeface = Typeface.DEFAULT
            cv.drawText("За выбранный период записей не найдено", MARGIN, y + 20f, p)
        }

        drawFooter(cv, businessName, pageNum)
        doc.finishPage(page)

        // Сохраняем в кэш
        val fname = "report_${sanitize(master.name)}_${System.currentTimeMillis()}.pdf"
        val file  = File(context.cacheDir, fname)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // ─── Шапка документа ─────────────────────────────────────────────────────
    private fun drawHeader(cv: Canvas, master: Master, start: Date, end: Date): Float {
        val p = paint()

        // Тёмный фон шапки
        p.color = cHeader
        cv.drawRect(0f, 0f, PAGE_W.toFloat(), HEADER_H, p)

        // Акцентная полоса слева
        p.color = cAccent
        cv.drawRect(0f, 0f, 5f, HEADER_H, p)

        // Gradient-like overlay (светлая полоса справа)
        val shader = LinearGradient(
            PAGE_W * 0.5f, 0f, PAGE_W.toFloat(), 0f,
            Color.TRANSPARENT, Color.parseColor("#1A7C4DFF"),
            Shader.TileMode.CLAMP
        )
        p.shader = shader; p.color = Color.WHITE
        cv.drawRect(0f, 0f, PAGE_W.toFloat(), HEADER_H, p)
        p.shader = null

        // Название бизнеса (верх справа)
        p.color = Color.parseColor("#88FFFFFF"); p.textSize = 8f
        p.typeface = Typeface.DEFAULT
        val bizW = p.measureText(businessName.uppercase())
        cv.drawText(businessName.uppercase(), PAGE_W - MARGIN - bizW, 18f, p)

        // Метка раздела
        p.color = Color.parseColor("#AAAAFF"); p.textSize = 8.5f
        p.typeface = Typeface.DEFAULT
        letterSpacedText(cv, "ОТЧЁТ ПО МАСТЕРУ", MARGIN, 26f, p)

        // Имя мастера
        p.color = Color.WHITE; p.textSize = 21f
        p.typeface = Typeface.DEFAULT_BOLD
        cv.drawText(master.name, MARGIN, 58f, p)

        // Специализация
        p.color = Color.parseColor("#BBBBFF"); p.textSize = 11f
        p.typeface = Typeface.DEFAULT
        cv.drawText(master.specialization.ifBlank { "Мастер" }, MARGIN, 77f, p)

        // Период
        p.color = Color.parseColor("#88FFFFFF"); p.textSize = 9.5f
        val period = "${fmtDate.format(start)} — ${fmtDate.format(end)}"
        cv.drawText("Период: $period", MARGIN, 95f, p)

        // Дата генерации
        val gen = "Сформировано: ${fmtDate.format(Date())}"
        val genW = p.measureText(gen)
        cv.drawText(gen, PAGE_W - MARGIN - genW, 120f, p)

        // Разделитель
        p.color = Color.parseColor("#33FFFFFF"); p.strokeWidth = 1f
        cv.drawLine(MARGIN, HEADER_H - 1f, PAGE_W - MARGIN, HEADER_H - 1f, p)

        return HEADER_H + 14f
    }

    // ─── Блок статистики ──────────────────────────────────────────────────────
    private fun drawStats(cv: Canvas, startY: Float, appts: List<Appointment>): Float {
        val p = paint()

        val total     = appts.size
        val completed = appts.count { it.status == "completed" }
        val cancelled = appts.count { it.status == "cancelled" }
        val pending   = appts.count { it.status == "pending" || it.status == "confirmed" }
        val revenue   = appts.filter { it.status == "completed" }.sumOf { it.price }
        val avgCheck  = if (completed > 0) revenue / completed else 0.0

        // Метка блока
        p.color = cGray; p.textSize = 8f; p.typeface = Typeface.DEFAULT
        letterSpacedText(cv, "СТАТИСТИКА ЗА ПЕРИОД", MARGIN, startY, p)

        val boxY = startY + 8f
        val boxH = 54f
        val gap  = 7f
        val boxW = (USABLE_W - gap * 4) / 5f

        data class S(val label: String, val value: String, val color: Int)
        val stats = listOf(
            S("Всего",     "$total",              cBlue),
            S("Завершено", "$completed",           cGreen),
            S("Отменено",  "$cancelled",           cRed),
            S("Ожидает",   "$pending",             cYellow),
            S("Выручка",   "${revenue.toInt()} ₸", cAccent)
        )

        stats.forEachIndexed { i, s ->
            val bx = MARGIN + i * (boxW + gap)

            // Фон карточки
            p.color = cStatsBg
            cv.drawRoundRect(RectF(bx, boxY, bx + boxW, boxY + boxH), 8f, 8f, p)

            // Цветная линия сверху
            p.color = s.color
            cv.drawRoundRect(RectF(bx, boxY, bx + boxW, boxY + 3.5f), 2f, 2f, p)

            // Значение
            p.color = cDark; p.textSize = 15f; p.typeface = Typeface.DEFAULT_BOLD
            val vW = p.measureText(s.value)
            cv.drawText(s.value, bx + (boxW - vW) / 2f, boxY + 29f, p)

            // Подпись
            p.color = cGray; p.textSize = 7.5f; p.typeface = Typeface.DEFAULT
            val lW = p.measureText(s.label)
            cv.drawText(s.label, bx + (boxW - lW) / 2f, boxY + 43f, p)
        }

        // Средний чек
        val infoY = boxY + boxH + 10f
        p.color = cGray; p.textSize = 9f
        cv.drawText("Средний чек:  ${avgCheck.toInt()} ₸", MARGIN, infoY, p)

        // Горизонтальный разделитель
        val divY = infoY + 14f
        p.color = cDivider; p.strokeWidth = 1f
        cv.drawLine(MARGIN, divY, PAGE_W - MARGIN, divY, p)

        return divY + 10f
    }

    // ─── Заголовок таблицы ────────────────────────────────────────────────────
    private fun drawTableHead(cv: Canvas, y: Float): Float {
        val p = paint()
        val h = 20f

        p.color = cAccentLt
        cv.drawRect(MARGIN, y, PAGE_W - MARGIN, y + h, p)

        p.color = cAccent; p.textSize = 8f; p.typeface = Typeface.DEFAULT_BOLD
        var x = MARGIN + 5f
        cols.forEach { col ->
            cv.drawText(col.title, x, y + 14f, p)
            x += col.width
        }

        return y + h + 2f
    }

    // ─── Строка таблицы ───────────────────────────────────────────────────────
    private fun drawRow(cv: Canvas, y: Float, appt: Appointment, even: Boolean): Float {
        val p = paint()

        // Фон строки
        p.color = if (even) Color.WHITE else Color.parseColor("#FAFAFA")
        cv.drawRect(MARGIN, y, PAGE_W - MARGIN, y + ROW_H, p)

        val tY = y + ROW_H - 9f   // базовая линия текста
        var x  = MARGIN + 5f

        // Дата и время
        p.color = cDark; p.textSize = 8.5f; p.typeface = Typeface.DEFAULT_BOLD
        val dt = appt.dateTime?.toDate()?.let { fmtDateTime.format(it) } ?: "—"
        cv.drawText(dt, x, tY, p); x += cols[0].width

        // Клиент
        p.typeface = Typeface.DEFAULT; p.color = cDark
        cv.drawText(cut(appt.clientName.ifBlank { "—" }, 14), x, tY, p); x += cols[1].width

        // Услуга
        p.color = cGray
        cv.drawText(cut(appt.serviceName, 19), x, tY, p); x += cols[2].width

        // Сумма
        p.color = cDark; p.typeface = Typeface.DEFAULT_BOLD
        cv.drawText("${appt.price.toInt()} ₸", x, tY, p); x += cols[3].width

        // Статус-бейдж
        val (label, color) = when (appt.status) {
            "completed" -> "✓ Завершено" to cGreen
            "cancelled" -> "✗ Отменено"  to cRed
            "confirmed" -> "✓ Подтвержд" to cBlue
            else        -> "● Ожидает"   to cYellow
        }
        p.color = color; p.textSize = 7.5f; p.typeface = Typeface.DEFAULT
        cv.drawText(label, x, tY, p)

        // Нижний разделитель строки
        p.color = cDivider; p.strokeWidth = 0.5f
        cv.drawLine(MARGIN, y + ROW_H, PAGE_W - MARGIN, y + ROW_H, p)

        return y + ROW_H
    }

    // ─── Подвал ───────────────────────────────────────────────────────────────
    private fun drawFooter(cv: Canvas, biz: String, page: Int) {
        val p = paint()
        val y = PAGE_H - 18f

        p.color = cDivider; p.strokeWidth = 0.8f
        cv.drawLine(MARGIN, y - 8f, PAGE_W - MARGIN, y - 8f, p)

        p.color = cGray; p.textSize = 7.5f; p.typeface = Typeface.DEFAULT
        cv.drawText("$biz • Автоматически сформированный отчёт", MARGIN, y, p)

        val pgTxt = "Стр. $page"
        val pgW   = p.measureText(pgTxt)
        cv.drawText(pgTxt, PAGE_W - MARGIN - pgW, y, p)
    }

    // ─── Вспомогательные ─────────────────────────────────────────────────────
    private fun newPage(doc: PdfDocument, num: Int): PdfDocument.Page {
        val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, num).create()
        return doc.startPage(info)
    }

    private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Имитация letter-spacing для Android Canvas (нет нативного) */
    private fun letterSpacedText(cv: Canvas, text: String, x: Float, y: Float, p: Paint) {
        var cx = x
        text.forEach { ch ->
            cv.drawText(ch.toString(), cx, y, p)
            cx += p.measureText(ch.toString()) + 0.8f
        }
    }

    private fun cut(s: String, max: Int) =
        if (s.length <= max) s else s.take(max - 1) + "…"

    private fun sanitize(s: String) =
        s.replace(Regex("[^а-яА-Яa-zA-Z0-9]"), "_").take(20)
}

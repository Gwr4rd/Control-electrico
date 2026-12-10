package com.gerar.controlelectrico

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.List
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.gerar.controlelectrico.domain.PaymentBalance
import com.gerar.controlelectrico.domain.PaymentResult
import com.gerar.controlelectrico.domain.PeriodSummary
import com.gerar.controlelectrico.domain.ServiceExpense
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

internal fun PaymentResult.roundingAdjustment(): Double? =
    (finalTotalWithServices - finalTotal - serviceShare).takeIf { kotlin.math.abs(it) >= 0.005 }

internal fun PaymentResult.electricDetail(): List<Pair<String, Double>> = buildList {
    add("Energía consumida" to energyAmount)
    if (fixedChargeShare != 0.0) add("Cargo fijo" to fixedChargeShare)
    if (maintenanceShare != 0.0) add("Mantenimiento y reposición" to maintenanceShare)
    if (lightingShare != 0.0) add("Alumbrado público" to lightingShare)
    if (igv != 0.0) add("IGV" to igv)
    if (ruralElectrification != 0.0) add("Electrificación rural (Ley N° 28749)" to ruralElectrification)
    val adjustment = finalTotal - totalBeforeRounding
    if (kotlin.math.abs(adjustment) >= 0.005)
        add((if (isResidual) "Ajuste al saldo residual" else "Redondeo histórico") to adjustment)
}

internal fun buildSummaryImageIntent(
    context: Context,
    period: String,
    result: PaymentResult,
    balance: PaymentBalance?,
    activeServices: List<ServiceExpense>,
    chartPoints: List<ConsumptionPoint>
): Intent {
    val userServices = activeServices
        .map { service -> service to serviceShareForUser(service, result.userId) }
        .filter { (_, amount) -> amount > 0.0 }
    val previousDebts = balance?.previousDebtItems.orEmpty()
    val totalToPay = balance?.outstandingAmount()
        ?: result.finalTotalWithServices
    val details = result.electricDetail()
    val rowCount = 6 + details.size + userServices.size + previousDebts.size +
        if ((balance?.amountPaid ?: 0.0) > 0.0) 1 else 0
    val width = 1080
    val points = chartPoints.takeLast(12)
    val height = maxOf(1240, 720 + rowCount * 82) + if (points.isEmpty()) 0 else 250
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val green = android.graphics.Color.rgb(27, 137, 83)
    val darkGreen = android.graphics.Color.rgb(16, 96, 59)
    val textColor = android.graphics.Color.rgb(30, 39, 34)
    val muted = android.graphics.Color.rgb(103, 116, 109)
    val line = android.graphics.Color.rgb(222, 229, 225)
    val surface = android.graphics.Color.WHITE
    val background = android.graphics.Color.rgb(244, 247, 245)

    fun configureText(
        size: Float,
        color: Int = textColor,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.textSize = size
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.textAlign = align
    }

    fun fittedText(value: String, maxWidth: Float): String {
        if (paint.measureText(value) <= maxWidth) return value
        var shortened = value
        while (shortened.length > 3 && paint.measureText("$shortened...") > maxWidth) {
            shortened = shortened.dropLast(1)
        }
        return "$shortened..."
    }

    fun drawRow(label: String, value: String, y: Float, important: Boolean = false): Float {
        configureText(if (important) 31f else 27f, if (important) darkGreen else textColor, important)
        canvas.drawText(fittedText(label, 620f), 84f, y, paint)
        configureText(if (important) 33f else 28f, if (important) darkGreen else textColor, true, Paint.Align.RIGHT)
        canvas.drawText(fittedText(value, 300f), width - 84f, y, paint)
        if (!important) {
            paint.color = line
            paint.strokeWidth = 2f
            canvas.drawLine(84f, y + 25f, width - 84f, y + 25f, paint)
        }
        return y + if (important) 88f else 72f
    }

    canvas.drawColor(background)
    paint.color = green
    paint.style = Paint.Style.FILL
    canvas.drawRect(0f, 0f, width.toFloat(), 230f, paint)

    configureText(48f, android.graphics.Color.WHITE, true)
    canvas.drawText("Control Eléctrico", 64f, 82f, paint)
    configureText(27f, android.graphics.Color.WHITE)
    canvas.drawText("Resumen individual de pago", 64f, 130f, paint)
    configureText(26f, android.graphics.Color.WHITE, true, Paint.Align.RIGHT)
    canvas.drawText(period, width - 64f, 82f, paint)

    paint.color = surface
    canvas.drawRoundRect(
        RectF(48f, 178f, width - 48f, height - 74f),
        34f,
        34f,
        paint
    )

    configureText(42f, textColor, true)
    canvas.drawText(
        fittedText(result.userName.ifBlank { result.userId }, 870f),
        84f,
        270f,
        paint
    )
    configureText(24f, muted)
    val userLine = listOf(result.userId, result.internalMeter)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    canvas.drawText(fittedText(userLine, 850f), 84f, 314f, paint)

    var y = 385f
    configureText(25f, green, true)
    canvas.drawText("DETALLE DEL PERIODO", 84f, y, paint)
    y += 60f
    y = drawRow("Consumo en kWh", result.consumptionKwh.kwh(), y)
    details.forEach { (label, amount) -> y = drawRow(label, amount.money(), y) }
    y = drawRow("Total por consumo eléctrico", result.finalTotal.money(), y, important = true)

    if (userServices.isNotEmpty()) {
        y += 18f
        configureText(25f, green, true)
        canvas.drawText("SERVICIOS", 84f, y, paint)
        y += 58f
        userServices.forEach { (service, amount) ->
            y = drawRow(service.summaryServiceName(), amount.money(), y)
        }
    }

    result.roundingAdjustment()?.let { y = drawRow("Redondeo final", it.money(), y) }

    if (previousDebts.isNotEmpty()) {
        y += 18f
        configureText(25f, green, true)
        canvas.drawText("DEUDAS ANTERIORES", 84f, y, paint)
        y += 58f
        previousDebts.forEach { debt ->
            y = drawRow("Periodo ${debt.period}", debt.remainingAmount.money(), y)
        }
    }

    balance?.let {
        y += 10f
        y = drawRow("Estado de pago", it.status.displayName(), y)
        if (it.amountPaid > 0.0) {
            y = drawRow("Monto pagado", it.amountPaid.money(), y)
        }
    }

    y += 20f
    paint.color = android.graphics.Color.rgb(225, 244, 233)
    canvas.drawRoundRect(
        RectF(76f, y - 42f, width - 76f, y + 72f),
        24f,
        24f,
        paint
    )
    configureText(27f, darkGreen, true)
    canvas.drawText("TOTAL A PAGAR", 104f, y + 25f, paint)
    configureText(42f, darkGreen, true, Paint.Align.RIGHT)
    canvas.drawText(totalToPay.money(), width - 104f, y + 29f, paint)

    if (points.isNotEmpty()) {
        val top = y + 150f
        val baseline = top + 110f
        val slot = (width - 168f) / points.size
        val maxKwh = points.maxOf { it.kwh }.coerceAtLeast(1.0)
        configureText(25f, textColor, true)
        canvas.drawText("Consumo mensual (kWh)", 84f, top - 22f, paint)
        paint.color = line
        canvas.drawLine(84f, baseline, width - 84f, baseline, paint)
        points.forEachIndexed { i, point ->
            val center = 84f + (i + 0.5f) * slot
            val halfWidth = minOf(10f, slot * 0.18f)
            paint.color = android.graphics.Color.rgb(48, 94, 169)
            canvas.drawRect(center - halfWidth, baseline - (110f * point.kwh / maxKwh).toFloat(),
                center + halfWidth, baseline, paint)
            configureText(18f, muted, align = Paint.Align.CENTER)
            canvas.drawText(point.period.takeLast(5), center, baseline + 24f, paint)
        }
    }

    configureText(21f, muted, false, Paint.Align.CENTER)
    canvas.drawText(
        "Generado por Control Eléctrico · ${LocalDate.now()}",
        width / 2f,
        height - 28f,
        paint
    )

    val directory = File(context.cacheDir, "shared_summaries").apply { mkdirs() }
    directory.listFiles()?.filter { it.isFile }?.forEach { it.delete() }
    val file = File(
        directory,
        "resumen_${period}_${result.userId.fileNameSafe()}.png"
    )
    file.outputStream().use { output ->
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
            "No se pudo crear la imagen."
        }
    }
    bitmap.recycle()

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
            Intent.EXTRA_TEXT,
            "Resumen ${result.userName.ifBlank { result.userId }} · $period · Total ${totalToPay.money()}"
        )
        clipData = ClipData.newUri(context.contentResolver, "Resumen Control Eléctrico", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(shareIntent, "Compartir resumen")
}

internal fun buildSummaryPdfBytes(
    period: String,
    userLabel: String,
    summary: PeriodSummary,
    results: List<PaymentResult>,
    activeServices: List<ServiceExpense>,
    chartPoints: List<ConsumptionPoint>,
    selectedUserId: String,
    paymentBalances: Map<Pair<String, String>, PaymentBalance>
): ByteArray {
    val document = PdfDocument()
    val pageWidth = 595f
    val pageHeight = 842f
    val margin = 40f
    val green = android.graphics.Color.rgb(24, 160, 94)
    val ink = android.graphics.Color.rgb(30, 41, 48)
    val muted = android.graphics.Color.rgb(98, 111, 120)
    val soft = android.graphics.Color.rgb(241, 247, 244)
    val pale = android.graphics.Color.rgb(248, 250, 251)
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = 11f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = 10f
    }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        textSize = 9f
    }
    val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = 10f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    var pageNumber = 1
    var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
    var pdfCanvas = page.canvas
    var y = 0f

    fun fitText(text: String, maxWidth: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxWidth) return text
        var shortened = text
        while (shortened.length > 3 && paint.measureText("$shortened...") > maxWidth) {
            shortened = shortened.dropLast(1)
        }
        return "$shortened..."
    }

    fun drawHeader() {
        fillPaint.color = green
        pdfCanvas.drawRect(0f, 0f, pageWidth, 96f, fillPaint)
        pdfCanvas.drawText("Control Eléctrico", margin, 42f, titlePaint)
        val subtitlePaint = Paint(mutedPaint).apply { color = android.graphics.Color.WHITE }
        pdfCanvas.drawText("Resumen de consumo, servicios y pagos", margin, 65f, subtitlePaint)
        val periodPaint = Paint(sectionPaint).apply { color = android.graphics.Color.WHITE }
        val periodText = period.ifBlank { "Sin periodo" }
        pdfCanvas.drawText(
            periodText,
            pageWidth - margin - periodPaint.measureText(periodText),
            46f,
            periodPaint
        )
        y = 118f
    }

    fun drawFooter() {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(225, 230, 233)
            strokeWidth = 1f
        }
        pdfCanvas.drawLine(margin, pageHeight - 30f, pageWidth - margin, pageHeight - 30f, linePaint)
        val generated = "Generado ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}"
        pdfCanvas.drawText(generated, margin, pageHeight - 14f, mutedPaint)
        val pageText = "Página $pageNumber"
        pdfCanvas.drawText(
            pageText,
            pageWidth - margin - mutedPaint.measureText(pageText),
            pageHeight - 14f,
            mutedPaint
        )
    }

    fun newPage() {
        drawFooter()
        document.finishPage(page)
        pageNumber += 1
        page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
        pdfCanvas = page.canvas
        drawHeader()
    }

    fun ensureSpace(height: Float) {
        if (y + height > pageHeight - 46f) newPage()
    }

    fun drawSection(title: String) {
        ensureSpace(30f)
        y += 6f
        fillPaint.color = soft
        pdfCanvas.drawRoundRect(margin, y, pageWidth - margin, y + 25f, 6f, 6f, fillPaint)
        pdfCanvas.drawText(title, margin + 10f, y + 17f, sectionPaint)
        y += 36f
    }

    fun drawRow(
        label: String,
        value: String,
        important: Boolean = false,
        indent: Float = 0f
    ) {
        ensureSpace(if (important) 24f else 19f)
        val labelPaint = if (important) sectionPaint else bodyPaint
        val rightPaint = if (important) sectionPaint else valuePaint
        pdfCanvas.drawText(
            fitText(label, 330f - indent, labelPaint),
            margin + indent,
            y,
            labelPaint
        )
        pdfCanvas.drawText(
            fitText(value, 145f, rightPaint),
            pageWidth - margin - rightPaint.measureText(fitText(value, 145f, rightPaint)),
            y,
            rightPaint
        )
        y += if (important) 22f else 18f
    }

    fun drawDebtItems(balance: PaymentBalance) {
        if (balance.previousDebtItems.isEmpty()) return
        drawSection("Deudas de periodos anteriores")
        balance.previousDebtItems.forEach { item ->
            val paid = (item.originalAmount - item.remainingAmount).coerceAtLeast(0.0)
            val detail = if (paid > 0.005) {
                "Periodo ${item.period} - abonado ${paid.money()}"
            } else {
                "Periodo ${item.period} - sin abonos"
            }
            drawRow(detail, item.remainingAmount.money(), indent = 6f)
        }
        drawRow("Total de deuda anterior", balance.previousBalance.money(), important = true)
    }

    fun drawPaymentState(balance: PaymentBalance, fallbackTotal: Double) {
        drawSection("Estado del pago")
        drawRow("Estado registrado", balance.status.displayName())
        if (balance.amountPaid > 0.0) drawRow("Pago aplicado", balance.amountPaid.money())
        drawRow(
            "Total por pagar",
            balance.outstandingAmount().money(),
            important = true
        )
        if (balance.totalDue <= 0.0) drawRow("Total del periodo", fallbackTotal.money())
    }

    drawHeader()
    ensureSpace(70f)
    fillPaint.color = pale
    pdfCanvas.drawRoundRect(margin, y, pageWidth - margin, y + 62f, 8f, 8f, fillPaint)
    pdfCanvas.drawText("VISTA DEL RESUMEN", margin + 14f, y + 19f, mutedPaint)
    val subject = if (selectedUserId == ALL_USERS_OPTION) "Todos los usuarios" else userLabel
    val subjectPaint = Paint(sectionPaint).apply { textSize = 13f }
    pdfCanvas.drawText(fitText(subject, 320f, subjectPaint), margin + 14f, y + 43f, subjectPaint)
    val headlineTotal = if (selectedUserId == ALL_USERS_OPTION) {
        results.sumOf { result ->
            paymentBalances[period to result.userId]?.outstandingAmount()
                ?: result.finalTotalWithServices
        }
    } else {
        results.firstOrNull()?.let { result ->
            paymentBalances[period to result.userId]?.outstandingAmount()
                ?: result.finalTotalWithServices
        } ?: 0.0
    }
    val totalPaint = Paint(titlePaint).apply {
        color = green
        textSize = 18f
    }
    val totalText = headlineTotal.money()
    pdfCanvas.drawText(
        totalText,
        pageWidth - margin - 14f - totalPaint.measureText(totalText),
        y + 43f,
        totalPaint
    )
    y += 78f

    if (selectedUserId != ALL_USERS_OPTION) {
        val result = results.firstOrNull()
        if (result != null) {
            val userServiceShares = activeServices
                .map { service -> service to serviceShareForUser(service, result.userId) }
                .filter { (_, amount) -> amount > 0.0 }
            drawSection("Detalle del usuario")
            drawRow("Consumo en kWh", result.consumptionKwh.kwh())
            result.electricDetail().forEach { (label, amount) -> drawRow(label, amount.money(), indent = 6f) }
            drawRow("Total a pagar por consumo eléctrico", result.finalTotal.money())
            if (userServiceShares.isNotEmpty()) {
                userServiceShares.forEach { (service, amount) ->
                    drawRow(service.summaryServiceName(), amount.money(), indent = 6f)
                }
            }
            result.roundingAdjustment()?.let { drawRow("Redondeo final", it.money()) }
            val balance = paymentBalances[period to result.userId]
            if (balance != null) {
                drawRow("Total del periodo", balance.currentPeriodAmount.money(), important = true)
                drawDebtItems(balance)
                drawPaymentState(balance, result.finalTotalWithServices)
            } else {
                drawRow("Total a pagar", result.finalTotalWithServices.money(), important = true)
            }
        } else {
            drawSection("Detalle del usuario")
            drawRow("Estado", "Sin datos para el usuario seleccionado")
        }
    } else {
        drawSection("Datos del periodo")
        drawRow("Estado residual", summary.residualStatus)
        drawRow("Usuarios del periodo", summary.participants.toString())
        if (summary.thresholdKwhPerUser > 0.0) {
            drawRow("Umbral individual", summary.thresholdKwhPerUser.kwh())
        }
        drawRow("Cargos fijos por usuario", summary.fixedChargesPerUser.money())
        drawRow(
            "Electrificación Rural (Ley N° 28749) por usuario",
            summary.ruralElectrificationPerUser.money()
        )
        if (activeServices.isNotEmpty()) {
            drawSection("Servicios adicionales")
            activeServices.forEach { service ->
                val mode = if (service.splitCost) "dividido" else "sin dividir"
                drawRow("${service.name} ($mode)", service.amount.money(), indent = 6f)
            }
        }

        drawSection("Detalle por usuario")
        results.forEach { result ->
            val balance = paymentBalances[period to result.userId]
            ensureSpace(76f + (balance?.previousDebtItems?.size ?: 0) * 18f)
            drawRow(
                "${result.userId} - ${result.userName.ifBlank { "Sin nombre" }}",
                balance?.outstandingAmount()?.money() ?: result.finalTotalWithServices.money(),
                important = true
            )
            drawRow("Consumo", result.consumptionKwh.kwh(), indent = 8f)
            drawRow("Electricidad", result.finalTotal.money(), indent = 8f)
            if (result.serviceShare > 0.0) drawRow("Servicios", result.serviceShare.money(), indent = 8f)
            if (balance != null) {
                balance.previousDebtItems.forEach { item ->
                    drawRow("Deuda ${item.period}", item.remainingAmount.money(), indent = 8f)
                }
                drawRow("Estado", balance.status.displayName(), indent = 8f)
            }
            y += 4f
        }
    }

    if (chartPoints.isNotEmpty()) ensureSpace(198f)
    drawSection("Gráfico de consumo")
    if (chartPoints.isEmpty()) {
        drawRow("Estado", "Sin datos suficientes para graficar")
    } else {
        val points = chartPoints.takeLast(12)
        ensureSpace(158f)
        val chartLeft = margin + 8f
        val chartTop = y + 4f
        val chartWidth = pageWidth - margin * 2 - 16f
        val chartHeight = 105f
        val chartBottom = chartTop + chartHeight
        val maxKwh = (points.maxOfOrNull { it.kwh } ?: 0.0).coerceAtLeast(1.0)
        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(120, 130, 138)
            strokeWidth = 1.2f
        }
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(48, 94, 169)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(70, 80, 86)
            textSize = 8f
        }
        val slot = chartWidth / points.size
        val barWidth = minOf(12f, slot * 0.38f)

        pdfCanvas.drawLine(chartLeft, chartBottom, chartLeft + chartWidth, chartBottom, axisPaint)
        pdfCanvas.drawLine(chartLeft, chartTop, chartLeft, chartBottom, axisPaint)
        points.forEachIndexed { index, point ->
            val ratio = (point.kwh / maxKwh).coerceIn(0.0, 1.0).toFloat()
            val left = chartLeft + (index + 0.5f) * slot - barWidth / 2
            val barHeight = chartHeight * ratio
            pdfCanvas.drawRect(left, chartBottom - barHeight, left + barWidth, chartBottom, barPaint)
            val label = point.period.takeLast(5)
            pdfCanvas.drawText(
                label,
                left + (barWidth - labelPaint.measureText(label)) / 2f,
                chartBottom + 14f,
                labelPaint
            )
        }
        pdfCanvas.drawText("Máximo: ${maxKwh.kwh()}", chartLeft, chartBottom + 31f, mutedPaint)
        y = chartBottom + 40f
    }

    drawFooter()
    document.finishPage(page)
    val output = ByteArrayOutputStream()
    document.writeTo(output)
    document.close()
    return output.toByteArray()
}

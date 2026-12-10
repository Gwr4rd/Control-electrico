package com.gerar.controlelectrico.data

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gerar.controlelectrico.*
import com.gerar.controlelectrico.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfFlowTest {
    @Test fun contrastsOriginalAndParsesMonthlyTotalInsteadOfOutstandingTotal() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("ocr-test", ".pdf", ctx.cacheDir)
        try {
            val doc = PdfDocument()
            try {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(600, 800, 1).create())
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f }
                page.canvas.drawText("Cargo Fijo", 55f, 140f, paint)
                page.canvas.drawText("2.15", 470f, 140f, paint)
                page.canvas.drawText("TOTAL DEL MES", 55f, 200f, paint)
                page.canvas.drawText("49.35", 470f, 200f, paint)
                page.canvas.drawText("TOTAL A PAGAR", 55f, 280f, paint)
                page.canvas.drawText("70.00", 470f, 280f, paint)
                doc.finishPage(page)
                file.outputStream().use { doc.writeTo(it) }
            } finally { doc.close() }
            val scan = PdfReceiptReader.readReceipt(ctx, Uri.fromFile(file))
            assertTrue(scan.preview.width > 0)
            assertEquals(49.35, scan.data.monthlyBill!!, 0.001)
            assertEquals(2.15, scan.data.fixedCharge!!, 0.001)
            assertTrue("Fecha lectura exterior" in scan.uncertain)
        } finally { file.delete() }
    }

    @Test fun exportedSummaryOpensInAndroidPdfRenderer() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val period = "2025-01"
        val bill = MonthlyReceipt(period, "", "", 10.0, 10.0, 1.0, 1.0, 0.0, 0.0, 0.0, 0.0)
        val user = ElectricUser("A", "Prueba", "M1", true, true)
        val summary = ElectricCalculator.calculatePeriod(period, listOf(user), bill, emptyList())
        val chooser = buildSummaryImageIntent(ctx, period, summary.results.single(), null, emptyList(), listOf(ConsumptionPoint(period, 10.0)))
        val send = chooser.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        val image = send.getParcelableExtra<Uri>(android.content.Intent.EXTRA_STREAM)!!
        ctx.contentResolver.openInputStream(image)!!.use { stream ->
            val bitmap = android.graphics.BitmapFactory.decodeStream(stream)
            assertEquals(1080, bitmap.width)
            assertTrue(bitmap.height > bitmap.width)
            val blue = android.graphics.Color.rgb(48, 94, 169)
            assertTrue((0 until bitmap.height).any { bitmap.getPixel(bitmap.width / 2, it) == blue })
            bitmap.recycle()
        }
        val bytes = buildSummaryPdfBytes(period, user.name, summary, summary.results, emptyList(),
            listOf(ConsumptionPoint(period, 10.0)), "A", PaymentLedger.calculate(mapOf(period to summary), emptyList()))
        val file = File.createTempFile("informe-test", ".pdf", ctx.cacheDir)
        try {
            file.writeBytes(bytes)
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { assertTrue(it.pageCount > 0) }
            }
        } finally { file.delete() }
    }
}

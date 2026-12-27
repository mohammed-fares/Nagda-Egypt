package com.example.core

import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class InvoiceLineItem(
    val name: String,
    val oemCode: String,
    val qty: Int,
    val unitPriceEgp: Int
) {
    val lineTotalEgp: Int get() = unitPriceEgp * qty
}

data class VatInvoice(
    val invoiceNumber: String,
    val issuedAtLabel: String,
    val storeName: String,
    val merchantName: String,
    val commercialReg: String,
    val taxNumber: String,
    val customerLabel: String,
    val lines: List<InvoiceLineItem>,
    val includeVat: Boolean,
    val vatRatePercent: Int = 14,
    val attachedToPackage: Boolean = true
) {
    val subtotalEgp: Int get() = lines.sumOf { it.lineTotalEgp }
    val vatAmountEgp: Int get() = if (includeVat) (subtotalEgp * vatRatePercent / 100.0).roundToInt() else 0
    val grandTotalEgp: Int get() = subtotalEgp + vatAmountEgp
}

/**
 * Generates VAT-inclusive invoices and sends them to real Android printers /
 * POS cashier print services via PrintManager + WebView HTML adapter.
 */
object InvoicePrintHelper {

    fun buildInvoice(
        storeName: String,
        merchantName: String,
        commercialReg: String,
        taxNumber: String,
        customerLabel: String,
        lines: List<InvoiceLineItem>,
        includeVat: Boolean,
        attachedToPackage: Boolean = true
    ): VatInvoice {
        val now = Date()
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale("ar", "EG")).format(now)
        val suffix = (System.currentTimeMillis() % 100000).toString().padStart(5, '0')
        return VatInvoice(
            invoiceNumber = "INV-NGD-$suffix",
            issuedAtLabel = stamp,
            storeName = storeName.ifBlank { "متجر قطع الغيار المعتمد" },
            merchantName = merchantName.ifBlank { "التاجر المعتمد" },
            commercialReg = commercialReg.trim(),
            taxNumber = taxNumber.trim(),
            customerLabel = customerLabel.ifBlank { "عميل / ورشة معتمدة" },
            lines = lines,
            includeVat = includeVat,
            attachedToPackage = attachedToPackage
        )
    }

    fun printViaAndroidPrintManager(
        context: Context,
        invoice: VatInvoice,
        onResult: (String) -> Unit
    ) {
        try {
            val webView = WebView(context)
            val html = buildPrintableHtml(invoice)
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                override fun onPageFinished(view: WebView?, url: String?) {
                    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    if (printManager == null) {
                        onResult("خدمة الطباعة غير متاحة على هذا الجهاز.")
                        return
                    }
                    val jobName = "Nagda_Invoice_${invoice.invoiceNumber}"
                    val adapter = webView.createPrintDocumentAdapter(jobName)
                    printManager.print(
                        jobName,
                        adapter,
                        PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A5)
                            .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
                            .build()
                    )
                    onResult("تم إرسال الفاتورة (${invoice.invoiceNumber}) إلى مدير الطابعات / ماكينة الكاشير ✓")
                }
            }
            webView.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "UTF-8", null)
        } catch (_: Exception) {
            onResult("تعذّر فتح الطابعة مباشرة، يمكنك مشاركة الفاتورة وإرسالها لتطبيق الكاشير.")
        }
    }

    fun shareInvoiceReceipt(context: Context, invoice: VatInvoice) {
        val text = buildString {
            appendLine("🧾 فاتورة مبيعات — نجدة مصر")
            appendLine("رقم الفاتورة: ${invoice.invoiceNumber}")
            appendLine("التاريخ: ${invoice.issuedAtLabel}")
            appendLine("المتجر: ${invoice.storeName}")
            appendLine("التاجر: ${invoice.merchantName}")
            if (invoice.commercialReg.isNotBlank()) {
                appendLine("السجل التجاري: ${invoice.commercialReg}")
            }
            if (invoice.taxNumber.isNotBlank()) {
                appendLine("الرقم الضريبي: ${invoice.taxNumber}")
            }
            appendLine("المستلم: ${invoice.customerLabel}")
            appendLine("----------------------")
            invoice.lines.forEach { line ->
                appendLine("• ${line.name} × ${line.qty} = ${line.lineTotalEgp} ج.م")
            }
            appendLine("----------------------")
            appendLine("الإجمالي قبل الضريبة: ${invoice.subtotalEgp} ج.م")
            if (invoice.includeVat) {
                appendLine("ضريبة القيمة المضافة (${invoice.vatRatePercent}%): ${invoice.vatAmountEgp} ج.م")
            }
            appendLine("الإجمالي المستحق: ${invoice.grandTotalEgp} ج.م")
            if (invoice.attachedToPackage) {
                appendLine("✓ الفاتورة مرفقة بقطعة الغيار قبل خروجها من المحل.")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "فاتورة ${invoice.invoiceNumber} — ${invoice.storeName}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الفاتورة / إرسال للكاشير"))
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun buildPrintableHtml(invoice: VatInvoice): String {
        val rowsHtml = invoice.lines.joinToString("\n") { line ->
            """
            <tr>
              <td>${escapeHtml(line.name)}<br><small style="color:#666">${escapeHtml(line.oemCode)}</small></td>
              <td style="text-align:center">${line.qty}</td>
              <td style="text-align:left">${line.unitPriceEgp} ج.م</td>
              <td style="text-align:left"><strong>${line.lineTotalEgp} ج.م</strong></td>
            </tr>
            """.trimIndent()
        }
        val regHtml = if (invoice.commercialReg.isNotBlank()) {
            "<div>السجل التجاري: <strong>${escapeHtml(invoice.commercialReg)}</strong></div>"
        } else ""
        val taxHtml = if (invoice.taxNumber.isNotBlank()) {
            "<div>الرقم الضريبي: <strong>${escapeHtml(invoice.taxNumber)}</strong></div>"
        } else ""
        val vatRow = if (invoice.includeVat) {
            """
            <tr>
              <td colspan="3">ضريبة القيمة المضافة (${invoice.vatRatePercent}%)</td>
              <td style="text-align:left">${invoice.vatAmountEgp} ج.م</td>
            </tr>
            """.trimIndent()
        } else ""
        val attachedNote = if (invoice.attachedToPackage) {
            "<p style='margin-top:12px;padding:8px;border:1px dashed #10B981;color:#047857;text-align:center;'>✓ مرفق بقطعة الغيار قبل الخروج من المحل</p>"
        } else ""

        return """
        <!DOCTYPE html>
        <html lang="ar" dir="rtl">
        <head>
          <meta charset="UTF-8" />
          <style>
            @font-face {
              font-family: "Cairo";
              src: url("fonts/cairo-variable.ttf") format("truetype");
              font-weight: 200 900;
              font-style: normal;
              font-display: swap;
            }
            :root { --app-font-family: "Cairo", sans-serif; }
            html, body, table, th, td, div, p, strong { font-family: var(--app-font-family); }
            body { color: #111; padding: 16px; font-size: 13px; }
            .header { border-bottom: 2px solid #111; padding-bottom: 10px; margin-bottom: 12px; }
            .brand { font-size: 20px; font-weight: 800; }
            .meta { color: #444; font-size: 12px; line-height: 1.6; margin-top: 6px; }
            table { width: 100%; border-collapse: collapse; margin-top: 10px; }
            th, td { border-bottom: 1px solid #ddd; padding: 8px 6px; text-align: right; }
            th { background: #f6f7f9; }
            .total td { font-size: 15px; font-weight: 800; border-top: 2px solid #111; background: #fbf5e6; }
          </style>
        </head>
        <body>
          <div class="header">
            <div class="brand">${escapeHtml(invoice.storeName)}</div>
            <div class="meta">
              <div>منظومة نجدة مصر • فاتورة ${if (invoice.includeVat) "ضريبية" else "مبيعات"}</div>
              <div>رقم الفاتورة: <strong>${escapeHtml(invoice.invoiceNumber)}</strong> | ${escapeHtml(invoice.issuedAtLabel)}</div>
              <div>التاجر: ${escapeHtml(invoice.merchantName)}</div>
              $regHtml
              $taxHtml
              <div>المستلم: ${escapeHtml(invoice.customerLabel)}</div>
            </div>
          </div>
          <table>
            <thead>
              <tr><th>الصنف</th><th style="text-align:center">الكمية</th><th style="text-align:left">سعر الوحدة</th><th style="text-align:left">الإجمالي</th></tr>
            </thead>
            <tbody>
              $rowsHtml
              <tr><td colspan="3">الإجمالي قبل الضريبة</td><td style="text-align:left">${invoice.subtotalEgp} ج.م</td></tr>
              $vatRow
              <tr class="total"><td colspan="3">الإجمالي المستحق</td><td style="text-align:left">${invoice.grandTotalEgp} ج.م</td></tr>
            </tbody>
          </table>
          $attachedNote
          <p style="text-align:center;color:#777;margin-top:16px;font-size:11px;">شكراً لتعاملكم عبر نجدة مصر — يرجى الاحتفاظ بالفاتورة للضمان</p>
        </body>
        </html>
        """.trimIndent()
    }
}

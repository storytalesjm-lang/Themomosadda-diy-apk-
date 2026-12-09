package com.example.utils

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.TextUtils
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.CafeOrder
import com.example.data.CafeSettings
import com.example.data.OrderType
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.PaymentVerificationSource

object BillPrinter {

    fun printCustomerBill(context: Context, order: CafeOrder, settings: CafeSettings) {
        val webView = WebView(context)
        val html = buildReceiptHtml(order, settings)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val jobName = "THE_MOMOS_ADDA_${order.orderNumber.replace("#", "")}"
                val printAdapter = view.createPrintDocumentAdapter(jobName)
                printManager.print(
                    jobName,
                    printAdapter,
                    PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A5)
                        .build()
                )
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    private fun esc(value: String): String = TextUtils.htmlEncode(value)

    fun buildReceiptHtml(order: CafeOrder, settings: CafeSettings): String {
        val rows = order.items.joinToString("\n") { item ->
            """
            <tr>
                <td>${esc(item.name)}</td>
                <td style="text-align:center">${item.quantity}</td>
                <td style="text-align:right">₹${item.unitPriceInr}</td>
                <td style="text-align:right"><b>₹${item.lineTotalInr}</b></td>
            </tr>
            """.trimIndent()
        }

        val deliveryRow = if (order.deliveryChargeInr > 0) {
            "<tr><td colspan='3'>Delivery Charge</td><td style='text-align:right'>₹${order.deliveryChargeInr}</td></tr>"
        } else {
            ""
        }

        val packagingRow = if (order.packagingChargeInr > 0) {
            "<tr><td colspan='3'>Packaging</td><td style='text-align:right'>₹${order.packagingChargeInr}</td></tr>"
        } else {
            ""
        }

        return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8" />
          <style>
            body { font-family: monospace; width: 320px; margin: 12px auto; color: #1a1a1a; }
            .center { text-align: center; }
            .line { border-top: 1px dashed #333; margin: 8px 0; }
            table { width: 100%; border-collapse: collapse; font-size: 12px; }
            th, td { padding: 4px 2px; }
            th { border-bottom: 1px solid #333; text-align: left; }
            .total { font-size: 16px; font-weight: bold; }
          </style>
        </head>
        <body>
          <div class="center">
            <h2 style="margin:0">${esc(settings.cafeName)}</h2>
            <div style="font-size:12px">Momos • Pizza • Burgers • Shakes</div>
            <div style="font-size:12px">Ph: ${esc(settings.phoneNumber)}</div>
          </div>
          <div class="line"></div>
          <div style="font-size:12px">
            <b>Bill No:</b> ${esc(order.orderNumber)}<br/>
            <b>Customer:</b> ${esc(order.customerName)}<br/>
            <b>Mobile:</b> ${esc(order.customerPhone)}<br/>
            <b>Type:</b> ${esc(OrderType.fromRaw(order.orderType).label)}<br/>
            ${if (order.deliveryAddress.isNotBlank()) "<b>Address:</b> ${esc(order.deliveryAddress)}<br/>" else ""}
            ${if (order.specialInstructions.isNotBlank()) "<b>Note:</b> ${esc(order.specialInstructions)}<br/>" else ""}
          </div>
          <div class="line"></div>
          <table>
            <thead>
              <tr>
                <th>Item</th>
                <th style="text-align:center">Qty</th>
                <th style="text-align:right">Rate</th>
                <th style="text-align:right">Amt</th>
              </tr>
            </thead>
            <tbody>
              $rows
              <tr><td colspan="4"><div class="line"></div></td></tr>
              <tr><td colspan="3">Subtotal</td><td style="text-align:right">₹${order.subtotalInr}</td></tr>
              $deliveryRow
              $packagingRow
              <tr class="total"><td colspan="3">GRAND TOTAL</td><td style="text-align:right">₹${order.grandTotalInr}</td></tr>
            </tbody>
          </table>
          <div class="line"></div>
          <div style="font-size:12px">
            <b>Payment:</b> ${esc(PaymentMethod.fromRaw(order.paymentMethod).label)} — ${esc(PaymentStatus.fromRaw(order.paymentStatus).label)}<br/>
            <b>Verification:</b> ${esc(PaymentVerificationSource.fromRaw(order.paymentVerificationSource).label)}
          </div>
          <div class="line"></div>
          <div class="center" style="font-size:12px">
            Thank you for ordering with THE MOMOS ADDA ❤️<br/>
            ऑर्डर करने के लिए धन्यवाद!
          </div>
        </body>
        </html>
        """.trimIndent()
    }
}

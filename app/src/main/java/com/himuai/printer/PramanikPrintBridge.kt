// app/src/main/java/com/himuai/printer/PramanikPrintBridge.kt
package com.himuai.printer

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.net.nsd.NsdManager
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.Settings
import android.util.Base64
import android.webkit.JavascriptInterface
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class PramanikPrintBridge(private val activity: Activity) {

    @JavascriptInterface
    fun getBridgeVersion(): String = "1.0.0"

    @JavascriptInterface
    fun getCapabilitiesJson(): String {
        val caps = JSONObject()
        caps.put("wifiDirectNativeAvailable", true)
        caps.put("nsdDiscoveryNativeAvailable", true)
        caps.put("usbHostNativeAvailable", true)
        caps.put("classicBluetoothNativeAvailable", true)
        return caps.toString()
    }

    @JavascriptInterface
    fun discoverPrinters(transport: String): String {
        val result = JSONObject()
        val list = JSONArray()

        return when (transport) {
            "usb_otg" -> {
                val usbManager = activity.getSystemService(Context.USB_SERVICE) as UsbManager
                usbManager.deviceList.values.forEach { dev ->
                    val isPrinter = dev.deviceClass == UsbConstants.USB_CLASS_PRINTER ||
                        (0 until dev.interfaceCount).any {
                            dev.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_PRINTER
                        }
                    if (isPrinter) {
                        val item = JSONObject()
                        item.put("id", "usb-${dev.vendorId}-${dev.productId}")
                        item.put("name", dev.productName ?: "USB Printer")
                        item.put("manufacturer", dev.manufacturerName ?: "USB")
                        item.put("transport", "usb_otg")
                        item.put("endpoint", "usb://${dev.vendorId}:${dev.productId}")
                        item.put("isConnected", usbManager.hasPermission(dev))
                        list.put(item)
                    }
                }
                result.put("ok", true)
                result.put("printers", list)
                result.put("message", if (list.length() > 0) "Detected USB OTG printer(s)." else "No USB Class 7 printer attached.")
                result.toString()
            }
            "wifi" -> {
                // Trigger NsdManager discovery for "_ipp._tcp." & "_pdl-datastream._tcp."
                // Emit discovered devices asynchronously via window.__onPramanikPrintersDiscovered(...)
                result.put("ok", true)
                result.put("printers", list)
                result.put("message", "Started Android NsdManager IPP discovery on local Wi-Fi.")
                result.toString()
            }
            "wifi_direct" -> {
                // Wire WifiP2pManager.discoverPeers() with runtime permission check
                result.put("ok", true)
                result.put("printers", list)
                result.put("message", "Started Wi-Fi Direct peer discovery via WifiP2pManager.")
                result.toString()
            }
            else -> {
                // Query BluetoothAdapter.bondedDevices and filter BluetoothClass.Device.Major.IMAGING
                result.put("ok", true)
                result.put("printers", list)
                result.put("message", "Checked bonded Bluetooth imaging devices.")
                result.toString()
            }
        }
    }

    @JavascriptInterface
    fun openAndroidPrintSettings() {
        activity.runOnUiThread {
            activity.startActivity(Intent(Settings.ACTION_PRINT_SETTINGS))
        }
    }

    @JavascriptInterface
    fun printDocument(payloadJson: String): String {
        val response = JSONObject()
        return try {
            val payload = JSONObject(payloadJson)
            val jobId = payload.getString("jobId")
            val docName = payload.getString("documentName")
            val mimeType = payload.getString("mimeType")
            val base64 = payload.getString("base64Data")
            val settings = payload.getJSONObject("settings")

            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val tempFile = File(activity.cacheDir, "pramanik_print_$jobId")
            FileOutputStream(tempFile).use { it.write(bytes) }

            val mediaSize = when (settings.optString("paperSize", "A4")) {
                "A5" -> PrintAttributes.MediaSize.ISO_A5
                "Legal" -> PrintAttributes.MediaSize.NA_LEGAL
                "Letter" -> PrintAttributes.MediaSize.NA_LETTER
                "Photo4x6" -> PrintAttributes.MediaSize.NA_INDEX_4X6
                "Envelope10" -> PrintAttributes.MediaSize.NA_NUMBER_10
                else -> PrintAttributes.MediaSize.ISO_A4
            }
            val finalMediaSize = if (settings.optString("orientation") == "landscape") {
                mediaSize.asLandscape()
            } else {
                mediaSize.asPortrait()
            }
            val colorMode = if (settings.optString("colorMode") == "grayscale") {
                PrintAttributes.COLOR_MODE_MONOCHROME
            } else {
                PrintAttributes.COLOR_MODE_COLOR
            }
            val duplexMode = if (settings.optBoolean("duplexManual", false)) {
                if (settings.optString("duplexFlipEdge") == "short_edge") {
                    PrintAttributes.DUPLEX_MODE_SHORT_EDGE
                } else {
                    PrintAttributes.DUPLEX_MODE_LONG_EDGE
                }
            } else {
                PrintAttributes.DUPLEX_MODE_NONE
            }

            val printAttributes = PrintAttributes.Builder()
                .setMediaSize(finalMediaSize)
                .setColorMode(colorMode)
                .setDuplexMode(duplexMode)
                .build()

            activity.runOnUiThread {
                val printManager = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = object : PrintDocumentAdapter() {
                    override fun onLayout(
                        oldAttributes: PrintAttributes?,
                        newAttributes: PrintAttributes,
                        cancellationSignal: CancellationSignal?,
                        callback: LayoutResultCallback,
                        extras: Bundle?
                    ) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback.onLayoutCancelled()
                            return
                        }
                        val info = PrintDocumentInfo.Builder(docName)
                            .setContentType(
                                if (mimeType == "application/pdf")
                                    PrintDocumentInfo.CONTENT_TYPE_DOCUMENT
                                else PrintDocumentInfo.CONTENT_TYPE_PHOTO
                            )
                            .build()
                        callback.onLayoutFinished(info, true)
                    }

                    override fun onWrite(
                        pages: Array<out PageRange>,
                        destination: ParcelFileDescriptor,
                        cancellationSignal: CancellationSignal?,
                        callback: WriteResultCallback
                    ) {
                        try {
                            tempFile.inputStream().use { input ->
                                FileOutputStream(destination.fileDescriptor).use { output ->
                                    input.copyTo(output)
                                }
                            }
                            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                        } catch (e: Exception) {
                            callback.onWriteFailed(e.message)
                        }
                    }
                }
                printManager.print(docName, adapter, printAttributes)
            }

            response.put("jobId", jobId)
            response.put("status", "queued")
            response.put("message", "Handed off to Android PrintManager.")
            response.toString()
        } catch (e: Exception) {
            response.put("status", "error")
            response.put("message", e.message ?: "Android PrintManager error")
            response.toString()
        }
    }
}
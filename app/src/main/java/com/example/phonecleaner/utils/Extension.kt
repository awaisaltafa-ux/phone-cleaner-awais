package com.example.phonecleaner.utils

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Context.CLIPBOARD_SERVICE
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import java.io.File
import java.util.Locale


fun Fragment.navigateFragment(currentId: Int, destination: Int, bundle: Bundle? = null) {
    try {
        if (findNavController().currentDestination?.id == currentId) {
            if (bundle == null) {
                findNavController().navigate(destination)
            } else {
                findNavController().navigate(destination, bundle)
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun View.setViewVisibility(visibilityStatus: Int) {
    if (visibility != visibilityStatus) {
        visibility = visibilityStatus
    }
}

fun isInternetAvailable(context: Context): Boolean {
    val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    val network = connectivityManager.activeNetwork ?: return false
    val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
    return when {
        activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
        activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
        activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
        else -> false
    }
}

fun Context.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

fun Fragment.copyToClipboard(text: String) {
    try {
        (requireActivity().getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).apply {
            setPrimaryClip(ClipData.newPlainText(null, text))
        }
        requireContext().toast("Copy to Clipboard")
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun shareAppURL(context: Context) {
    try {
        val shareIntent = Intent(Intent.ACTION_SEND)
        shareIntent.type = "text/plain"
        shareIntent.putExtra(
            Intent.EXTRA_TEXT,
            "https://play.google.com/store/apps/details?id=" + context.packageName
        )
        context.startActivity(Intent.createChooser(shareIntent, "Share via"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun rateUs(context: Context) {
    try {
        val rateUs = Intent(Intent.ACTION_VIEW)
        rateUs.data =
            ("https://play.google.com/store/apps/details?id=" + context.packageName).toUri()
        context.startActivity(rateUs)
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun openUrl(context: Context, url: String) {
    try {
        val shareIntent = Intent(Intent.ACTION_VIEW)
        shareIntent.data = Uri.parse(url)
        context.startActivity(shareIntent)
    } catch (e: Exception) {
        Toast.makeText(context, "No browser found", Toast.LENGTH_SHORT).show()
        e.printStackTrace()

    }
}

fun feedbackOnEmail(context: Context, email: String, subject: String) {
    try {
        val emailIntent = Intent(Intent.ACTION_SENDTO)
        emailIntent.data = "mailto:$email".toUri()
        emailIntent.putExtra(Intent.EXTRA_SUBJECT, subject)
        context.startActivity(emailIntent)
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun setLocale(context: Context, languageCode: String, countryCode: String? = null) {
    try {
        val locale = if (countryCode != null) {
            Locale(languageCode, countryCode)
        } else {
            Locale(languageCode)
        }

        Locale.setDefault(locale)

        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)

        context.createConfigurationContext(config)
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun openFileInExternalApp(context: Context, filePath: String) {
    val file = File(filePath)
    if (!file.exists() || !file.canRead()) {
        Toast.makeText(context, "File not found or not readable", Toast.LENGTH_SHORT).show()
        return
    }

    try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",  // Must match AndroidManifest.xml
            file
        )

        val mimeType = getMimeType(filePath) ?: "*/*"

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // This flag helps on some OEMs
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        // This is the key: let the chooser grant permissions automatically
        val chooserIntent = Intent.createChooser(intent, "Open with").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(chooserIntent)

    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No app found to open this file type", Toast.LENGTH_LONG).show()
    } catch (e: SecurityException) {
        Toast.makeText(context, "Permission error: ${e.message}", Toast.LENGTH_LONG).show()
        Log.e("FileOpen", "SecurityException", e)
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot open file: ${e.message}", Toast.LENGTH_LONG).show()
        Log.e("FileOpen", "Failed to open: $filePath", e)
    }

}
private fun getMimeType(filePath: String): String? {
    val extension = filePath.substringAfterLast('.', "").lowercase()
    return when (extension) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "pdf" -> "application/pdf"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls", "xlsx" -> "application/vnd.ms-excel"
        "ppt", "pptx" -> "application/vnd.ms-powerpoint"
        "txt" -> "text/plain"
        "zip" -> "application/zip"
        "rar" -> "application/x-rar-compressed"
        else -> {
            // Fallback to system
            MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(extension)
                ?: "*/*"
        }
    }
}
/**
 * Opens a file (image, video, document, etc.) in an external app
 * @param context The context to start the intent
 * @param filePath The path to the file
 */
//fun openFileInExternalApp(context: Context, filePath: String) {
//    try {
//        val file = File(filePath)
//        if (!file.exists()) {
//            Toast.makeText(context, "File not found", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
//            // Use FileProvider for Android 7.0+
//            FileProvider.getUriForFile(
//                context,
//                "${context.packageName}.fileprovider",
//                file
//            )
//        } else {
//            Uri.fromFile(file)
//        }
//
//        val mimeType = getMimeType(filePath)
//        val intent = Intent(Intent.ACTION_VIEW).apply {
//            setDataAndType(uri, mimeType)
//            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
//            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
//        }
//
//        context.startActivity(Intent.createChooser(intent, "Open with"))
//    } catch (e: Exception) {
//        Toast.makeText(context, "Cannot open file: ${e.message}", Toast.LENGTH_SHORT).show()
//        e.printStackTrace()
//    }
//}
//
///**
// * Gets MIME type based on file extension
// */
//private fun getMimeType(filePath: String): String {
//    val extension = filePath.substringAfterLast('.', "").lowercase()
//    return when (extension) {
//        "jpg", "jpeg" -> "image/jpeg"
//        "png" -> "image/png"
//        "gif" -> "image/gif"
//        "webp" -> "image/webp"
//        "bmp" -> "image/bmp"
//        "mp4", "m4v" -> "video/mp4"
//        "3gp" -> "video/3gpp"
//        "webm" -> "video/webm"
//        "mkv" -> "video/x-matroska"
//        "mp3" -> "audio/mpeg"
//        "wav" -> "audio/wav"
//        "ogg" -> "audio/ogg"
//        "m4a" -> "audio/mp4"
//        "pdf" -> "application/pdf"
//        "doc", "docx" -> "application/msword"
//        "xls", "xlsx" -> "application/vnd.ms-excel"
//        "ppt", "pptx" -> "application/vnd.ms-powerpoint"
//        "txt" -> "text/plain"
//        "zip" -> "application/zip"
//        "rar" -> "application/x-rar-compressed"
//        else -> "*/*"
//    }
//}

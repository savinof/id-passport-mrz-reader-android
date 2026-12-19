package it.links.scanmrz

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import java.io.File

/** Owned by the single CameraX analysis worker. Only the bundled model is persisted. */
internal class DocumentOcr(context: Context) : AutoCloseable {
    private val api = TessBaseAPI()

    init {
        val root = File(context.filesDir, "tesseract")
        val model = File(root, "tessdata/ocrb.traineddata")
        model.parentFile!!.mkdirs()
        if (!model.exists()) {
            val tmp = File.createTempFile("ocr", ".tmp", model.parentFile)
            context.assets.open(model.name).use { input ->
                tmp.outputStream().use { input.copyTo(it) }
            }
            check(tmp.renameTo(model))
        }
        check(api.init(root.absolutePath, "ocrb"))
        api.setVariable(TessBaseAPI.VAR_CHAR_WHITELIST, "<0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ")
        api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK)
    }

    fun read(card: Bitmap, passport: Boolean): MrzFields? {
        val height = (card.height * if (passport) .27 else .37).toInt()
        val region = Bitmap.createBitmap(card, 0, card.height-height, card.width, height)
        val mat = Mat()
        try {
            Utils.bitmapToMat(region, mat)
            Imgproc.cvtColor(mat, mat, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.threshold(mat, mat, 0.0, 255.0, Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)
            val binary = Bitmap.createBitmap(region.width, height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(mat, binary)
            api.setImage(binary)
            return MrzFields.read(api.getUTF8Text(), passport)
        } finally {
            mat.release()
            api.clear()
        }
    }

    override fun close() = api.end()
}

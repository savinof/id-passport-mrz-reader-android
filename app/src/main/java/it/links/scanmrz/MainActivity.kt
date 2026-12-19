package it.links.scanmrz

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min
import org.opencv.android.OpenCVLoader

class MainActivity : AppCompatActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val capture = AtomicBoolean()
    private val passport by lazy { intent.getBooleanExtra("passport", false) }
    @Volatile private var front = false
    @Volatile private var reviewing = false
    private var fields: MrzFields? = null
    private var ocr: DocumentOcr? = null
    private var analysis: ImageAnalysis? = null
    private lateinit var preview: PreviewView
    private lateinit var guide: View
    private lateinit var still: ImageView
    private lateinit var instructions: TextView
    private lateinit var confirm: Button
    private lateinit var retake: Button

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContentView(R.layout.activity_main)
        preview = findViewById(R.id.preview)
        guide = findViewById(R.id.guide)
        still = findViewById(R.id.still)
        instructions = findViewById(R.id.instructions)
        confirm = findViewById(R.id.confirm)
        retake = findViewById(R.id.retake)
        front = !passport
        preview.scaleType = PreviewView.ScaleType.FILL_CENTER
        preview.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val ratio = if (passport) 1.42f else 1.58f
            val h = min(preview.height * .72f, preview.width * .9f / ratio)
            guide.layoutParams = guide.layoutParams.apply {
                width = (h * ratio).toInt()
                height = h.toInt()
            }
        }
        confirm.setOnClickListener {
            if (!reviewing) capture.set(true)
            else if (front) {
                front = false
                resumeScan()
            } else fields?.let {
                startActivity(Intent(this, nfcReader::class.java)
                    .putExtra("passport", passport).putExtra("number", it.number)
                    .putExtra("birth", it.birth).putExtra("expiry", it.expiry))
                finish()
            }
        }
        retake.setOnClickListener { resumeScan() }
        resumeScan()
        if (!OpenCVLoader.initLocal()) return fail()
        preview.post { bindCamera() }
    }

    private fun bindCamera() {
        val provider = ProcessCameraProvider.getInstance(this)
        provider.addListener({
            if (!isDestroyed && !isFinishing) try {
                val live = Preview.Builder().build()
                live.setSurfaceProvider(preview.surfaceProvider)
                val frames = ImageAnalysis.Builder()
                    .setResolutionSelector(ResolutionSelector.Builder()
                        .setResolutionStrategy(ResolutionStrategy(android.util.Size(1920, 1080),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                        .build())
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                analysis = frames
                frames.setAnalyzer(worker, ::analyze)
                val group = UseCaseGroup.Builder()
                    .setViewPort(checkNotNull(preview.viewPort))
                    .addUseCase(live).addUseCase(frames).build()
                provider.get().bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, group)
            } catch (_: Exception) { fail() }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun resumeScan() {
        fields = null
        still.setImageDrawable(null)
        still.visibility = View.GONE
        retake.visibility = View.GONE
        instructions.setText(if (front) R.string.front else R.string.scan)
        confirm.setText(R.string.capture)
        confirm.visibility = if (front) View.VISIBLE else View.GONE
        capture.set(false)
        reviewing = false
    }

    private fun analyze(frame: ImageProxy) {
        try {
            if (reviewing || (front && !capture.getAndSet(false))) return
            val raw = frame.toBitmap()
            val rotation = Matrix().apply { postRotate(frame.imageInfo.rotationDegrees.toFloat()) }
            val crop = frame.cropRect
            val image = Bitmap.createBitmap(raw, crop.left, crop.top, crop.width(), crop.height(), rotation, true)
            val ratio = if (passport) 1.42f else 1.58f
            val h = min(image.height * .72f, image.width * .9f / ratio).toInt()
            val w = (h * ratio).toInt()
            val card = Bitmap.createBitmap(image, (image.width-w)/2, (image.height-h)/2, w, h)
            val parsed = if (front) null else {
                val reader = ocr ?: DocumentOcr(applicationContext).also { ocr = it }
                reader.read(card, passport) ?: return
            }
            reviewing = true
            runOnUiThread {
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    reviewing = false
                    return@runOnUiThread
                }
                fields = parsed
                still.setImageBitmap(card)
                still.visibility = View.VISIBLE
                instructions.text = ""
                retake.visibility = View.VISIBLE
                confirm.setText(R.string.confirm)
                confirm.visibility = View.VISIBLE
            }
        } catch (_: Exception) {
            reviewing = true
            runOnUiThread { fail() }
        } finally {
            frame.close()
        }
    }

    private fun fail() {
        analysis?.clearAnalyzer()
        instructions.setText(R.string.scan_error)
        confirm.visibility = View.GONE
    }

    override fun onDestroy() {
        analysis?.clearAnalyzer()
        worker.execute { ocr?.close() }
        worker.shutdown()
        super.onDestroy()
    }
}

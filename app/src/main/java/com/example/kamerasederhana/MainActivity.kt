
package com.example.kamerasederhana

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var btnCapture: Button
    private lateinit var btnSwitch: Button
    private lateinit var tvStatus: TextView

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null

    private var lensFacing =
        CameraSelector.LENS_FACING_BACK

    private val requestCode = 100

    private var multiTouch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.previewView)
        btnCapture = findViewById(R.id.btnCapture)
        btnSwitch = findViewById(R.id.btnSwitch)
        tvStatus = findViewById(R.id.tvStatus)

        previewView.implementationMode =
            PreviewView.ImplementationMode.COMPATIBLE

        btnCapture.setOnClickListener {
            takePhoto()
        }

        btnSwitch.setOnClickListener {
            switchCamera()
        }

        setupTouchControls()

        checkPermissions()
    }

    private fun checkPermissions() {

        val permissions = mutableListOf(
            Manifest.permission.CAMERA
        )

        if (Build.VERSION.SDK_INT <= 28) {
            permissions.add(
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        }

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(
                this, it
            ) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            startCamera()
        } else {
            requestPermissions(
                missing.toTypedArray(),
                requestCode
            )
        }
    }

    @Deprecated("Permission callback")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == this.requestCode) {

            if (grantResults.isNotEmpty() &&
                grantResults.all {
                    it == PackageManager.PERMISSION_GRANTED
                }) {

                startCamera()

            } else {

                tvStatus.text = "Izin kamera diperlukan"

                Toast.makeText(
                    this,
                    "Berikan izin kamera untuk menggunakan aplikasi",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun startCamera() {

        val future =
            ProcessCameraProvider.getInstance(this)

        future.addListener({

            try {

                cameraProvider = future.get()
                bindCamera()

            } catch (e: Exception) {

                tvStatus.text = "Kamera gagal dibuka"

                Toast.makeText(
                    this,
                    e.message ?: "Terjadi kesalahan",
                    Toast.LENGTH_LONG
                ).show()
            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCamera() {

        val provider = cameraProvider ?: return

        val selector = CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()

        try {

            if (!provider.hasCamera(selector)) {

                Toast.makeText(
                    this,
                    "Kamera tidak tersedia",
                    Toast.LENGTH_SHORT
                ).show()

                return
            }

            provider.unbindAll()

            val preview = Preview.Builder()
                .build()

            preview.setSurfaceProvider(
                previewView.surfaceProvider
            )

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(
                    ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                )
                .build()

            camera = provider.bindToLifecycle(
                this,
                selector,
                preview,
                imageCapture
            )

            tvStatus.text = "Siap mengambil foto"

        } catch (e: Exception) {

            tvStatus.text = "Gagal menghubungkan kamera"

            Toast.makeText(
                this,
                e.message ?: "Kamera error",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun switchCamera() {

        lensFacing =
            if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }

        bindCamera()
    }

    private fun takePhoto() {

        val capture = imageCapture ?: return

        val time = SimpleDateFormat(
            "yyyyMMdd_HHmmss",
            Locale.getDefault()
        ).format(Date())

        val contentValues = ContentValues().apply {

            put(
                MediaStore.Images.Media.DISPLAY_NAME,
                "Kamera_$time.jpg"
            )

            put(
                MediaStore.Images.Media.MIME_TYPE,
                "image/jpeg"
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {

                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES +
                        "/KameraSederhana"
                )
            }
        }

        val outputOptions =
            ImageCapture.OutputFileOptions.Builder(
                contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ).build()

        btnCapture.isEnabled = false
        tvStatus.text = "Mengambil foto..."

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),

            object : ImageCapture.OnImageSavedCallback {

                override fun onImageSaved(
                    output: ImageCapture.OutputFileResults
                ) {

                    btnCapture.isEnabled = true

                    val uri: Uri? = output.savedUri

                    tvStatus.text = "Foto berhasil disimpan"

                    Toast.makeText(
                        this@MainActivity,
                        "Foto tersimpan di Pictures/KameraSederhana",
                        Toast.LENGTH_LONG
                    ).show()
                }

                override fun onError(
                    exception: ImageCaptureException
                ) {

                    btnCapture.isEnabled = true

                    tvStatus.text = "Gagal mengambil foto"

                    Toast.makeText(
                        this@MainActivity,
                        exception.message ?: "Gagal menyimpan foto",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    private fun setupTouchControls() {

        val scaleDetector = ScaleGestureDetector(
            this,

            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {

                override fun onScale(
                    detector: ScaleGestureDetector
                ): Boolean {

                    val zoomState =
                        camera?.cameraInfo?.zoomState?.value
                            ?: return false

                    val newZoom =
                        (zoomState.zoomRatio *
                            detector.scaleFactor).coerceIn(
                            zoomState.minZoomRatio,
                            zoomState.maxZoomRatio
                        )

                    camera?.cameraControl?.setZoomRatio(newZoom)

                    return true
                }
            }
        )

        previewView.setOnTouchListener { _, event ->

            scaleDetector.onTouchEvent(event)

            when (event.actionMasked) {

                MotionEvent.ACTION_DOWN -> {
                    multiTouch = false
                }

                MotionEvent.ACTION_POINTER_DOWN -> {
                    multiTouch = true
                }

                MotionEvent.ACTION_UP -> {

                    if (!multiTouch &&
                        !scaleDetector.isInProgress) {

                        focusAt(event.x, event.y)
                    }
                }
            }

            true
        }
    }

    private fun focusAt(x: Float, y: Float) {

        val point =
            previewView.meteringPointFactory.createPoint(x, y)

        val action = FocusMeteringAction.Builder(point)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()

        camera?.cameraControl?.startFocusAndMetering(action)
    }
}

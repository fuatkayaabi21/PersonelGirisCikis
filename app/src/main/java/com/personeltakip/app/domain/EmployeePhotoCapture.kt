package com.personeltakip.app.domain

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.StatFs
import androidx.core.content.ContextCompat
import com.personeltakip.app.data.local.AttendanceLogDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

object EmployeePhotoCapture {

    const val EMPLOYEE_PROFILES_DIR = "employee_photos"
    const val ATTENDANCE_PROOFS_DIR = "attendance_proofs"

    private val cameraSemaphore = Semaphore(1)

    fun saveBitmapToInternalStorage(
        context: Context,
        prefix: String,
        bitmap: Bitmap,
        folderName: String = EMPLOYEE_PROFILES_DIR
    ): String {
        val photosDir = File(context.filesDir, folderName).apply {
            if (!exists()) mkdirs()
        }
        val fileName = "${prefix}_${System.currentTimeMillis()}.jpg"
        val outFile = File(photosDir, fileName)

        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
            stream.flush()
        }
        return outFile.absolutePath
    }

    fun saveUriToInternalStorage(
        context: Context,
        prefix: String,
        uri: Uri,
        folderName: String = EMPLOYEE_PROFILES_DIR
    ): String? = runCatching {
        val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: return@runCatching null
        saveBitmapToInternalStorage(context, prefix, bitmap, folderName)
    }.getOrNull()

    /**
     * Giriş-çıkış kanıt fotoğraflarını (attendance_proofs) 30 gün veya %10 disk sınırı kuralına göre temizler.
     * Personel profil fotoğraflarına (employee_photos) kesinlikle dokunmaz.
     */
    suspend fun cleanupOldProofPhotos(
        context: Context,
        logDao: AttendanceLogDao,
        retentionDays: Int = 30
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val cutoffEpoch = System.currentTimeMillis() - retentionDays * 24L * 60L * 60L * 1000L
            val expiredLogs = logDao.getLogsWithProofBefore(cutoffEpoch)
            expiredLogs.forEach { log ->
                log.photoPath?.let { path ->
                    val f = File(path)
                    if (f.exists() && f.parentFile?.name == ATTENDANCE_PROOFS_DIR) {
                        f.delete()
                    }
                }
                logDao.update(log.copy(photoPath = null))
            }

            val proofsDir = File(context.filesDir, ATTENDANCE_PROOFS_DIR)
            if (proofsDir.exists()) {
                val files = proofsDir.listFiles()?.sortedBy { it.lastModified() }.orEmpty()
                files.forEach { file ->
                    if (file.lastModified() < cutoffEpoch) {
                        file.delete()
                    }
                }
                val stat = StatFs(context.filesDir.absolutePath)
                val totalBytes = stat.totalBytes.coerceAtLeast(1L)
                val freePercent = (stat.availableBytes.toDouble() / totalBytes.toDouble()) * 100.0
                if (freePercent < 10.0) {
                    val remaining = proofsDir.listFiles()?.sortedBy { it.lastModified() }.orEmpty()
                    val deleteCount = (remaining.size / 2).coerceAtLeast(1)
                    remaining.take(deleteCount).forEach { it.delete() }
                }
            }
        }
    }

    /**
     * Ön kamera donanımı ve kamera izni varsa sessiz olarak 480x640 boyutunda düşük yer kaplayan
     * kanıt fotoğrafı çeker. Ön kamerası olmayan cihazlarda (ör. emülatör) işlemi engellemeden null döner.
     */
    suspend fun captureSilentFrontProof(
        context: Context,
        employeeId: Long
    ): String? = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return@withContext null
        }

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return@withContext null
        val frontCameraId = runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
            }
        }.getOrNull() ?: return@withContext null

        cameraSemaphore.withPermit {
            withTimeoutOrNull(3_500L) {
                captureSingleFrame(context, cameraManager, frontCameraId, employeeId)
            }
        }
    }

    @Suppress("MissingPermission")
    private suspend fun captureSingleFrame(
        context: Context,
        cameraManager: CameraManager,
        cameraId: String,
        employeeId: Long
    ): String? = suspendCancellableCoroutine { cont ->
        val thread = HandlerThread("ProofCamThread").apply { start() }
        val handler = Handler(thread.looper)
        var cameraDevice: CameraDevice? = null
        var imageReader: ImageReader? = null
        var finished = false

        fun finish(result: String?) {
            if (finished) return
            finished = true
            runCatching { imageReader?.close() }
            runCatching { cameraDevice?.close() }
            runCatching { thread.quitSafely() }
            if (cont.isActive) cont.resume(result)
        }

        cont.invokeOnCancellation { finish(null) }

        runCatching {
            imageReader = ImageReader.newInstance(480, 640, ImageFormat.JPEG, 1).apply {
                setOnImageAvailableListener({ reader ->
                    val savedPath = runCatching {
                        reader.acquireLatestImage()?.use { img ->
                            val buffer = img.planes[0].buffer
                            val bytes = ByteArray(buffer.remaining())
                            buffer.get(bytes)
                            val dir = File(context.filesDir, ATTENDANCE_PROOFS_DIR).apply {
                                if (!exists()) mkdirs()
                            }
                            val file = File(dir, "proof_${employeeId}_${System.currentTimeMillis()}.jpg")
                            FileOutputStream(file).use { out ->
                                out.write(bytes)
                                out.flush()
                            }
                            file.absolutePath
                        }
                    }.getOrNull()
                    finish(savedPath)
                }, handler)
            }

            cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    val surface = imageReader?.surface ?: run {
                        finish(null)
                        return
                    }
                    runCatching {
                        camera.createCaptureSession(
                            listOf(surface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(session: CameraCaptureSession) {
                                    runCatching {
                                        val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                            addTarget(surface)
                                            set(CaptureRequest.JPEG_QUALITY, 72.toByte())
                                        }.build()
                                        session.capture(req, null, handler)
                                    }.onFailure { finish(null) }
                                }

                                override fun onConfigureFailed(session: CameraCaptureSession) {
                                    finish(null)
                                }
                            },
                            handler
                        )
                    }.onFailure { finish(null) }
                }

                override fun onDisconnected(camera: CameraDevice) = finish(null)
                override fun onError(camera: CameraDevice, error: Int) = finish(null)
            }, handler)
        }.onFailure {
            finish(null)
        }
    }
}

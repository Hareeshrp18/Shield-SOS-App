package com.example.shield.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.*
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.core.content.ContextCompat
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

class VideoRecordingManager(private val context: Context) {
    
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var mediaRecorder: MediaRecorder? = null
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var cameraManager: CameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var cameraId: String = ""
    private var videoFile: File? = null
    private var isRecording = false
    
    companion object {
        private const val TAG = "VideoRecordingManager"
        private const val RECORDING_DURATION = 30000L // 30 seconds
    }
    
    fun startRecording(): String? {
        if (!hasRequiredPermissions()) {
            Log.e(TAG, "Missing required permissions for video recording")
            return null
        }
        
        if (isRecording) {
            Log.w(TAG, "Recording already in progress")
            return null
        }
        
        try {
            startBackgroundThread()
            setupCamera()
            return videoFile?.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start video recording", e)
            return null
        }
    }
    
    fun stopRecording() {
        if (!isRecording) return
        
        try {
            isRecording = false
            mediaRecorder?.apply {
                stop()
                reset()
                release()
            }
            mediaRecorder = null
            
            captureSession?.close()
            captureSession = null
            
            cameraDevice?.close()
            cameraDevice = null
            
            stopBackgroundThread()
            
            Log.d(TAG, "Video recording stopped. File saved: ${videoFile?.absolutePath}")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping video recording", e)
        }
    }
    
    private fun hasRequiredPermissions(): Boolean {
        val permissions = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        
        return permissions.all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    private fun startBackgroundThread() {
        backgroundThread = HandlerThread("CameraBackground").also { it.start() }
        backgroundHandler = Handler(backgroundThread!!.looper)
    }
    
    private fun stopBackgroundThread() {
        backgroundThread?.quitSafely()
        try {
            backgroundThread?.join()
            backgroundThread = null
            backgroundHandler = null
        } catch (e: InterruptedException) {
            Log.e(TAG, "Error stopping background thread", e)
        }
    }
    
    private fun setupCamera() {
        try {
            // Get back camera
            for (id in cameraManager.cameraIdList) {
                val characteristics = cameraManager.getCameraCharacteristics(id)
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cameraId = id
                    break
                }
            }
            
            if (cameraId.isEmpty()) {
                Log.e(TAG, "No back camera found")
                return
            }
            
            // Create video file
            videoFile = createVideoFile()
            
            // Setup MediaRecorder
            setupMediaRecorder()
            
            // Open camera
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                cameraManager.openCamera(cameraId, stateCallback, backgroundHandler)
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error setting up camera", e)
        }
    }
    
    private fun createVideoFile(): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "SOS_VIDEO_$timestamp.mp4"
        val videoDir = File(context.getExternalFilesDir(null), "SOS_Videos")
        
        if (!videoDir.exists()) {
            videoDir.mkdirs()
        }
        
        return File(videoDir, fileName)
    }
    
    private fun setupMediaRecorder() {
        mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }.apply {
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setOutputFile(videoFile?.absolutePath)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setVideoSize(1920, 1080)
            setVideoFrameRate(30)
            setVideoEncodingBitRate(10000000)
            setAudioEncodingBitRate(128000)
            setAudioSamplingRate(44100)
            
            try {
                prepare()
            } catch (e: IOException) {
                Log.e(TAG, "Failed to prepare MediaRecorder", e)
                throw e
            }
        }
    }
    
    private val stateCallback = object : CameraDevice.StateCallback() {
        override fun onOpened(camera: CameraDevice) {
            cameraDevice = camera
            startRecordingSession()
        }
        
        override fun onDisconnected(camera: CameraDevice) {
            camera.close()
            cameraDevice = null
        }
        
        override fun onError(camera: CameraDevice, error: Int) {
            camera.close()
            cameraDevice = null
            Log.e(TAG, "Camera error: $error")
        }
    }
    
    private fun startRecordingSession() {
        try {
            val surface = mediaRecorder?.surface
            val captureRequestBuilder = cameraDevice?.createCaptureRequest(CameraDevice.TEMPLATE_RECORD)
            
            surface?.let { captureRequestBuilder?.addTarget(it) }
            
            cameraDevice?.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        captureSession = session
                        
                        try {
                            captureRequestBuilder?.let { builder ->
                                session.setRepeatingRequest(builder.build(), null, backgroundHandler)
                            }
                            
                            // Start recording
                            mediaRecorder?.start()
                            isRecording = true
                            
                            Log.d(TAG, "Video recording started")
                            
                            // Auto-stop recording after duration
                            backgroundHandler?.postDelayed({
                                stopRecording()
                            }, RECORDING_DURATION)
                            
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to start capture session", e)
                        }
                    }
                    
                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.e(TAG, "Failed to configure capture session")
                    }
                },
                backgroundHandler
            )
            
        } catch (e: Exception) {
            Log.e(TAG, "Error starting recording session", e)
        }
    }
    
    fun getRecordedVideoPath(): String? {
        return if (videoFile?.exists() == true) videoFile?.absolutePath else null
    }
    
    fun isCurrentlyRecording(): Boolean {
        return isRecording
    }
}
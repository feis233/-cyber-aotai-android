package com.example.engine3d

import android.view.Choreographer
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.filament.android.UiHelper

@Composable
fun VulkanAoTaiViewport(
    sceneState: Scene3DState,
    onBackendResolved: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val vulkanEngine = remember { VulkanAoTaiEngine() }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(vulkanEngine.activeBackendName) {
        onBackendResolved(vulkanEngine.activeBackendName)
    }

    LaunchedEffect(sceneState) {
        vulkanEngine.updateState(sceneState)
    }

    // Gently re-frame ideal Third-Person God View angle when switching camera mode
    LaunchedEffect(sceneState.cameraMode) {
        vulkanEngine.resetCameraView()
    }

    val choreographer = remember { Choreographer.getInstance() }
    val uiHelper = remember { UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK) }

    val frameCallback = remember(vulkanEngine, uiHelper) {
        object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                choreographer.postFrameCallback(this)
                if (uiHelper.isReadyToRender) {
                    vulkanEngine.renderFrame(frameTimeNanos)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, vulkanEngine) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> choreographer.postFrameCallback(frameCallback)
                Lifecycle.Event.ON_PAUSE -> choreographer.removeFrameCallback(frameCallback)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        choreographer.postFrameCallback(frameCallback)
        onDispose {
            choreographer.removeFrameCallback(frameCallback)
            lifecycleOwner.lifecycle.removeObserver(observer)
            uiHelper.detach()
            vulkanEngine.destroy()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val scaleDetector = ScaleGestureDetector(
                context,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        vulkanEngine.onPinchZoom(detector.scaleFactor)
                        return true
                    }
                },
            )
            val gestureDetector = GestureDetector(
                context,
                object : GestureDetector.SimpleOnGestureListener() {
                    override fun onDown(e: MotionEvent): Boolean = true

                    override fun onDoubleTap(e: MotionEvent): Boolean {
                        vulkanEngine.resetCameraView()
                        return true
                    }

                    override fun onScroll(
                        e1: MotionEvent?,
                        e2: MotionEvent,
                        distanceX: Float,
                        distanceY: Float,
                    ): Boolean {
                        if (!scaleDetector.isInProgress) {
                            vulkanEngine.onOrbitDrag(-distanceX, -distanceY)
                        }
                        return true
                    }
                },
            )

            object : SurfaceView(context) {
                override fun onTouchEvent(event: MotionEvent): Boolean {
                    scaleDetector.onTouchEvent(event)
                    gestureDetector.onTouchEvent(event)
                    return true
                }
            }.apply {
                uiHelper.renderCallback = object : UiHelper.RendererCallback {
                    override fun onNativeWindowChanged(surface: Surface) {
                        vulkanEngine.onSurfaceAvailable(surface)
                    }

                    override fun onDetachedFromSurface() {
                        vulkanEngine.onSurfaceDetached()
                    }

                    override fun onResized(width: Int, height: Int) {
                        vulkanEngine.onResize(width, height)
                    }
                }
                uiHelper.attachTo(this)
            }
        },
        update = {
            vulkanEngine.updateState(sceneState)
        },
    )
}

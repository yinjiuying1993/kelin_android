package com.kelin.app.feature.room

import android.app.ActivityManager
import android.content.Context
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import android.view.View as AndroidViewWidget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.SwapChainFlags
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val OPENGL_ES_3_0_VERSION = 0x30000
private const val ASSET_READ_CHUNK_BYTES = 64 * 1024

internal fun isOpenGlEs3Supported(context: Context): Boolean = try {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val reqGlEsVersion = activityManager?.deviceConfigurationInfo?.reqGlEsVersion ?: 0
    reqGlEsVersion >= OPENGL_ES_3_0_VERSION
} catch (_: Throwable) {
    false
}

internal fun assetExistsInContext(context: Context, assetPath: String): Boolean = try {
    context.assets.open(assetPath).use { true }
} catch (_: Throwable) {
    false
}

private object FilamentRuntimeInitializer {
    @Volatile
    private var initialized: Boolean = false

    fun ensureInitialized(): Boolean {
        if (initialized) return true
        return synchronized(this) {
            if (initialized) return true
            try {
                Filament.init()
                Gltfio.init()
                Utils.init()
                initialized = true
                true
            } catch (_: Throwable) {
                false
            }
        }
    }
}

/**
 * Transparent-background Filament TextureView rendering the Room spirit GLB model.
 * Disables all 3D camera gestures and touch interception so taps pass through to Compose.
 */
@Composable
internal fun RoomSpirit3DModelView(
    assetPath: String,
    onModelReady: () -> Unit,
    onRenderFailed: (Spirit3DFallbackReason) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnReady = rememberUpdatedState(onModelReady)
    val currentOnFailed = rememberUpdatedState(onRenderFailed)

    val controller = remember(context) {
        RoomSpiritFilamentController(
            context = context.applicationContext,
            onReady = { currentOnReady.value.invoke() },
            onFailed = { reason -> currentOnFailed.value.invoke(reason) },
        )
    }

    LaunchedEffect(controller, assetPath) {
        controller.loadModel(assetPath)
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.resume()
                Lifecycle.Event.ON_PAUSE -> controller.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            controller.resume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.destroy()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            TextureView(viewContext).apply {
                isOpaque = false
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                importantForAccessibility = AndroidViewWidget.IMPORTANT_FOR_ACCESSIBILITY_NO
                setOnTouchListener { _, _ -> false }
                controller.attach(this)
            }
        },
    )
}

private class RoomSpiritFilamentController(
    private val context: Context,
    private val onReady: () -> Unit,
    private val onFailed: (Spirit3DFallbackReason) -> Unit,
) {
    private val choreographer: Choreographer = Choreographer.getInstance()
    private val uiHelper: UiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
        isOpaque = false
    }

    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var cameraEntity: Int = 0
    private var keyLightEntity: Int = 0
    private var indirectLight: IndirectLight? = null
    private var swapChain: SwapChain? = null
    private var materialProvider: UbershaderProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var asset: FilamentAsset? = null

    private var modelBoundingBox: SpiritBoundingBox? = null
    private var viewportWidth: Int = 0
    private var viewportHeight: Int = 0
    private var isResumed: Boolean = false
    private var isFrameScheduled: Boolean = false
    private var isDestroyed: Boolean = false
    private var hasNotifiedReady: Boolean = false
    private var hasFailed: Boolean = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            isFrameScheduled = false
            if (isDestroyed || !isResumed) return
            renderFrame(frameTimeNanos)
            scheduleNextFrame()
        }
    }

    private val rendererCallback = object : UiHelper.RendererCallback {
        override fun onNativeWindowChanged(surface: Surface) {
            if (isDestroyed || hasFailed) return
            val activeEngine = engine ?: return
            try {
                swapChain?.let { activeEngine.destroySwapChain(it) }
                swapChain = activeEngine.createSwapChain(
                    surface,
                    uiHelper.swapChainFlags or SwapChainFlags.CONFIG_TRANSPARENT,
                )
            } catch (_: Throwable) {
                reportFailure(Spirit3DFallbackReason.RENDERER_INIT_FAILED)
            }
        }

        override fun onDetachedFromSurface() {
            val activeEngine = engine ?: return
            swapChain?.let {
                activeEngine.destroySwapChain(it)
                swapChain = null
            }
            activeEngine.flushAndWait()
        }

        override fun onResized(width: Int, height: Int) {
            if (isDestroyed || hasFailed) return
            viewportWidth = width
            viewportHeight = height
            view?.viewport = Viewport(0, 0, width, height)
            updateCameraFraming()
        }
    }

    fun attach(textureView: TextureView) {
        if (isDestroyed || hasFailed) return
        if (!initFilamentIfNeeded()) {
            reportFailure(Spirit3DFallbackReason.RENDERER_INIT_FAILED)
            return
        }
        try {
            uiHelper.renderCallback = rendererCallback
            uiHelper.attachTo(textureView)
            if (isResumed) {
                scheduleNextFrame()
            }
        } catch (_: Throwable) {
            reportFailure(Spirit3DFallbackReason.RENDERER_INIT_FAILED)
        }
    }

    suspend fun loadModel(assetPath: String) {
        if (isDestroyed || hasFailed) return
        if (!initFilamentIfNeeded()) {
            reportFailure(Spirit3DFallbackReason.RENDERER_INIT_FAILED)
            return
        }
        val buffer = withContext(Dispatchers.IO) {
            readAssetToDirectBuffer(assetPath)
        }
        if (isDestroyed || hasFailed) return
        if (buffer == null) {
            reportFailure(Spirit3DFallbackReason.MODEL_LOAD_FAILED)
            return
        }
        installModelOnMainThread(buffer)
    }

    fun resume() {
        if (isDestroyed || hasFailed) return
        isResumed = true
        scheduleNextFrame()
    }

    fun pause() {
        isResumed = false
        cancelScheduledFrame()
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        isResumed = false
        cancelScheduledFrame()

        runCatching { uiHelper.detach() }

        val activeEngine = engine
        if (activeEngine != null) {
            runCatching {
                swapChain?.let { activeEngine.destroySwapChain(it) }
                swapChain = null
            }
            runCatching {
                asset?.let { loadedAsset ->
                    scene?.removeEntities(loadedAsset.entities)
                    assetLoader?.destroyAsset(loadedAsset)
                }
                asset = null
            }
            runCatching {
                resourceLoader?.asyncCancelLoad()
                resourceLoader?.evictResourceData()
                resourceLoader?.destroy()
                resourceLoader = null
            }
            runCatching {
                assetLoader?.destroy()
                assetLoader = null
            }
            runCatching {
                materialProvider?.destroyMaterials()
                materialProvider?.destroy()
                materialProvider = null
            }
            runCatching {
                if (keyLightEntity != 0) {
                    scene?.removeEntity(keyLightEntity)
                    activeEngine.destroyEntity(keyLightEntity)
                    EntityManager.get().destroy(keyLightEntity)
                    keyLightEntity = 0
                }
            }
            runCatching {
                scene?.indirectLight = null
                indirectLight?.let { activeEngine.destroyIndirectLight(it) }
                indirectLight = null
            }
            runCatching {
                if (cameraEntity != 0) {
                    activeEngine.destroyCameraComponent(cameraEntity)
                    EntityManager.get().destroy(cameraEntity)
                    cameraEntity = 0
                }
                camera = null
            }
            runCatching {
                scene?.let { activeEngine.destroyScene(it) }
                scene = null
            }
            runCatching {
                view?.let { activeEngine.destroyView(it) }
                view = null
            }
            runCatching {
                renderer?.let { activeEngine.destroyRenderer(it) }
                renderer = null
            }
            runCatching { activeEngine.flushAndWait() }
            runCatching { activeEngine.destroy() }
            engine = null
        }
    }

    private fun initFilamentIfNeeded(): Boolean {
        if (engine != null) return true
        if (!FilamentRuntimeInitializer.ensureInitialized()) return false
        return try {
            val createdEngine = Engine.create()
            val createdRenderer = createdEngine.createRenderer().apply {
                clearOptions = Renderer.ClearOptions().apply {
                    clear = true
                    clearColor = floatArrayOf(0f, 0f, 0f, 0f)
                }
            }
            val createdScene = createdEngine.createScene()
            val createdCameraEntity = EntityManager.get().create()
            val createdCamera = createdEngine.createCamera(createdCameraEntity)
            val createdView = createdEngine.createView().apply {
                blendMode = View.BlendMode.TRANSLUCENT
                antiAliasing = View.AntiAliasing.FXAA
                multiSampleAntiAliasingOptions = View.MultiSampleAntiAliasingOptions().apply {
                    enabled = true
                    sampleCount = 4
                }
                scene = createdScene
                camera = createdCamera
            }

            // Directional purple-tinted key light + white ambient IBL matching iOS Room lighting.
            val direction = RoomSpirit3DLighting.normalizedKeyLightDirection()
            val createdKeyLightEntity = EntityManager.get().create()
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(
                    RoomSpirit3DLighting.KEY_LIGHT_COLOR_R,
                    RoomSpirit3DLighting.KEY_LIGHT_COLOR_G,
                    RoomSpirit3DLighting.KEY_LIGHT_COLOR_B,
                )
                .intensity(RoomSpirit3DLighting.KEY_LIGHT_INTENSITY_LUX)
                .direction(direction[0], direction[1], direction[2])
                .castShadows(false)
                .build(createdEngine, createdKeyLightEntity)
            createdScene.addEntity(createdKeyLightEntity)

            val createdIndirectLight = IndirectLight.Builder()
                .irradiance(1, RoomSpirit3DLighting.whiteAmbientIrradianceSh())
                .intensity(RoomSpirit3DLighting.AMBIENT_LIGHT_INTENSITY)
                .build(createdEngine)
            createdScene.indirectLight = createdIndirectLight

            val createdMaterialProvider = UbershaderProvider(createdEngine)
            val createdAssetLoader = AssetLoader(
                createdEngine,
                createdMaterialProvider,
                EntityManager.get(),
            )
            val createdResourceLoader = ResourceLoader(createdEngine)

            engine = createdEngine
            renderer = createdRenderer
            scene = createdScene
            view = createdView
            camera = createdCamera
            cameraEntity = createdCameraEntity
            keyLightEntity = createdKeyLightEntity
            indirectLight = createdIndirectLight
            materialProvider = createdMaterialProvider
            assetLoader = createdAssetLoader
            resourceLoader = createdResourceLoader
            true
        } catch (_: Throwable) {
            destroy()
            false
        }
    }

    private fun readAssetToDirectBuffer(assetPath: String): ByteBuffer? {
        // Prefer openFd for uncompressed GLB assets so we stream directly into one direct ByteBuffer
        // without allocating a 50MB intermediate heap ByteArray.
        try {
            context.assets.openFd(assetPath).use { afd ->
                val length = afd.declaredLength
                if (length > 0L && length <= Int.MAX_VALUE) {
                    val directBuffer = ByteBuffer.allocateDirect(length.toInt())
                    FileInputStream(afd.fileDescriptor).use { fis ->
                        val channel = fis.channel
                        channel.position(afd.startOffset)
                        var remaining = length
                        val chunk = ByteArray(ASSET_READ_CHUNK_BYTES)
                        while (remaining > 0L) {
                            val toRead = minOf(remaining, chunk.size.toLong()).toInt()
                            val read = fis.read(chunk, 0, toRead)
                            if (read <= 0) break
                            directBuffer.put(chunk, 0, read)
                            remaining -= read
                        }
                    }
                    directBuffer.flip()
                    return directBuffer
                }
            }
        } catch (_: Throwable) {
            // Fall back to stream open if the asset is compressed.
        }

        return try {
            context.assets.open(assetPath).use { input ->
                val bytes = input.readBytes()
                ByteBuffer.allocateDirect(bytes.size).apply {
                    put(bytes)
                    rewind()
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun installModelOnMainThread(buffer: ByteBuffer) {
        val activeEngine = engine ?: return
        val activeScene = scene ?: return
        val activeAssetLoader = assetLoader ?: return
        val activeResourceLoader = resourceLoader ?: return

        try {
            asset?.let { previous ->
                activeScene.removeEntities(previous.entities)
                activeAssetLoader.destroyAsset(previous)
                asset = null
            }

            val createdAsset = activeAssetLoader.createAsset(buffer)
                ?: throw IllegalStateException("Failed to decode GLB asset")
            activeResourceLoader.loadResources(createdAsset)
            createdAsset.releaseSourceData()

            val box = createdAsset.boundingBox
            val center = box.center
            val halfExtent = box.halfExtent
            val spiritBox = SpiritBoundingBox(
                centerX = center[0].toDouble(),
                centerY = center[1].toDouble(),
                centerZ = center[2].toDouble(),
                halfExtentX = halfExtent[0].toDouble(),
                halfExtentY = halfExtent[1].toDouble(),
                halfExtentZ = halfExtent[2].toDouble(),
            )
            modelBoundingBox = spiritBox

            val transformManager = activeEngine.transformManager
            val rootInstance = transformManager.getInstance(createdAsset.root)
            if (rootInstance != 0) {
                val transform = RoomSpirit3DFraming.computeModelCenteringTransform(spiritBox)
                transformManager.setTransform(rootInstance, transform.toColumnMajorMatrix())
            }

            activeScene.addEntities(createdAsset.entities)
            asset = createdAsset
            updateCameraFraming()
        } catch (_: Throwable) {
            reportFailure(Spirit3DFallbackReason.MODEL_LOAD_FAILED)
        }
    }

    private fun updateCameraFraming() {
        val activeCamera = camera ?: return
        val box = modelBoundingBox ?: return
        val pose = RoomSpirit3DFraming.computeCameraPose(
            boundingBox = box,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
        )
        activeCamera.setProjection(
            pose.verticalFovDegrees,
            pose.aspect,
            pose.near,
            pose.far,
            Camera.Fov.VERTICAL,
        )
        activeCamera.lookAt(
            pose.eyeX, pose.eyeY, pose.eyeZ,
            pose.targetX, pose.targetY, pose.targetZ,
            pose.upX, pose.upY, pose.upZ,
        )
    }

    private fun renderFrame(frameTimeNanos: Long) {
        val activeRenderer = renderer ?: return
        val activeView = view ?: return
        val activeSwapChain = swapChain ?: return
        if (!uiHelper.isReadyToRender) return

        try {
            if (activeRenderer.beginFrame(activeSwapChain, frameTimeNanos)) {
                activeRenderer.render(activeView)
                activeRenderer.endFrame()
                if (!hasNotifiedReady && asset != null) {
                    hasNotifiedReady = true
                    onReady()
                }
            }
        } catch (_: Throwable) {
            reportFailure(Spirit3DFallbackReason.RENDERER_INIT_FAILED)
        }
    }

    private fun scheduleNextFrame() {
        if (isDestroyed || !isResumed || isFrameScheduled || hasFailed) return
        isFrameScheduled = true
        choreographer.postFrameCallback(frameCallback)
    }

    private fun cancelScheduledFrame() {
        if (!isFrameScheduled) return
        isFrameScheduled = false
        choreographer.removeFrameCallback(frameCallback)
    }

    private fun reportFailure(reason: Spirit3DFallbackReason) {
        if (hasFailed) return
        hasFailed = true
        cancelScheduledFrame()
        onFailed(reason)
    }
}

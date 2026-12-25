package me.magnum.melonds.domain.model

internal fun resolveThreadedRendering(renderer: VideoRenderer, requested: Boolean): Boolean = when (renderer) {
    VideoRenderer.SOFTWARE -> requested
    VideoRenderer.VULKAN -> true
    VideoRenderer.OPENGL, VideoRenderer.COMPUTE -> false
}

data class EnhancementConfiguration(
    val textureUpscaling: Boolean,
    val textureDump: Boolean,
    val textureReplacement: Boolean,
    val textureDirectory: String,
    val widescreen: Boolean,
    val ambientOcclusion: Boolean,
    val rimLight: Boolean,
    val modelSmoothing: Boolean,
    val frameInterpolation: Boolean,
    val sunShadows: Boolean,
    val smoothFont: Boolean,
    val wallShading: Boolean,
    val solidModels: Boolean,
    val itemIcons: Boolean,
    val cameraZoom: Int,
    val perspective: Int,
)

data class RendererConfiguration(
    val renderer: VideoRenderer,
    val videoFiltering: VideoFiltering,
    val threadedRendering: Boolean,
    internal val internalResolutionScaling: Int,
    val rendererDebugToolsEnabled: Boolean,
    val rendererDebugBgObjEnabled: Boolean,
    val rendererDebugLatchTraceEnabled: Boolean,
    val conservativeCoverageEnabled: Boolean,
    val conservativeCoveragePx: Float,
    val conservativeCoverageDepthBias: Float,
    val conservativeCoverageApplyRepeat: Boolean,
    val conservativeCoverageApplyClamp: Boolean,
    val debug3dClearMagenta: Boolean,
    val enhancements: EnhancementConfiguration,
    val retroArchShader: RetroArchShaderConfiguration,
) {

    val resolutionScaling get() = when (renderer) {
        VideoRenderer.SOFTWARE -> 1
        VideoRenderer.OPENGL -> internalResolutionScaling
        VideoRenderer.VULKAN -> internalResolutionScaling
        VideoRenderer.COMPUTE -> internalResolutionScaling
    }
}

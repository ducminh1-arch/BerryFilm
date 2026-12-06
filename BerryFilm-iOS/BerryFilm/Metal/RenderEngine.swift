import Foundation
import Metal
import MetalKit
import CoreVideo
import QuartzCore
import UIKit
import BerryFilmCore

public struct BerryUniforms {
    public var time: Float
    public var lutIntensity: Float
    public var bloomIntensity: Float
    public var grainIntensity: Float
    public var vignetteIntensity: Float
    public var lightLeakIntensity: Float
    public var lightLeakType: Int32
    public var exposure: Float
    public var contrast: Float
    public var warmth: Float
    public var tint: Float
    public var flipX: Int32
    public var resolutionX: Float
    public var resolutionY: Float
    public var uvScaleX: Float
    public var uvScaleY: Float
}

public enum FrameSourceMode {
    case liveCamera
    case demo
    case staticImage
}

public final class RenderEngine: NSObject, MTKViewDelegate, ObservableObject {
    public let device: MTLDevice
    private let commandQueue: MTLCommandQueue
    private let pipelineState: MTLRenderPipelineState
    private var textureCache: CVMetalTextureCache?

    private var lutTexture: MTLTexture?
    private var demoTexture: MTLTexture?
    private var staticImageTexture: MTLTexture?

    private let lock = NSLock()
    private var latestCameraPixelBuffer: CVPixelBuffer?
    private var shaderTime: Float = 0.0
    private var fpsFrameCount: Int = 0
    private var fpsLastTimestamp: CFTimeInterval = CACurrentMediaTime()

    private let demoScene = DemoScene()
    private let demoStartTime: CFTimeInterval = CACurrentMediaTime()

    @Published public private(set) var currentPreset: Preset = Presets.defaultPreset
    @Published public var shaderParams: ShaderParams = ShaderParams.fromPreset(Presets.defaultPreset)
    @Published public private(set) var fps: Int = 0
    @Published public var frameSourceMode: FrameSourceMode = .demo
    @Published public var isFrontCamera: Bool = true

    public override init() {
        guard let metalDevice = MTLCreateSystemDefaultDevice(),
              let queue = metalDevice.makeCommandQueue() else {
            fatalError("Metal is not supported on this device")
        }
        self.device = metalDevice
        self.commandQueue = queue

        guard let library = metalDevice.makeDefaultLibrary(),
              let vertexFunc = library.makeFunction(name: "berryVertexShader"),
              let fragmentFunc = library.makeFunction(name: "berryFragmentShader") else {
            fatalError("Failed to load Metal shaders")
        }

        let pipelineDescriptor = MTLRenderPipelineDescriptor()
        pipelineDescriptor.vertexFunction = vertexFunc
        pipelineDescriptor.fragmentFunction = fragmentFunc
        pipelineDescriptor.colorAttachments[0].pixelFormat = .bgra8Unorm

        do {
            self.pipelineState = try metalDevice.makeRenderPipelineState(descriptor: pipelineDescriptor)
        } catch {
            fatalError("Failed to create MTLRenderPipelineState: \(error)")
        }

        super.init()

        var cache: CVMetalTextureCache?
        CVMetalTextureCacheCreate(kCFAllocatorDefault, nil, metalDevice, nil, &cache)
        self.textureCache = cache

        self.demoTexture = makeTexture(width: DemoScene.width, height: DemoScene.height, pixelFormat: .bgra8Unorm)
        selectPreset(Presets.defaultPreset)
    }

    public func selectPreset(_ preset: Preset) {
        currentPreset = preset
        shaderParams = shaderParams.applyingPreset(preset)
        uploadLutTexture(for: preset.id)
    }

    public func updateCameraPixelBuffer(_ pixelBuffer: CVPixelBuffer) {
        lock.lock()
        latestCameraPixelBuffer = pixelBuffer
        lock.unlock()
    }

    public func setStaticImage(_ image: UIImage) {
        guard let texture = makeTexture(from: image) else { return }
        lock.lock()
        staticImageTexture = texture
        lock.unlock()
        DispatchQueue.main.async {
            self.frameSourceMode = .staticImage
        }
    }

    public func clearStaticImage(useLiveCamera: Bool) {
        lock.lock()
        staticImageTexture = nil
        lock.unlock()
        frameSourceMode = useLiveCamera ? .liveCamera : .demo
    }

    public func captureFrame(outputWidth: Int, outputHeight: Int) -> UIImage? {
        guard outputWidth > 0, outputHeight > 0,
              let lut = lutTexture,
              let sourceTex = resolveSourceTexture() else {
            return nil
        }

        let descriptor = MTLTextureDescriptor.texture2DDescriptor(
            pixelFormat: .bgra8Unorm,
            width: outputWidth,
            height: outputHeight,
            mipmapped: false
        )
        descriptor.usage = [.renderTarget, .shaderRead]
        guard let offscreenTex = device.makeTexture(descriptor: descriptor) else {
            return nil
        }

        let renderPassDescriptor = MTLRenderPassDescriptor()
        renderPassDescriptor.colorAttachments[0].texture = offscreenTex
        renderPassDescriptor.colorAttachments[0].loadAction = .clear
        renderPassDescriptor.colorAttachments[0].storeAction = .store
        renderPassDescriptor.colorAttachments[0].clearColor = MTLClearColor(red: 0, green: 0, blue: 0, alpha: 1)

        let srcAspect = Float(sourceTex.width) / Float(sourceTex.height)
        let dstAspect = Float(outputWidth) / Float(outputHeight)
        let uvScaleX: Float
        let uvScaleY: Float
        if srcAspect > dstAspect {
            uvScaleX = dstAspect / srcAspect
            uvScaleY = 1.0
        } else {
            uvScaleX = 1.0
            uvScaleY = srcAspect / dstAspect
        }

        let shouldFlipX: Int32 = (frameSourceMode == .liveCamera && isFrontCamera) ? 1 : 0
        let params = shaderParams
        var uniforms = BerryUniforms(
            time: shaderTime,
            lutIntensity: params.lutIntensity,
            bloomIntensity: params.bloom,
            grainIntensity: params.grain,
            vignetteIntensity: params.vignette,
            lightLeakIntensity: params.lightLeakIntensity,
            lightLeakType: Int32(params.lightLeakType),
            exposure: params.exposure,
            contrast: params.contrast,
            warmth: params.warmth,
            tint: params.tint,
            flipX: shouldFlipX,
            resolutionX: Float(outputWidth),
            resolutionY: Float(outputHeight),
            uvScaleX: uvScaleX,
            uvScaleY: uvScaleY
        )

        guard let commandBuffer = commandQueue.makeCommandBuffer(),
              let encoder = commandBuffer.makeRenderCommandEncoder(descriptor: renderPassDescriptor) else {
            return nil
        }

        encoder.setRenderPipelineState(pipelineState)
        encoder.setVertexBytes(&uniforms, length: MemoryLayout<BerryUniforms>.stride, index: 0)
        encoder.setFragmentBytes(&uniforms, length: MemoryLayout<BerryUniforms>.stride, index: 0)
        encoder.setFragmentTexture(sourceTex, index: 0)
        encoder.setFragmentTexture(lut, index: 1)
        encoder.drawPrimitives(type: .triangleStrip, vertexStart: 0, vertexCount: 4)
        encoder.endEncoding()

        commandBuffer.commit()
        commandBuffer.waitUntilCompleted()

        let bytesPerRow = outputWidth * 4
        var rawBytes = [UInt8](repeating: 0, count: bytesPerRow * outputHeight)
        offscreenTex.getBytes(
            &rawBytes,
            bytesPerRow: bytesPerRow,
            from: MTLRegionMake2D(0, 0, outputWidth, outputHeight),
            mipmapLevel: 0
        )

        let data = Data(rawBytes)
        guard let provider = CGDataProvider(data: data as CFData) else {
            return nil
        }
        let colorSpace = CGColorSpaceCreateDeviceRGB()
        let bitmapInfo = CGBitmapInfo(rawValue: CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.premultipliedFirst.rawValue)

        guard let cgImage = CGImage(
            width: outputWidth,
            height: outputHeight,
            bitsPerComponent: 8,
            bitsPerPixel: 32,
            bytesPerRow: bytesPerRow,
            space: colorSpace,
            bitmapInfo: bitmapInfo,
            provider: provider,
            decode: nil,
            shouldInterpolate: true,
            intent: .defaultIntent
        ) else {
            return nil
        }

        return UIImage(cgImage: cgImage, scale: 1.0, orientation: .up)
    }

    public func renderFilteredFrame(into pixelBuffer: CVPixelBuffer, width: Int, height: Int) -> Bool {
        guard width > 0, height > 0,
              let cache = textureCache,
              let lut = lutTexture,
              let sourceTex = resolveSourceTexture() else {
            return false
        }

        var cvTex: CVMetalTexture?
        let status = CVMetalTextureCacheCreateTextureFromImage(
            kCFAllocatorDefault,
            cache,
            pixelBuffer,
            nil,
            .bgra8Unorm,
            width,
            height,
            0,
            &cvTex
        )
        guard status == kCVReturnSuccess,
              let cvTex = cvTex,
              let targetTex = CVMetalTextureGetTexture(cvTex) else {
            return false
        }

        let renderPassDescriptor = MTLRenderPassDescriptor()
        renderPassDescriptor.colorAttachments[0].texture = targetTex
        renderPassDescriptor.colorAttachments[0].loadAction = .clear
        renderPassDescriptor.colorAttachments[0].storeAction = .store
        renderPassDescriptor.colorAttachments[0].clearColor = MTLClearColor(red: 0, green: 0, blue: 0, alpha: 1)

        let srcAspect = Float(sourceTex.width) / Float(sourceTex.height)
        let dstAspect = Float(width) / Float(height)
        let uvScaleX: Float
        let uvScaleY: Float
        if srcAspect > dstAspect {
            uvScaleX = dstAspect / srcAspect
            uvScaleY = 1.0
        } else {
            uvScaleX = 1.0
            uvScaleY = srcAspect / dstAspect
        }

        let shouldFlipX: Int32 = (frameSourceMode == .liveCamera && isFrontCamera) ? 1 : 0
        shaderTime += 0.016
        let params = shaderParams
        var uniforms = BerryUniforms(
            time: shaderTime,
            lutIntensity: params.lutIntensity,
            bloomIntensity: params.bloom,
            grainIntensity: params.grain,
            vignetteIntensity: params.vignette,
            lightLeakIntensity: params.lightLeakIntensity,
            lightLeakType: Int32(params.lightLeakType),
            exposure: params.exposure,
            contrast: params.contrast,
            warmth: params.warmth,
            tint: params.tint,
            flipX: shouldFlipX,
            resolutionX: Float(width),
            resolutionY: Float(height),
            uvScaleX: uvScaleX,
            uvScaleY: uvScaleY
        )

        guard let commandBuffer = commandQueue.makeCommandBuffer(),
              let encoder = commandBuffer.makeRenderCommandEncoder(descriptor: renderPassDescriptor) else {
            return false
        }

        encoder.setRenderPipelineState(pipelineState)
        encoder.setVertexBytes(&uniforms, length: MemoryLayout<BerryUniforms>.stride, index: 0)
        encoder.setFragmentBytes(&uniforms, length: MemoryLayout<BerryUniforms>.stride, index: 0)
        encoder.setFragmentTexture(sourceTex, index: 0)
        encoder.setFragmentTexture(lut, index: 1)
        encoder.drawPrimitives(type: .triangleStrip, vertexStart: 0, vertexCount: 4)
        encoder.endEncoding()

        commandBuffer.commit()
        commandBuffer.waitUntilCompleted()
        return true
    }

    public func mtkView(_ view: MTKView, drawableSizeWillChange size: CGSize) {
        // Aspect-fill crop adjusts dynamically per frame in draw(in:)
    }

    public func draw(in view: MTKView) {
        guard let renderPassDescriptor = view.currentRenderPassDescriptor,
              let drawable = view.currentDrawable,
              let lut = lutTexture else {
            return
        }

        let drawableWidth = Float(view.drawableSize.width)
        let drawableHeight = Float(view.drawableSize.height)
        guard drawableWidth > 0, drawableHeight > 0 else { return }

        guard let sourceTex = resolveSourceTexture() else { return }

        let srcAspect = Float(sourceTex.width) / Float(sourceTex.height)
        let dstAspect = drawableWidth / drawableHeight
        let uvScaleX: Float
        let uvScaleY: Float
        if srcAspect > dstAspect {
            uvScaleX = dstAspect / srcAspect
            uvScaleY = 1.0
        } else {
            uvScaleX = 1.0
            uvScaleY = srcAspect / dstAspect
        }

        let shouldFlipX: Int32 = (frameSourceMode == .liveCamera && isFrontCamera) ? 1 : 0

        shaderTime += 0.016
        let params = shaderParams
        var uniforms = BerryUniforms(
            time: shaderTime,
            lutIntensity: params.lutIntensity,
            bloomIntensity: params.bloom,
            grainIntensity: params.grain,
            vignetteIntensity: params.vignette,
            lightLeakIntensity: params.lightLeakIntensity,
            lightLeakType: Int32(params.lightLeakType),
            exposure: params.exposure,
            contrast: params.contrast,
            warmth: params.warmth,
            tint: params.tint,
            flipX: shouldFlipX,
            resolutionX: drawableWidth,
            resolutionY: drawableHeight,
            uvScaleX: uvScaleX,
            uvScaleY: uvScaleY
        )

        guard let commandBuffer = commandQueue.makeCommandBuffer(),
              let encoder = commandBuffer.makeRenderCommandEncoder(descriptor: renderPassDescriptor) else {
            return
        }

        encoder.setRenderPipelineState(pipelineState)
        encoder.setVertexBytes(&uniforms, length: MemoryLayout<BerryUniforms>.stride, index: 0)
        encoder.setFragmentBytes(&uniforms, length: MemoryLayout<BerryUniforms>.stride, index: 0)
        encoder.setFragmentTexture(sourceTex, index: 0)
        encoder.setFragmentTexture(lut, index: 1)
        encoder.drawPrimitives(type: .triangleStrip, vertexStart: 0, vertexCount: 4)
        encoder.endEncoding()

        commandBuffer.present(drawable)
        commandBuffer.commit()

        trackFps()
    }

    private func resolveSourceTexture() -> MTLTexture? {
        switch frameSourceMode {
        case .liveCamera:
            lock.lock()
            let pixelBuffer = latestCameraPixelBuffer
            lock.unlock()
            if let pixelBuffer = pixelBuffer, let cache = textureCache {
                let width = CVPixelBufferGetWidth(pixelBuffer)
                let height = CVPixelBufferGetHeight(pixelBuffer)
                var cvTex: CVMetalTexture?
                let status = CVMetalTextureCacheCreateTextureFromImage(
                    kCFAllocatorDefault,
                    cache,
                    pixelBuffer,
                    nil,
                    .bgra8Unorm,
                    width,
                    height,
                    0,
                    &cvTex
                )
                if status == kCVReturnSuccess, let cvTex = cvTex {
                    return CVMetalTextureGetTexture(cvTex)
                }
            }
            return renderDemoTexture()

        case .demo:
            return renderDemoTexture()

        case .staticImage:
            lock.lock()
            let tex = staticImageTexture
            lock.unlock()
            return tex ?? renderDemoTexture()
        }
    }

    private func renderDemoTexture() -> MTLTexture? {
        guard let tex = demoTexture else { return nil }
        let elapsedMs = (CACurrentMediaTime() - demoStartTime) * 1000.0
        demoScene.render(timeMs: elapsedMs)
        let bytesPerRow = DemoScene.width * 4
        demoScene.pixelBuffer.withUnsafeBytes { ptr in
            if let baseAddress = ptr.baseAddress {
                tex.replace(
                    region: MTLRegionMake2D(0, 0, DemoScene.width, DemoScene.height),
                    mipmapLevel: 0,
                    withBytes: baseAddress,
                    bytesPerRow: bytesPerRow
                )
            }
        }
        return tex
    }

    private func uploadLutTexture(for presetId: PresetID) {
        let size = LutGenerator.texSize
        if lutTexture == nil {
            lutTexture = makeTexture(width: size, height: size, pixelFormat: .rgba8Unorm)
        }
        guard let tex = lutTexture else { return }
        let data = LutGenerator.generateLutData(presetId: presetId)
        let bytesPerRow = size * 4
        data.withUnsafeBytes { ptr in
            if let baseAddress = ptr.baseAddress {
                tex.replace(
                    region: MTLRegionMake2D(0, 0, size, size),
                    mipmapLevel: 0,
                    withBytes: baseAddress,
                    bytesPerRow: bytesPerRow
                )
            }
        }
    }

    private func makeTexture(width: Int, height: Int, pixelFormat: MTLPixelFormat) -> MTLTexture? {
        let descriptor = MTLTextureDescriptor.texture2DDescriptor(
            pixelFormat: pixelFormat,
            width: width,
            height: height,
            mipmapped: false
        )
        descriptor.usage = [.shaderRead]
        return device.makeTexture(descriptor: descriptor)
    }

    private func makeTexture(from image: UIImage) -> MTLTexture? {
        let cgImage: CGImage
        let width: Int
        let height: Int

        if image.imageOrientation == .up, let raw = image.cgImage {
            cgImage = raw
            width = raw.width
            height = raw.height
        } else {
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1.0
            let renderer = UIGraphicsImageRenderer(size: image.size, format: format)
            let normalized = renderer.image { _ in
                image.draw(in: CGRect(origin: .zero, size: image.size))
            }
            guard let normalizedCg = normalized.cgImage else { return nil }
            cgImage = normalizedCg
            width = normalizedCg.width
            height = normalizedCg.height
        }

        guard width > 0, height > 0 else { return nil }
        let bytesPerRow = width * 4
        var rawBytes = [UInt8](repeating: 0, count: bytesPerRow * height)
        let colorSpace = CGColorSpaceCreateDeviceRGB()
        let bitmapInfo = CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.premultipliedFirst.rawValue

        guard let context = CGContext(
            data: &rawBytes,
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: bytesPerRow,
            space: colorSpace,
            bitmapInfo: bitmapInfo
        ) else {
            return nil
        }

        context.draw(cgImage, in: CGRect(x: 0, y: 0, width: width, height: height))

        guard let texture = makeTexture(width: width, height: height, pixelFormat: .bgra8Unorm) else {
            return nil
        }
        rawBytes.withUnsafeBytes { ptr in
            if let baseAddress = ptr.baseAddress {
                texture.replace(
                    region: MTLRegionMake2D(0, 0, width, height),
                    mipmapLevel: 0,
                    withBytes: baseAddress,
                    bytesPerRow: bytesPerRow
                )
            }
        }
        return texture
    }

    private func trackFps() {
        fpsFrameCount += 1
        let now = CACurrentMediaTime()
        let elapsed = now - fpsLastTimestamp
        if elapsed >= 1.0 {
            let computed = Int((Double(fpsFrameCount) / elapsed).rounded())
            fpsFrameCount = 0
            fpsLastTimestamp = now
            DispatchQueue.main.async {
                self.fps = computed
            }
        }
    }
}

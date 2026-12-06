import SwiftUI
import MetalKit

public struct MetalView: UIViewRepresentable {
    @ObservedObject public var renderEngine: RenderEngine

    public init(renderEngine: RenderEngine) {
        self.renderEngine = renderEngine
    }

    public func makeUIView(context: Context) -> MTKView {
        let view = MTKView(frame: .zero, device: renderEngine.device)
        view.delegate = renderEngine
        view.colorPixelFormat = .bgra8Unorm
        view.framebufferOnly = true
        view.preferredFramesPerSecond = 60
        view.enableSetNeedsDisplay = false
        view.isPaused = false
        view.backgroundColor = .black
        return view
    }

    public func updateUIView(_ uiView: MTKView, context: Context) {
        // RenderEngine drives frame updates continuously at 60 fps
    }
}

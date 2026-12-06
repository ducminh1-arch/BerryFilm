import SwiftUI
import BerryFilmCore

@main
struct BerryFilmApp: App {
    var body: some Scene {
        WindowGroup {
            Phase2VerificationView()
        }
    }
}

private struct Phase2VerificationView: View {
    @Environment(\.scenePhase) private var scenePhase
    @StateObject private var captureSession = CaptureSession()
    @StateObject private var renderEngine = RenderEngine()

    @State private var showPhotoPicker = false
    @State private var forceDemoMode = false

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            MetalView(renderEngine: renderEngine)
                .ignoresSafeArea()

            VStack {
                HStack {
                    Text("\(renderEngine.fps) FPS")
                        .font(.system(size: 12, weight: .bold, design: .monospaced))
                        .foregroundColor(.white)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(Color.black.opacity(0.55))
                        .cornerRadius(8)

                    Spacer()

                    Button(action: {
                        captureSession.flipCamera()
                    }) {
                        Text(renderEngine.isFrontCamera ? "Flip (Front)" : "Flip (Back)")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(Color.black.opacity(0.55))
                            .cornerRadius(8)
                    }

                    Button(action: {
                        forceDemoMode.toggle()
                        syncFrameSourceMode()
                    }) {
                        Text(forceDemoMode ? "Live" : "Demo")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(forceDemoMode ? Color.pink.opacity(0.85) : Color.black.opacity(0.55))
                            .cornerRadius(8)
                    }

                    Button(action: {
                        showPhotoPicker = true
                    }) {
                        Text("Upload")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(Color.black.opacity(0.55))
                            .cornerRadius(8)
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 12)

                Spacer()

                if renderEngine.frameSourceMode == .staticImage {
                    Button(action: {
                        let useLive = !forceDemoMode && !captureSession.isDemoMode
                        renderEngine.clearStaticImage(useLiveCamera: useLive)
                    }) {
                        Text("Back to Camera / Demo")
                            .font(.system(size: 12, weight: .bold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(Color.pink.opacity(0.85))
                            .cornerRadius(14)
                    }
                    .padding(.bottom, 6)
                }

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(Presets.all) { preset in
                            let isActive = renderEngine.currentPreset.id == preset.id
                            Button(action: {
                                renderEngine.selectPreset(preset)
                            }) {
                                VStack(spacing: 2) {
                                    Text(preset.name)
                                        .font(.system(size: 12, weight: .bold))
                                    Text(preset.krName)
                                        .font(.system(size: 10))
                                        .opacity(0.8)
                                }
                                .foregroundColor(isActive ? .black : .white)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .background(isActive ? Color.white : Color.black.opacity(0.55))
                                .cornerRadius(14)
                            }
                        }
                    }
                    .padding(.horizontal, 14)
                }
                .padding(.bottom, 20)
            }
        }
        .onAppear {
            captureSession.onPixelBuffer = { pixelBuffer in
                renderEngine.updateCameraPixelBuffer(pixelBuffer)
            }
            captureSession.start()
            syncFrameSourceMode()
        }
        .onChange(of: captureSession.isDemoMode) { _ in
            syncFrameSourceMode()
        }
        .onChange(of: captureSession.isRunning) { _ in
            syncFrameSourceMode()
        }
        .onChange(of: captureSession.isFrontCamera) { newValue in
            renderEngine.isFrontCamera = newValue
        }
        .onChange(of: scenePhase) { phase in
            if phase == .active {
                captureSession.start()
            } else if phase == .background {
                captureSession.stop()
            }
        }
        .sheet(isPresented: $showPhotoPicker) {
            PhotoPicker { image in
                if let image = image {
                    renderEngine.setStaticImage(image)
                }
            }
        }
    }

    private func syncFrameSourceMode() {
        if renderEngine.frameSourceMode == .staticImage {
            return
        }
        if forceDemoMode || captureSession.isDemoMode || !captureSession.isRunning {
            renderEngine.frameSourceMode = .demo
        } else {
            renderEngine.frameSourceMode = .liveCamera
        }
        renderEngine.isFrontCamera = captureSession.isFrontCamera
    }
}

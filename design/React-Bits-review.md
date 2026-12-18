# React Bits review for Hermes Pocket

[Public catalog](https://reactbits.dev/get-started/index) · [Source snapshot](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content)

The navigation lists 237 entries. The source adds EvilEye and FlyingButton. This is a static scan of all 239 families across four code variants and 239 demos, with a closer source review of the shortlist. No paid Pro material was used. The table records source signals, not measurements of frame rate, battery use or accessibility compliance. Implementations were not all run. The linked source uses the JS and CSS edition.

## Screen decisions

- **FloatingLines** — Sign-in background, three layered waves.
- **GradientText** — Two-tone wordmark.
- **StarBorder** — Traveling highlight around Connect.
- **PromptBar** — Composer and send-to-stop shape interpolation.
- **ThoughtLine** — Tool trace, live activity, collapse on completion.
- **SourceStack** — Expandable grouped references.
- **AnimatedContent** — Short entrance for the newest response.
- **AnimatedList** — Command palette entrance and tap selection.
- **ShinyText** — Light sweep over active task label.

Only sign-in carries an animated decorative background. Floating Lines uses three families of sine waves with distinct spacing, phases and depth. Sampling them as paths suits a small portrait area. Soft Aurora and Topography do more noise and lighting work per pixel. Star Border works without hover, unlike pointer-driven specular highlights. Prompt Bar directly represents an interruptible turn. Fold Send would suggest successful delivery before the owner acknowledged a request. Thought Line shows actual tool labels and elapsed time, never hidden reasoning. Source Stack uses local initials and host names so rendering a message makes no third-party requests. The reveal runs on the response container once. Reanimating each incoming token would slow reading and interfere with selection. Text stays accessible when motion is disabled.

## Mobile controls in v0.5.17

Pocket draws these controls locally with Jetpack Compose. The [React Bits components](https://reactbits.dev/get-started/index) informed the layout and interaction design.

- **Pill Nav** keeps destinations under the header. A tap expands the current destination into four labeled shortcuts.
- **Rubber Segment** inspired the sliding selection in Sign-in, Library and Cron. A single spring moves the highlight. With motion disabled, the highlight switches instantly.
- **Spotlight Card** inspired the fixed corner light on cards. The next scheduled job gets a cached landscape with its time on the left. Neither effect needs a continuous animation.
- **Prompt Bar** separates the message from the controls. On narrow screens and at larger font sizes, the model and effort controls move to a separate row.

## Sprig in v0.5.18

The [Squish Switch](https://reactbits.dev/micro/squish-switch) interaction inspired the squash and stretch when Sprig jumps. Scaling one axis by the reciprocal of the other keeps the body area stable. [Spring Check](https://reactbits.dev/micro/spring-check) inspired a smaller second hop on completion. Both are sampled on the Compose drawing pass. When Android animations are disabled, the expression and color still convey the agent state.

## Coverage

Each entry has JS/CSS, JS/Tailwind, TS/CSS and TS/Tailwind source. Signals below come from inspecting JS/CSS and demo props. GPU means shader or 3D code markers. RAF means a requestAnimationFrame call is present. Reduced means an explicit reduced motion check. Tap includes click handlers. Common prop examples are sampled from demo definitions. A blank does not rule out a delegated behavior.

### Animations (39)

| Component | Render signals | Input signals | Motion | Demo controls |
|---|---|---|---|---|
| [Animated Content](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/AnimatedContent) | DOM | — | Reduced | container, distance, direction, reverse |
| [Blob Cursor](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/BlobCursor) | GPU | Tap, Pointer | RAF, Reduced | material, color, blend, size |
| [Click Spark](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/ClickSpark) | 2D | Tap, Pointer | RAF, Reduced | sparkColor, shape, sparkCount, sparkSize |
| [Crosshair](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/Crosshair) | 2D | Tap, Pointer | RAF, Reduced | color, containerRef, thickness, opacity |
| [Crystalized Ball](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/CrystalizedBall) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | preset, color, theme, size |
| [Cubes](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/Cubes) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | gridSize, gap, faceColor, edgeColor |
| [Cursor Grid](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/CursorGrid) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color, gridColor, cellSize, highlight |
| [Dither Veil](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/DitherVeil) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | src, fit, pattern, palette |
| [Elastic Mesh](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/ElasticMesh) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | text, src, fontFamily, fontWeight |
| [Electric Border](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/ElectricBorder) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | color, glowColor, speed, chaos |
| [Electric Logo](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/ElectricLogo) | GPU, 2D, SVG | Tap, Pointer | RAF, Reduced, Visibility | src, color, glowColor, scale |
| [Fade Content](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/FadeContent) | SVG | — | Reduced | container, effect, blur, duration |
| [Ghost Cursor](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/GhostCursor) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color, size, trailLength, inertia |
| [Glare Hover](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/GlareHover) | DOM | Tap, Pointer | RAF, Reduced, Visibility | mode, variant, glareColor, glareOpacity |
| [Glow Cursor](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/GlowCursor) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | color, secondaryColor, intensity, trailWidth |
| [Gradual Blur](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/GradualBlur) | DOM | Pointer | RAF | position, target, height, width |
| [Halftone Reveal](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/HalftoneReveal) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | src, fit, mode, shape |
| [Image Trail](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/ImageTrail) | DOM | Tap, Pointer | RAF, Reduced | items, size, aspectRatio, radius |
| [Laser Flow](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/LaserFlow) | GPU, 2D | Pointer | RAF, Reduced, Visibility | surfaceRef, beamPosition, surfaceLevel, color |
| [Logo Loop](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/LogoLoop) | DOM | Tap, Pointer | RAF, Reduced, Visibility | logos, speed, direction, width |
| [Magnet](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/Magnet) | DOM | Pointer | RAF, Reduced | padding, magnetStrength, exclusive, axis |
| [Meta Balls](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/MetaBalls) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color, cursorBallColor, variant, motion |
| [Metallic Paint](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/MetallicPaint) | GPU, 2D | Pointer | RAF, Reduced, Visibility | imageSrc, text, fontFamily, fontWeight |
| [Neon Logo](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/NeonLogo) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | src, text, fontFamily, fontWeight |
| [Noise](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/Noise) | 2D | — | RAF, Reduced, Visibility | opacity, size, fps, blendMode |
| [Orbit Images](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/OrbitImages) | SVG | Tap, Keys, Pointer | RAF, Reduced, Visibility | images, altPrefix, shape, customPath |
| [Pixel Swap](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/PixelSwap) | DOM | Tap, Keys, Pointer | RAF, Reduced | firstContent, secondContent, pattern, pixelSize |
| [Pixel Trail](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/PixelTrail) | GPU, 2D | Tap, Pointer | RAF, Visibility | gridSize, trailSize, maxAge, interpolate |
| [Pixel Transition](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/PixelTransition) | 2D | Tap, Keys, Pointer | RAF, Reduced | firstContent, secondContent, gridSize, pixelColor |
| [Ribbons](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/Ribbons) | GPU, 2D | Tap, Pointer | RAF, Visibility | colors, shape, thickness, length |
| [Ripple Distortion](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/RippleDistortion) | GPU | Tap, Pointer | RAF, Reduced | src, brushSize, strength, swirl |
| [Scroll Expand](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/ScrollExpand) | DOM | — | RAF, Reduced | src, mediaType, poster, alt |
| [Shape Blur](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/ShapeBlur) | GPU, 2D | Pointer | RAF, Reduced, Visibility | shape, src, sides, size |
| [Splash Cursor](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/SplashCursor) | GPU | Tap, Pointer | RAF, Reduced | colors, rainbow, colorSpeed, intensity |
| [Star Border](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/StarBorder) | 2D | Tap, Pointer | RAF, Reduced, Visibility | as, color, trailColor, duration |
| [Sticker Peel](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/StickerPeel) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | imageSrc, width, rotate, finish |
| [Strands](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/Strands) | GPU | Tap, Pointer | RAF, Reduced, Visibility | colors, count, speed, amplitude |
| [Swarm Cursor](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/SwarmCursor) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | count, size, shape, color |
| [Target Cursor](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Animations/TargetCursor) | DOM | Tap, Pointer | RAF, Reduced | targetSelector, cursorColor, cursorColorOnTarget, spinDuration |

### Backgrounds (68)

| Component | Render signals | Input signals | Motion | Demo controls |
|---|---|---|---|---|
| [Acid Squares](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/AcidSquares) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | color, accentColor, secondaryColor, tileSize |
| [Aero Shards](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/AeroShards) | 2D | Tap, Pointer | RAF, Reduced, Visibility | shardColor, accentColor, backgroundColor, lightMode |
| [Antigravity](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Antigravity) | GPU | Tap, Pointer | RAF, Reduced, Visibility | colors, color, colorMode, colorSpeed |
| [Aurora](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Aurora) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colorStops, amplitude, blend, height |
| [Balatro](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Balatro) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color1, color2, color3, contrast |
| [Ballpit](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Ballpit) | GPU | Tap, Pointer | RAF, Reduced, Visibility | count, colors, material, minSize |
| [Beams](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Beams) | GPU, 2D | Pointer | RAF, Reduced, Visibility | color, beamWidth, rotation, speed |
| [Color Bends](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/ColorBends) | GPU | Pointer | RAF, Visibility | rotation, autoRotate, speed, colors |
| [CRT Warp](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/CRTWarp) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | color, backgroundColor, lightMode, mask |
| [Dark Veil](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/DarkVeil) | GPU, 2D | Pointer | RAF, Reduced, Visibility | color, speed, scale, rotation |
| [Dither](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Dither) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | waveColor, backgroundColor, ditherMode, palette |
| [Dot Field](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/DotField) | GPU | Tap, Pointer | RAF, Reduced, Visibility | dotRadius, dotSpacing, pattern, gradientFrom |
| [Dot Grid](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/DotGrid) | GPU | Tap, Pointer | RAF, Reduced, Visibility | baseColor, activeColor, shape, dotSize |
| [EvilEye](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/EvilEye) | GPU | Pointer | RAF | eyeColor, intensity, pupilSize, irisWidth |
| [Faulty Terminal](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/FaultyTerminal) | GPU | Tap, Pointer | RAF, Reduced, Visibility | tint, glyphs, scale, gridMul |
| [Ferrofluid](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Ferrofluid) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, brightness, scale, spikeHeight |
| [Floating Lines](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/FloatingLines) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | linesGradient, enabledWaves, lineCount, lineDistance |
| [Flux Lines](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/FluxLines) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, speed, scale, turbulence |
| [Galaxy](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Galaxy) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | starColors, hueShift, saturation, density |
| [Ghost Fibers](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/GhostFibers) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | glowColor, lineColor, secondaryColor, gradient |
| [Gradient ASCII](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/GradientASCII) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, shape, characters, cellSize |
| [Gradient Blinds](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/GradientBlinds) | GPU | Tap, Pointer | RAF, Reduced, Visibility | gradientColors, angle, blindCount, blindMinWidth |
| [Gradient Waves](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/GradientWaves) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | horizonColor, waveColor, crestColor, backgroundColor |
| [Grainient](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Grainient) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, type, angle, bands |
| [Grid Distortion](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/GridDistortion) | GPU | Tap, Pointer | RAF, Reduced, Visibility | imageSrc, grid, radius, strength |
| [Grid Motion](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/GridMotion) | DOM | Tap, Pointer | RAF, Reduced, Visibility | items, rows, aspectRatio, gap |
| [Grid Scan](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/GridScan) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | linesColor, scanColor, cells, lineThickness |
| [Heatwave](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Heatwave) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, backgroundColor, source, tilt |
| [Holo Mosaic](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/HoloMosaic) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | color, metalColor, spectrum, tileSize |
| [Hyperspeed](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Hyperspeed) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | tailColors, headColors, poleColors, curve |
| [Iridescence](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Iridescence) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | color, hueShift, saturation, brightness |
| [Letter Glitch](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/LetterGlitch) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | glitchColors, baseColor, characters, fontFamily |
| [Lightfall](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Lightfall) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, backgroundColor, speed, streakCount |
| [Lightning](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Lightning) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color, bolts, spread, branches |
| [Light Pillar](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/LightPillar) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | topColor, bottomColor, intensity, glowAmount |
| [Light Rays](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/LightRays) | GPU | Tap, Pointer | RAF, Reduced, Visibility | raysOrigin, raysColor, raysSpeed, lightSpread |
| [Light Tunnel](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/LightTunnel) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | cableColor, pulseColor, tunnelColor, tunnelOpacity |
| [Line Spiral](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/LineSpiral) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, colorSpread, colorSpeed, lines |
| [Line Waves](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/LineWaves) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color1, color2, color3, colorCycleSpeed |
| [Liquid Chrome](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/LiquidChrome) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color, speed, amplitude, frequencyX |
| [Liquid Ether](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/LiquidEther) | GPU | Tap, Pointer | RAF, Reduced, Visibility | colors, intensity, mouseForce, cursorSize |
| [Magic Rings](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/MagicRings) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | color, colorTwo, ringCount, motion |
| [Magnet Lines](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/MagnetLines) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | spacing, rows, columns, containerSize |
| [Micro Slats](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/MicroSlats) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | preset, color, glintColor, backgroundColor |
| [Molten Metal](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/MoltenMetal) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, coreColor, backgroundColor, lightMode |
| [Neon Glyphs](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/NeonGlyphs) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, characters, fontFamily, cellSize |
| [Orb](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Orb) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, hue, backgroundColor, size |
| [Particles](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Particles) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | particleCount, particleSpread, speed, particleColors |
| [Pattern Waves](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/PatternWaves) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | preset, pattern, wave, color |
| [Pixel Blast](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/PixelBlast) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color, accentColor, variant, pixelSize |
| [Pixel Snow](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/PixelSnow) | GPU, 2D | Pointer | RAF, Reduced, Visibility | color, variant, density, speed |
| [Plasma](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Plasma) | GPU, 2D | Pointer | RAF, Reduced, Visibility | color, speed, direction, scale |
| [Plasma Wave](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/PlasmaWave) | GPU, 2D | Pointer | RAF, Reduced, Visibility | colors, speed, speed1, speed2 |
| [Prism](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Prism) | GPU, 2D | Pointer | RAF, Reduced, Visibility | animationType, timeScale, colors, glow |
| [Prismatic Burst](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/PrismaticBurst) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, intensity, speed, animationType |
| [Radar](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Radar) | GPU, 2D | Pointer | RAF, Reduced, Visibility | color, backgroundColor, mode, speed |
| [Ripple Grid](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/RippleGrid) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | color, variant, cellSize, lineWidth |
| [Scanner](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Scanner) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color1, color2, color3, speed |
| [Shape Grid](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/ShapeGrid) | 2D | Tap, Pointer | RAF, Reduced, Visibility | shape, cellSize, lineWidth, direction |
| [Shape Waves](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/ShapeWaves) | 2D | Pointer | RAF, Reduced, Visibility | text, fontFamily, fontWeight, textSize |
| [Side Rays](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/SideRays) | GPU | Pointer | RAF, Reduced, Visibility | rayColor1, rayColor2, blend, origin |
| [Silk](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Silk) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | color, sheenColor, speed, scale |
| [Sliced Waves](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/SlicedWaves) | GPU, 2D | Pointer | RAF, Reduced, Visibility | color1, color2, color3, ribbons |
| [Soft Aurora](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/SoftAurora) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color1, color2, spectrum, speed |
| [Threads](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Threads) | GPU, 2D | Pointer | RAF, Reduced, Visibility | color, accentColor, lineCount, thickness |
| [Topography](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Topography) | GPU | Tap, Pointer | RAF, Reduced, Visibility | color, lineCount, lineWidth, majorLines |
| [Waves](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/Waves) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | lineColor, accentColor, backgroundColor, lineStyle |
| [Web Threads](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Backgrounds/WebThreads) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | colors, coreColor, backgroundColor, lightMode |

### Components (48)

| Component | Render signals | Input signals | Motion | Demo controls |
|---|---|---|---|---|
| [Accordion Gallery](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/AccordionGallery) | DOM | Tap, Keys, Pointer | Reduced | items, defaultIndex, accentColor, overlayColor |
| [Animated List](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/AnimatedList) | DOM | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, onItemSelect, renderItem, initialSelectedIndex |
| [Border Glow](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/BorderGlow) | DOM | Pointer | RAF | edgeSensitivity, glowColor, backgroundColor, borderRadius |
| [Bounce Cards](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/BounceCards) | DOM | Tap, Keys, Pointer | RAF, Reduced | images, containerWidth, containerHeight, cardSize |
| [Bubble Menu](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/BubbleMenu) | DOM | Tap, Pointer | — | logo, onMenuClick, menuAriaLabel, menuBg |
| [Card Nav](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/CardNav) | DOM | Tap, Keys, Pointer | RAF, Reduced | items, logo, logoAlt, logoHref |
| [Card Swap](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/CardSwap) | DOM | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, width, height, cardDistance |
| [Carousel](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/Carousel) | DOM | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, baseWidth, aspectRatio, peek |
| [Chroma Grid](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/ChromaGrid) | DOM | Tap, Pointer | RAF, Reduced | items, reveal, columns, minCardWidth |
| [Circular Carousel](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/CircularCarousel) | DOM | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, preset, intro, cardWidth |
| [Circular Gallery](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/CircularGallery) | GPU, 2D, SVG | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, bend, itemSize, itemAspect |
| [Counter](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/Counter) | SVG | — | RAF, Reduced, Visibility | value, locale, format, decimals |
| [Curved Input](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/CurvedInput) | SVG | Tap, Keys, Pointer | — | value, defaultValue, onChange, onSubmit |
| [Decay Card](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/DecayCard) | GPU | Pointer | RAF, Reduced, Visibility | image, width, height, intensity |
| [Depth Carousel](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/DepthCarousel) | SVG | Tap, Keys, Pointer | Reduced | items, cardWidth, cardHeight, radius |
| [Dock](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/Dock) | SVG | Tap, Keys, Pointer | RAF, Reduced | items, position, theme, baseItemSize |
| [Dome Gallery](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/DomeGallery) | DOM | Tap, Keys, Pointer | RAF | images, fit, fitBasis, minRadius |
| [Drift Wall](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/DriftWall) | DOM | Pointer | RAF, Reduced | items, columns, tileWidth, tileHeight |
| [Elastic Slider](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/ElasticSlider) | 2D | Tap, Keys, Pointer | RAF, Reduced | value, defaultValue, startingValue, maxValue |
| [Flex Carousel](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/FlexCarousel) | GPU, 2D | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, preset, intro, fit |
| [Flowing Menu](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/FlowingMenu) | DOM | Tap, Pointer | RAF, Reduced | items, speed, direction, followCursor |
| [Fluid Glass](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/FluidGlass) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | text, src, fit, background |
| [Flying Posters](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/FlyingPosters) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | items, planeWidth, planeHeight, distortion |
| [Folder](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/Folder) | GPU, 2D, SVG | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, mode, variant, layout |
| [Glass Icons](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/GlassIcons) | GPU, 2D, SVG | Tap, Pointer | RAF, Reduced, Visibility | items, size, gap, columns |
| [Glass Surface](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/GlassSurface) | GPU, 2D, SVG | — | RAF, Visibility | width, height, borderRadius, shape |
| [Gooey Nav](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/GooeyNav) | GPU | Tap, Pointer | RAF, Reduced | items, initialActiveIndex, activeIndex, onChange |
| [Holo Card](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/HoloCard) | GPU, 2D | Tap, Keys, Pointer | RAF, Reduced, Visibility | image, backImage, alt, preset |
| [Infinite Menu](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/InfiniteMenu) | GPU, 2D, SVG | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, count, tileSize, roundness |
| [Infinite Spiral](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/InfiniteSpiral) | DOM | Tap, Pointer | RAF, Reduced, Visibility | items, speed, direction, animationMode |
| [Lanyard](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/Lanyard) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | frontImage, backImage, imageFit, cardColor |
| [Line Sidebar](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/LineSidebar) | DOM | Tap, Pointer | RAF | items, accentColor, textColor, markerColor |
| [Magic Bento](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/MagicBento) | 2D, SVG | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, columns, rowHeight, gap |
| [Masonry](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/Masonry) | DOM | Tap, Keys, Pointer | RAF, Reduced, Visibility | items, columns, columnWidth, gap |
| [Model Viewer](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/ModelViewer) | GPU | Tap, Pointer | Reduced, Visibility | url, width, height, environment |
| [Morph Slider](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/MorphSlider) | GPU, SVG | Tap, Keys, Pointer | RAF, Reduced | items, startIndex, transition, duration |
| [Option Wheel](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/OptionWheel) | DOM | Tap, Keys, Pointer | RAF | items, defaultSelected, onChange, textColor |
| [Pill Nav](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/PillNav) | DOM | Tap, Keys, Pointer | RAF, Reduced | items, logo, logoAlt, logoHref |
| [Pixel Card](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/PixelCard) | 2D | Tap, Keys, Pointer | RAF, Reduced, Visibility | variant, colors, glowColor, gap |
| [Profile Card](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/ProfileCard) | SVG | Tap, Pointer | RAF, Reduced | avatarUrl, iconUrl, miniAvatarUrl, name |
| [Reflective Card](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/ReflectiveCard) | GPU | Tap, Pointer | RAF, Reduced, Visibility | name, role, badge, status |
| [Scroll Stack](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/ScrollStack) | DOM | Tap, Pointer | RAF, Reduced | itemDistance, itemStackDistance, stackPosition, itemScale |
| [Specular Button](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/SpecularButton) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | size, radius, tint, tintOpacity |
| [Spotlight Card](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/SpotlightCard) | DOM | Tap, Pointer | RAF, Reduced, Visibility | spotlightColor, intensity, spotlightSize, softness |
| [Stack](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/Stack) | DOM | Tap, Keys, Pointer | RAF, Reduced | cards, layout, visible, spread |
| [Staggered Menu](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/StaggeredMenu) | DOM | Tap, Pointer | — | position, colors, items, socialItems |
| [Stepper](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/Stepper) | DOM | Tap, Pointer | Reduced | step, initialStep, onStepChange, onFinalStepCompleted |
| [Tilted Card](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Components/TiltedCard) | DOM | Tap, Keys, Pointer | RAF, Reduced, Visibility | imageSrc, altText, captionText, showTooltip |

### Micro (51)

| Component | Render signals | Input signals | Motion | Demo controls |
|---|---|---|---|---|
| [Activity Ribbon](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/ActivityRibbon) | SVG | Tap, Keys, Pointer | RAF, Reduced | data, label, unit, index |
| [Agent Gate](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/AgentGate) | DOM | Tap, Keys, Pointer | Reduced | title, description, defaultScope, folderColor |
| [Agent Relay](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/AgentRelay) | SVG | Tap, Keys, Pointer | Reduced | agents, value, defaultValue, onChange |
| [Bell Toggle](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/BellToggle) | SVG | Tap, Keys, Pointer | Reduced | offLabel, onLabel, icon, label |
| [Branched Menu](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/BranchedMenu) | SVG | Tap, Pointer | Reduced | items, defaultOpen, defaultActive, onSelect |
| [Call Chip](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/CallChip) | DOM | Tap, Pointer | Reduced | icon, name, argument, status |
| [Chapter Rail](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/ChapterRail) | DOM | Tap, Keys, Pointer | Reduced | accentColor, surfaceColor, inkColor, height |
| [Code Slots](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/CodeSlots) | DOM | Keys, Pointer | Reduced | length, value, defaultValue, onChange |
| [Comet Dial](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/CometDial) | SVG | Tap, Keys, Pointer | RAF, Reduced | value, defaultValue, min, max |
| [Context Meter](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/ContextMeter) | SVG | Tap, Keys, Pointer | Reduced | title, limit, segments, defaultOpen |
| [Dodge Field](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/DodgeField) | DOM | Tap, Pointer | RAF, Reduced | taunts, notice, inkColor, contrastColor |
| [Flip Card](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/FlipCard) | DOM | Tap, Keys, Pointer | Reduced | front, back, flipped, defaultFlipped |
| [FlyingButton](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/FlyingButton) | GPU, 2D, SVG | Tap, Pointer | RAF, Reduced | onClick, theme, size, radius |
| [Focus Lens](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/FocusLens) | GPU, SVG | Tap, Keys, Pointer | RAF, Reduced | src, alt, zoom, diameter |
| [Folder Float](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/FolderFloat) | DOM | Tap, Keys, Pointer | RAF, Reduced | items, label, sublabel, trigger |
| [Fold Send](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/FoldSend) | SVG | Tap | Reduced | onSend, onSuccess, onError, label |
| [Fuse Button](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/FuseButton) | SVG | Tap, Keys, Pointer | Reduced, Visibility | label, undoLabel, doneLabel, icon |
| [Ghost Complete](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/GhostComplete) | DOM | Tap, Keys, Pointer | Reduced | value, defaultValue, onChange, onAccept |
| [Glide Select](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/GlideSelect) | DOM | Tap, Keys, Pointer | Reduced | options, value, defaultValue, onChange |
| [Hold Button](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/HoldButton) | DOM | Tap, Keys, Pointer | RAF, Reduced, Visibility | doneLabel, icon, doneIcon, backgroundColor |
| [Jelly Radio](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/JellyRadio) | DOM | Tap, Keys, Pointer | Reduced | items, value, defaultValue, onChange |
| [Key Reveal](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/KeyReveal) | DOM | Tap, Keys, Pointer | Reduced, Visibility | value, label, onCopy, onCopyError |
| [Lattice Loader](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/LatticeLoader) | DOM | — | Reduced | label, doneLabel, errorLabel, status |
| [Mention Deck](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/MentionDeck) | DOM | Tap, Keys, Pointer | Reduced | items, value, defaultValue, onChange |
| [Paper Crumple](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/PaperCrumple) | GPU | Tap, Keys, Pointer | RAF, Reduced, Visibility | src, alt, backSrc, width |
| [Peek Rating](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/PeekRating) | DOM | Tap, Keys, Pointer | Reduced, Visibility | value, defaultValue, onChange, onPreview |
| [Pin Cluster](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/PinCluster) | SVG | Tap, Keys, Pointer | Reduced | surfaceColor, inkColor, radius, pinSize |
| [Prompt Bar](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/PromptBar) | GPU, SVG | Tap, Keys, Pointer | RAF, Reduced, Visibility | placeholder, sources, commands, models |
| [Pulse Heart](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/PulseHeart) | SVG | Tap, Keys, Pointer | RAF, Reduced | liked, defaultLiked, count, onChange |
| [Refine Frame](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/RefineFrame) | GPU | Tap, Pointer | RAF, Reduced, Visibility | status, aspectRatio, width, radius |
| [Rewrite Diff](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/RewriteDiff) | DOM | Tap, Keys, Pointer | Reduced | original, suggestion, title, addedColor |
| [Rubber Segment](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/RubberSegment) | DOM | Tap, Keys, Pointer | Reduced | items, value, defaultValue, onChange |
| [Scrub Field](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/ScrubField) | SVG | Tap, Keys, Pointer | Reduced | label, suffix, value, defaultValue |
| [Shredder](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/Shredder) | 2D, SVG | Tap, Keys, Pointer | RAF, Reduced | items, renderItem, onShred, onReorder |
| [Signal Orb](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/SignalOrb) | GPU | Tap, Pointer | RAF, Reduced, Visibility | state, level, color, highlight |
| [Slide Commit](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/SlideCommit) | SVG | Tap, Keys, Pointer | Reduced | label, doneLabel, errorLabel, onConfirm |
| [Sling Button](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/SlingButton) | SVG | Tap, Keys, Pointer | RAF, Reduced | onSend, padColor, iconColor, accentColor |
| [Slosh Gauge](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/SloshGauge) | GPU, SVG | Tap, Keys, Pointer | RAF, Reduced, Visibility | value, defaultValue, onChange, interactive |
| [Source Stack](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/SourceStack) | SVG | Tap, Keys, Pointer | RAF, Reduced | label, defaultOpen, defaultIndex, iconSize |
| [Spring Check](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/SpringCheck) | SVG | Tap, Pointer | Reduced | label, checked, defaultChecked, onChange |
| [Squish Switch](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/SquishSwitch) | DOM | Tap, Keys, Pointer | Reduced | checked, defaultChecked, onChange, label |
| [Status Mark](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/StatusMark) | SVG | — | Reduced | status, progress, label, color |
| [Swipe Row](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/SwipeRow) | DOM | Tap, Keys, Pointer | RAF, Reduced | actions, actionColor, drawerColor, rowColor |
| [Swipe Toast](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/SwipeToast) | DOM | Tap, Keys, Pointer | RAF, Reduced, Visibility | title, description, icon, actionLabel |
| [Tear Ticket](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/TearTicket) | SVG | Tap, Keys, Pointer | RAF, Reduced | stub, image, imageAlt, scrim |
| [Thought Line](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/ThoughtLine) | DOM | Tap | Reduced | label, doneLabel, renderLabel, glyph |
| [Time Wheel](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/TimeWheel) | DOM | Tap, Keys, Pointer | Reduced | format, minuteStep, visibleRows, rowHeight |
| [Trim Range](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/TrimRange) | SVG | Tap, Keys, Pointer | RAF, Reduced | accentColor, mutedColor, inkColor, surfaceColor |
| [Voice Pill](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/VoicePill) | 2D | Tap, Keys, Pointer | RAF, Reduced, Visibility | accentColor, iconColor, background, size |
| [Wake Slider](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/WakeSlider) | DOM | Tap, Keys, Pointer | Reduced | value, defaultValue, onChange, min |
| [Warm Tooltip](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/Micro/WarmTooltip) | DOM | Tap, Keys, Pointer | RAF, Reduced, Visibility | content, shortcut, side, delay |

### TextAnimations (33)

| Component | Render signals | Input signals | Motion | Demo controls |
|---|---|---|---|---|
| [ASCII Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/ASCIIText) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | text, asciiFontSize, charset, colors |
| [Blur Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/BlurText) | DOM | Tap, Pointer | Visibility | text, effect, animateBy, direction |
| [Circular Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/CircularText) | DOM | Tap, Pointer | RAF, Reduced, Visibility | text, spinDuration, onHover, direction |
| [Count Up](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/CountUp) | SVG | Pointer | Reduced | to, from, mode, easing |
| [Curved Loop](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/CurvedLoop) | SVG | Tap, Pointer | RAF, Reduced, Visibility | marqueeText, shape, color, separator |
| [Decrypted Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/DecryptedText) | 2D | Tap, Pointer | Reduced, Visibility | text, effect, scrambleColor, speed |
| [Depth Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/DepthText) | DOM | Tap, Pointer | RAF, Reduced, Visibility | text, layers, depth, faceColor |
| [Echo Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/EchoText) | DOM | Pointer | RAF, Reduced, Visibility | text, echoes, lag, offset |
| [Falling Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/FallingText) | DOM | Tap, Pointer | RAF, Reduced, Visibility | text, highlightWords, highlightClass, trigger |
| [Fold Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/FoldText) | DOM | Pointer | Reduced | text, foldStyle, splitBy, hinge |
| [Fuzzy Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/FuzzyText) | 2D | Tap, Pointer | RAF, Reduced, Visibility | fontSize, fontWeight, fontFamily, color |
| [Glitch Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/GlitchText) | DOM | Tap | RAF, Reduced, Visibility | mode, trigger, speed, intensity |
| [Gradient Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/GradientText) | DOM | Pointer | RAF, Reduced, Visibility | colors, animationSpeed, variant, angle |
| [Masked Heading](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/MaskedHeading) | SVG | Pointer | RAF, Reduced, Visibility | text, tag, mediaType, src |
| [Particle Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/ParticleText) | 2D | Tap, Pointer | RAF, Reduced, Visibility | text, color, highlightColor, intro |
| [Rotating Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/RotatingText) | DOM | Pointer | Reduced | texts, effect, direction, highlight |
| [Scrambled Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/ScrambledText) | DOM | Tap, Pointer | RAF, Reduced, Visibility | effect, radius, strength, trail |
| [Scroll Float](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/ScrollFloat) | DOM | — | Reduced | scrollContainerRef, effect, splitBy, direction |
| [Scroll Reveal](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/ScrollReveal) | DOM | — | Reduced | scrollContainerRef, highlightColor, mode, splitBy |
| [Scroll Velocity](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/ScrollVelocity) | DOM | Tap, Pointer | Reduced | scrollContainerRef, texts, velocity, color |
| [Shiny Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/ShinyText) | 2D | Pointer | RAF, Reduced, Visibility | text, color, shineColor, speed |
| [Shuffle](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/Shuffle) | 2D, SVG | Pointer | RAF, Reduced | text, effect, shuffleDirection, duration |
| [Split Flap Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/SplitFlapText) | DOM | — | RAF, Reduced | words, text, flipDuration, stagger |
| [Split Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/SplitText) | DOM | Tap, Pointer | RAF, Reduced | tag, text, effect, trigger |
| [Stroke Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/StrokeText) | SVG | — | Reduced | text, strokeColor, fillColor, strokeWidth |
| [Tech Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/TechText) | 2D | Tap, Pointer | RAF, Reduced, Visibility | text, fontFamily, fontWeight, fontSize |
| [Text Cursor](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/TextCursor) | DOM | Tap, Pointer | RAF, Reduced | text, mode, spacing, maxPoints |
| [Text Loop](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/TextLoop) | SVG | Tap, Pointer | Reduced, Visibility | text, shape, path, speed |
| [Text Pressure](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/TextPressure) | DOM | Tap, Pointer | RAF, Reduced, Visibility | text, fontFamily, fontUrl, textColor |
| [Text Type](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/TextType) | DOM | — | Reduced, Visibility | text, as, prefix, prefixColor |
| [True Focus](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/TrueFocus) | DOM | Pointer | Reduced | sentence, separator, focusStyle, borderColor |
| [Variable Proximity](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/VariableProximity) | DOM | Tap, Pointer | RAF, Reduced, Visibility | label, fromFontVariationSettings, toFontVariationSettings, containerRef |
| [Warp Text](https://github.com/DavidHDev/react-bits/tree/004aaf75e1490ef0dae42e8d104fb9aa82a9b884/src/content/TextAnimations/WarpText) | GPU, 2D | Tap, Pointer | RAF, Reduced, Visibility | text, color, warpStrength, warpScale |

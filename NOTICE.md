# Notice

WaveAnimation is an unofficial Kotlin / Jetpack Compose port of selected parts of [Wave](https://github.com/jtrivedi/Wave).

Original project:

- Name: Wave
- Repository: https://github.com/jtrivedi/Wave
- Author: Janum Trivedi
- License: MIT License

Port:

- Name: WaveAnimation
- Package: `com.upuaut.waveanimation`
- Port author: upuaut
- License: MIT License

This repository preserves the original copyright notice required by the MIT License. The port is not affiliated with, maintained by, or endorsed by Janum Trivedi unless explicitly stated by the original author.

The original README also acknowledges Ben Oztalay for helping architect Wave's underlying physics. This port keeps that attribution here because the spring model and related physics ideas are derived from Wave.

## What Was Adapted

- Spring parameter model and default spring values.
- Spring force / damping force update equation.
- Settling duration calculation.
- Velocity-preserving retargeting behavior.
- Utility math functions such as `rubberband`, `project`, `mapRange`, and `clip`.

## What Was Rewritten For Android

- Kotlin / Jetpack Compose API surface.
- `WaveAnimatable` state model.
- `WaveVectorConverter<T>` vectorization layer.
- Compose frame-clock integration with `withFrameNanos`.
- Gradle Android library packaging and documentation.

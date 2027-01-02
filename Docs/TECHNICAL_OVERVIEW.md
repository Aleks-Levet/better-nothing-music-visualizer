# How BNMV works (technical overview)

BNMV captures audio from the source you select, analyzes its frequency content, and uses that analysis to drive Glyph, haptic, flashlight, or on-screen visualizations.

## Audio analysis and Glyph output

- **Deterministic analysis:** With the same audio and settings, the same frequency ranges produce the same analysis results.
- A high-quality audio stream is captured through the selected source.
- **FFT (Fast Fourier Transform)** analyzes frequencies in a **20 ms window** for each **16.666 ms frame** (60 FPS).
- **Frequency ranges** for each Glyph zone are defined in [`zones.config`](../zones.config) and can be customized.
- Each Glyph zone's **brightness** is based on the peak magnitude found in its assigned frequency range, representing the level of that frequency band.
- **Downward-only smoothing** makes the animation smoother while preserving responsiveness.

## Haptics and flashlight output

- In amplitude mode, bass-frequency amplitude determines flashlight brightness or vibration intensity.
- In beat-detection mode, changes in bass amplitude are used to detect beats, which trigger a preprocessed pattern on the haptic motor or flashlight.

# ascii-engine

A small ray tracer that renders 3D scenes as ASCII text, for a terminal or a monospaced desktop window.
Pure Java 17, no dependencies.

## What is here

All classes are in `src/main/java/aop/render`.

| Area | Classes |
| --- | --- |
| Math and rays | `Vec3`, `Ray`, `Hit`, `Noise` |
| Geometry | `Shape`, `Sphere`, `Ring`, `Capsule`, `Group` |
| Materials | `Material`, `Surface`, `Pattern` |
| Scene and camera | `Scene`, `Particle`, `Camera`, `View` |
| Output | `AsciiRenderer`, `Frame`, `Effects`, `Terminal`, `Keys` |

## Build

    ./build.sh        (Windows: build.bat)

Compiles the sources and writes `dist/ascii-engine.jar`, a library with no main class. Needs JDK 17 or newer.

## Using it

Put `dist/ascii-engine.jar` on your classpath, build a `Scene` from shapes, materials and particles, point a
`Camera` at it, and render it with `AsciiRenderer` into a `Frame` of characters and colours.

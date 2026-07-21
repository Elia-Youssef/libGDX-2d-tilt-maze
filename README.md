# Tilt Maze

Tilt Maze is an Android game built with libGDX and Box2D. Guide a ball from the upper-left start to
the lower-right goal by tilting the device while navigating a solvable labyrinth of walls and holes.

## Features

- Live accelerometer-driven Box2D gravity
- Seven interior wall segments arranged as a zigzag labyrinth
- Four holes with swept collision checks to prevent tunneling
- Visible tilt telemetry in the fixed HUD
- Fall, reset, win, and replay states
- Headless JUnit tests for physics rules, hazards, goal detection, and maze reachability
- Android builds for ARM and x86 device architectures

## Controls

| Input | Action |
| --- | --- |
| Tap on the title screen | Start the maze |
| Tilt the device | Roll the ball |
| Tap during active play | Reset the ball to the start |
| Tap after winning | Start a new run |

Falling into a hole displays `FELL IN` before automatically restoring the ball. The yellow circle is
the goal.

## Requirements

- JDK 21
- Android SDK with API 36 installed
- Android device or emulator with accelerometer support
- Internet access on the first build so Gradle can download libGDX 1.14.1 and Android dependencies

The application targets Android API 36 and supports devices back to API 21.

## Build and test

On Windows:

```powershell
.\gradlew.bat clean :core:test :android:assembleDebug
```

On macOS or Linux:

```bash
./gradlew clean :core:test :android:assembleDebug
```

The debug APK is produced beneath `android/build/outputs/apk/debug/`. Install it with Android Studio
or `adb install` and run it on a device that exposes an accelerometer.

## Project structure

```text
core/       Box2D simulation, screens, rendering, and headless tests
android/    Android launcher, manifest, native libraries, and APK configuration
```

`MazeWorld` owns the physics world and all maze-state rules. `SandboxScreen` reads the device sensors,
advances the simulation, and renders the maze and HUD.

## Assets

Tilt Maze is asset-free. Walls, holes, the ball, the goal, and the interface are generated with
libGDX primitives and built-in text rendering.

## Platform scope

This project is intentionally Android-only because accelerometer input is its central mechanic. It
does not include a desktop launcher or simulated desktop controls.

## License

This project is available under the [MIT License](LICENSE).

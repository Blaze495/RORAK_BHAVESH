## RORAK – Vehicle-to-Vehicle Offline Safety

**Package:** `com.yourname.rorak`  
**Min SDK:** 26  
**Target SDK:** 35  
**Language:** Kotlin

### Build steps

1. Open this folder in Android Studio.
2. Let Gradle sync. Ensure you have:
   - Android SDK 35 installed.
   - Google Maven repository enabled (already in `build.gradle`).
3. Connect an Android device (or two devices) with Wi‑Fi and location enabled.
4. Build and run the `app` module.

Android Studio may ask to use a local Gradle distribution if wrapper files are missing; accept the default.

### Permissions

The app requests these runtime permissions:

- `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` (for Wi‑Fi Direct discovery and fused location).
- `NEARBY_WIFI_DEVICES` (Android 13+).
- Wi‑Fi state change (`ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`).
- `WAKE_LOCK`, `FOREGROUND_SERVICE`, `VIBRATE`.

Grant them when prompted from the permissions screen. On some devices you must also:

- Allow "Location" access in system settings.
- (Recommended) Allow "Ignore battery optimizations" for RORAK to keep the foreground service more stable while driving.

### Architecture

- `ui` – Activities and view model:
  - `SplashActivity`, `PermissionsActivity`, `MainActivity`, `NearbyActivity`, `SettingsActivity`, `RorakViewModel`.
- `services` – `RorakService` foreground service:
  - Starts Wi‑Fi Direct discovery and socket layer.
  - Collects location + IMU, builds compact JSON packets every ~300 ms.
  - Maintains Nearby Vehicles table (prunes entries older than 2 s).
  - Runs `SafetyEngine` and pushes results to a shared repository.
- `wifi` – `WifiDirectManager`, `SocketManager`:
  - Wi‑Fi Direct peer discovery and connection callbacks.
  - TCP-based client/server for packets and heartbeats.
- `sensors` – `LocationProvider`, `IMUProvider`:
  - Fused location (~100–200 ms if device allows).
  - Accelerometer and gyroscope magnitudes.
- `models` – `VehicleEntry`, `SafetyState`, `PacketBuilder`, `PacketParser`.
- `utils` – `SafetyEngine`, `NearbyVehiclesRepository`, `NotificationUtils`, `PermissionUtils`, `Constants`, `DebugConfig`.

### JSON packet format

Packets follow the compact format:

```json
{"i":"C21","lt":19.1234,"ln":72.9876,"s":45,"h":120,"a":4,"t":1712345678}
```

Optionals: `acc` (accelerometer magnitude), `gyro` (gyroscope magnitude).  
`PacketBuilder` and `PacketParser` handle this.

### Testing with 2+ devices

1. Install and run RORAK on **Device A** and **Device B**.
2. On each device:
   - Ensure Wi‑Fi is enabled.
   - Ensure Location is enabled.
   - Grant all requested permissions.
3. Start the app; it will:
   - Show the splash screen.
   - Go to the permissions screen (first run).
   - Then show the main dashboard.
4. The foreground service starts automatically from `MainActivity`:
   - It begins Wi‑Fi Direct peer discovery and attempts automatic connection.
   - One device becomes group owner (server), the other connects as client.
5. When connection is established:
   - Both devices periodically broadcast their compact JSON packets.
   - `NearbyActivity` should show entries for the other device.
   - The safety circle changes color based on distance and TTC (GREEN/YELLOW/RED).

### Debugging tips

- Enable "Verbose logging & raw JSON" in `SettingsActivity`:
  - Raw TX/RX JSON, Wi‑Fi and socket messages appear at the bottom of `MainActivity`.
- Use `adb logcat` filtered by `RORAK` (if you add custom logs).
- Some devices aggressively kill background services:
  - Ensure the app is running as a foreground service (notification visible).
  - Consider whitelisting from battery optimization in system settings.
- Wi‑Fi Direct behavior varies by OEM:
  - You may see OS dialogs asking to confirm group formation.
  - Discovery may be throttled while screen is off; the partial wakelock helps keep CPU active but does not prevent radios from sleeping.

### Notes and limitations

- This implementation focuses on a **compact, runnable prototype**:
  - Wi‑Fi Direct auto-connection uses a simple "first peer" strategy.
  - Socket layer uses a single TCP port for all peers in the group.
- For production, you should:
  - Harden reconnection and backoff strategies.
  - Add explicit heartbeats and timeouts at the protocol level.
  - Add proper error logging and optional export of `.bin` and `.json` logs.
  - Tune safety thresholds in `SafetyEngine` for real driving scenarios.



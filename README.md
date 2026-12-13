# TJ Offline Maps v1.0

Experimental native Android offline vector map viewer. Mapsforge 0.25.0 and local OpenStreetMap .map files. No internet permission or root required. GNSS filtering reduces weak-fix jumps, detects stationary motion, monitors satellites and displays stale/estimated positions and uncertainty.

## Installation
Open Actions → Android APK → successful run → TJ-Offline-Maps-v1 artifact. Extract the APK and install. Download Pakistan's Mapsforge v5 map from https://ftp-stud.hs-esslingen.de/Mirrors/download.mapsforge.org/maps/v5/asia/ (choose pakistan.map). Import the file from Downloads. Map data © OpenStreetMap contributors (ODbL), https://www.openstreetmap.org/copyright. Mapsforge LGPL, https://github.com/mapsforge/mapsforge.

## Tracking
Grant precise location. The map can be browsed without any signal. A fix is required before positioning; the default map center is not a location fix. Optional experimental walking estimate uses step length and compass for at most 60 seconds after a fix; off by default. A stable dot does not prove accuracy. Position uncertainty is heuristic. No exact positioning without a reference; no offline routing, road snapping, address search or Wi-Fi fingerprinting in V1. Foreground only.

## Build
JDK 17, Gradle 8.9, Android SDK 35. Run gradle assembleDebug. Pure Java position filter tests run before APK build.


[Open APK builds](https://github.com/Tammarjan/TJ-Offline-Maps/actions/workflows/android.yml)

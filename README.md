## ShelfScannerApp

### Overview

ShelfScannerApp is a simple Android prototype that demonstrates **on-camera AR product detection** on retail shelves.  
It uses **CameraX**, **ML Kit object detection**, and **Jetpack Compose** to draw bounding boxes and tick marks on top of the live camera preview.

### Features

- **Home screen** with a single **“Start Shelf Scan”** action.
- **Live camera scanning** using CameraX `Preview` + `ImageAnalysis`.
- **Initial detection**: when a shelf section is in view, all detected products are highlighted with a tick.
- **Continuous scanning**: as you pan across the shelf, new products are detected and marked.
- **Non-duplication logic**: previously seen products are remembered (via ML Kit tracking IDs + a simple visual fingerprint) so revisiting the same shelf section does not re-count or re-mark them as new.

### How to run

1. Open the project in **Android Studio (Giraffe or newer)**.
2. Make sure the project syncs Gradle successfully.
3. Connect an Android device with a camera (USB debugging enabled).
4. Click **Run ▶ app**.
5. On the home screen, tap **“Start Shelf Scan”** and grant **Camera** permission when prompted.

### Notes & limitations

- Detection currently uses ML Kit’s **generic object detector**, not a SKU-specific product model, so it is intended for **demo/assignment** purposes only.
- For production-quality product recognition, plug in a **custom TFLite detector** trained on your shelf/product images; the existing CameraX + overlay + dedup pipeline can be reused.


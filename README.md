# AntiqAI

Android app that identifies antiques, vintage and art objects and estimates their price.

1. Take or pick 3 to 6 photos of one item
2. Enter height, width, depth, weight, material, marks and notes
3. The app sends everything to Claude, which identifies the item, checks that size, weight and material fit together, searches the web for comparable sales, and returns an estimated price range with comparables, red flags and next steps
4. Every appraisal is saved on the phone and can be shared as text

## Get the APK (no Android Studio needed)

1. Create a new empty repository on github.com (private is fine)
2. Upload everything in this folder, including the hidden `.github` folder (drag the whole folder contents into "Upload files", or use git push)
3. Open the repository, tab **Actions**, and wait for "Build APK" to turn green (about 5 minutes)
4. Download `AntiqAI.apk` from the **Releases** section on the right side of the repository page (or from the Artifacts at the bottom of the finished workflow run)
5. Open the APK on your phone and allow "Install unknown apps" when asked

To rebuild, push any change or press "Run workflow" in the Actions tab.

## First start

Open Settings in the app and paste your Anthropic API key (console.anthropic.com, API keys). The key stays on the phone. Each appraisal is billed to that API account. The default model is `claude-sonnet-5-5` and can be changed in Settings. Web search must be enabled for your API organization; if it is not, the app falls back to an estimate without live search and says so.

## Build in Android Studio instead

Open this folder in Android Studio (Ladybug or newer, JDK 17) and press Run, or run `./gradlew assembleDebug`. The APK is in `app/build/outputs/apk/debug/`.

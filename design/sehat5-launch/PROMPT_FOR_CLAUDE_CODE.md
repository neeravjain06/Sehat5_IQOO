Read design/sehat5-launch/LAUNCH_SCREEN.md and open design/sehat5-launch/launch_reference.html to see the animation.

Build a Compose `LaunchScreen` that reproduces it exactly:
- Draw the scene with a Compose `Canvas` using the exact paths, coordinates and colours in the spec (scale the 200×260 design box uniformly to the screen width). Add the colours to SehatColors (light + dark) rather than hard-coding them.
- Animate with `Animatable`/`animateFloatAsState` using the exact start/end milliseconds and ease-out from the timeline table. Play once and hold the final frame.
- Wordmark and tagline as Text (Domine / Nunito Sans) below the scene, fading and sliding up as specified.
- Wire it: after the Android 12 SplashScreen, show LaunchScreen, then route to onboarding (not onboarded) or Home at ~2.8 s, or immediately on tap. Respect reduced motion (show the final frame for 800 ms).
- Add light and dark @Previews. Don't change any other screen.
When done, record a screen video on the device and compare it frame-by-frame with the reference; fix any timing or shape difference.

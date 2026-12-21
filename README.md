# Pencere

**Your friends' moments, on your home screen.**

Pencere is a simple photo-sharing app for close friends. Instead of crowded feeds and public likes, it shows only the moments of the people you love, right on your home screen. Snap a moment, choose who gets it, and it appears in your friend's home screen widget without them opening the app.

![Pencere cover](design/01-pencere-cover.png)

## Try the demo

An interactive web demo lives in [`docs/`](docs/index.html). Once GitHub Pages is turned on for this repository, it is available at:

**https://esmausta.github.io/esma/**

Open it on your phone to take a photo with your own camera. In the demo, friends and their replies are simulated, and photos never leave your device.

## Features

- Home screen widgets: single moment, friend strip and streak counter
- Private reactions and replies
- Daily sharing streaks and badges
- A memory calendar that fills each day with a photo
- Up to 20 close friends, added by username
- Privacy-first settings

## Design

| | |
|---|---|
| ![The idea](design/02-the-idea.png) | ![The flow](design/03-the-flow.png) |
| ![Widgets](design/04-widgets.png) | ![Together](design/05-together.png) |
| ![Habits](design/06-habits.png) | ![Design system](design/07-design-system.png) |

All 12 screens: [`design/08-all-screens.png`](design/08-all-screens.png)

- Font: Plus Jakarta Sans
- Colors: Coral `#FF6B4A`, Night `#121015`, Surface `#1D1A22`, Cream `#F5F1EC`

## Repository layout

| Folder | Contents |
|---|---|
| `docs/` | Interactive web demo (single HTML page), served by GitHub Pages |
| `design/` | Presentation images (2800 px wide, Behance-ready) |
| `android/` | Early Android prototype: Kotlin, Jetpack Compose, home screen widget, Firebase Auth and Firestore |

## Android prototype

The Android app in `android/` is an early prototype. Its interface is in Turkish and simpler than the design above. It has not been built or tested yet.

To build it:

1. Create a Firebase project, add an Android app with the package name `com.pencere.app`, and download `google-services.json` into `android/app/`.
2. In Firebase, enable **Authentication → Email/Password** and create a **Firestore** database. Paste [`android/firestore.rules`](android/firestore.rules) into the Firestore **Rules** tab.
3. Run the **Build Android APK** workflow from the **Actions** tab. The APK appears as a downloadable artifact of the run.

Release builds are signed with a temporary debug key, which is fine for testing with friends but not for the Play Store.

## Status

Concept and portfolio project, 2026. Design: [YOUR NAME]

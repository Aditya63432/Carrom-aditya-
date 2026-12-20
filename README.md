# Carrom Legends

An offline carrom game for Android (Kotlin, Jetpack Compose). Built in phases; this is **Phase 1**.

## Phase 1 (this build)
- Carrom board with 4 pockets, baselines and centre circle, queen, 9 white and 9 black coins, striker.
- Own physics engine (`physics/`), plain Kotlin so it is covered by automated tests. All tuning values live in `PhysicsConfig`.
- Slide the striker along your baseline with the slider, then drag back anywhere and release to shoot. A dashed guide shows the first contact and a coloured bar shows power.
- Local two-player match with turn switching, basic scoring, striker foul, and a winner screen.

## Not built yet
Full queen-cover and foul rules, AI opponent, save system, coin economy, daily rewards, XP, 20 strikers, 10 boards, tournaments, missions, shop, audio. Online play is planned and not implemented.

## Build
GitHub Actions runs the unit tests, then builds the APK and publishes it as a Release (`CarromLegends.apk`).
The earlier Java prototype is kept in the git history.

# Carrom Legends

An offline carrom game for Android (Kotlin, Jetpack Compose). Built in phases. All art is original and drawn in code.

## Version 0.2 (current)
- Main menu: **Carrom** (two players), **Freestyle** (every coin scores: black 10, white 20, queen 50, first to 155) and **Practice**.
- Purple and gold look, wood-grain board, gold trim, ring-and-arrow board markings.
- Aiming: slide the striker along the pill at the bottom, then drag back anywhere and release. Shows a power arrow, a dotted path to the first contact (with one wall bounce), and where the hit coin and striker will go.
- Own physics engine (`physics/`), plain Kotlin and covered by automated tests. All tuning values live in `PhysicsConfig`; scoring values live in `GameRules`.
- Pause menu (back button), result screen, restart.

## Not built yet
Full queen-cover and foul rules, computer opponent, player profile and save system, coins and rewards, XP and levels, strikers and boards to unlock, tournaments, missions, shop, sound and vibration. Online play is planned and not implemented. The menu marks these as "soon".

## Build
GitHub Actions runs the unit tests, then builds the APK and publishes it as a Release (`CarromLegends.apk`).
The earlier Java prototype is kept in the git history.


## Documentation
- `Documentation/RELEASE.md` - signing, AAB and Play Store checklist
- `Documentation/PRIVACY_POLICY.md` - draft privacy policy
- `Documentation/BUGS_AND_TESTING.md` - what is tested and what still needs a phone

## Main packages
`physics/` engine, `game/` rules, `ai/` computer player, `save/` storage, `economy/` coins, rewards, levels, missions, `catalog/` strikers and boards, `tournament/` local cups, `audio/` generated sound, `services/` offline stand-ins for future online features, `ui/` screens.

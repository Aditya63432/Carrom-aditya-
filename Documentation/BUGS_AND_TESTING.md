# Bugs and testing (Phase 1)

Automated tests run on every push (`gradle :app:testDebugUnitTest`).

| Area | Test | Status |
|---|---|---|
| Layout | 9 white, 9 black, 1 queen, no overlap at start | see CI |
| Rest | Untouched board does not move | see CI |
| Friction | Sliding coin never speeds up and stops | see CI |
| Walls | Coin bounces back and stays inside | see CI |
| Collision | Momentum conserved, striker heavier than coin | see CI |
| Pockets | Coin aimed at a corner is pocketed | see CI |
| Stability | 60 random strong shots: no leaving the board, no teleport, settle within 30 s, no leftover overlap | see CI |
| Determinism | Same shot gives the same result | see CI |
| Aim guide | Finds first coin or wall | see CI |
| Rules | Turn passes after a miss, rejects weak/NaN/duplicate input, restart, blocked striker, 100 random shots keep state valid | see CI |

## Known limitations
- Never run on a real phone yet. The "feel" of friction, bounce and drag power is untuned.
- Phase 1 rules are simplified (no queen cover, simple foul).
- Match state is not saved if Android kills the app.
- No sound, haptics or AI yet.

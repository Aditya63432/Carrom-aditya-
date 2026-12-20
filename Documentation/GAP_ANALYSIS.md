# Gap analysis against a commercial carrom game

Reference: the public App Store listing of Carrom Pool (Miniclip). Source of the feature list below: that listing only
(https://apps.apple.com/us/app/carrom-pool-disc-game/id1420551478). I did not inspect the app's code, art, sounds or internal systems,
and nothing from it is copied. This is a feature-category comparison, not a clone plan.

| Area | Reference (from listing) | Carrom Legends 0.7.0 | Gap / next step |
|---|---|---|---|
| Game modes | Carrom, Freestyle, Disc Pool | Carrom (full rules), Freestyle, Practice, local cups | **Disc Pool mode not built.** Needs its own rules (pool-style disc game) |
| Multiplayer | Online 1v1, friends, top players | Local two players, computer opponents | **Needs a server.** Interfaces in `services/` are offline stand-ins |
| Offline | Supported | Full | none |
| Physics and controls | Smooth, realistic | Own engine: fixed step, friction, restitution, multi-coin collisions, pockets; the aim guide now plays a copy of the real engine forward | Feel needs playtesting on a phone; tuning values are in `PhysicsConfig` |
| Strikers | Unlockable and upgradable | 20 strikers, rarity, stats, unlock by level and coins | **Striker upgrades not built** (`strikerLevels` already exists in the save) |
| Pucks (coins) | Unlockable | 8 coin sets (coins or gems), equip, preview | Art is code-drawn; more sets possible |
| Boards / arenas | Arenas around the world | 10 boards with distinct art; 6 local cups | More boards need more art |
| Daily rewards | Free daily golden shot | Lucky Shot (24 h timing challenge), daily login streak | none |
| Chests | Victory chests | Chest after a win vs computer (Wooden, Silver, Golden by difficulty), coins, gems, rare coin set | Timers/slots deliberately not added |
| Currencies | Coins, gems | Coins and gems (gems are earned only, never sold) | Real-money purchases are not built and are not planned |
| Seasonal events | Yes (e.g. token hunts) | Date-driven events with a point track and milestone rewards (5 scheduled for 2026-2027) | Event art and special modes would need more work |
| Progression | Levels, profile | 50 levels, XP, missions, achievements, avatars, stats | none |
| Social / leaderboards | Friends, top players | Own-record screen only | **Needs a server** |
| Audio / animation | Polished | Original synthesized effects and music; coin, chest, level-up, confetti effects | Not studio level: recorded or composed assets would raise it a lot |
| Art | Studio artwork | All art is drawn by code (lit coins, wood grain, board decorations) | **Biggest remaining gap.** An artist's textures, 3D-style strikers and UI art cannot be matched by code alone |

## Honest summary
Gameplay systems, economy and offline progression are broadly at feature parity with the categories in the listing, except
**Disc Pool mode, striker upgrades and everything online**. The largest quality gap is production art and recorded/composed audio, which
needs an artist and a sound designer (or licensed packs). The game is structured so those assets can replace the generated ones.

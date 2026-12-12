# Phase 0 Report

## Pinned versions
| Item | Value | Status |
|---|---|---|
| Minecraft | 1.20.1 | fixed by spec |
| Forge | 47.4.0 | recommended build; existence confirmed on forums |
| Java | 17 | fixed by spec |
| Gradle (CI) | 8.8 | ForgeGradle 6.0.x compatible; confirm in CI |
| TACZ | 1.2.0 (Modrinth version `QGCbNkTy`) | ID taken from Modrinth URL; NOT yet resolved by CI |

## Phase 0 checklist
| Item | Implemented | Verified |
|---|---|---|
| Forge project builds | yes | pending CI |
| FL registered | yes | pending |
| TACZ loads (`FL_TACZ_LOADED` log) | yes | pending |
| Test screen (key K) | yes | pending in-game |
| Test HUD | yes | pending in-game |
| Test entity `/summon frontline:test_bot` | yes | pending in-game |
| Test packet (button on screen) | yes | pending in-game |
| Dedicated server startup | CI step | pending CI |

## Open investigation (TACZ API)
Not yet done, needs source/jar inspection after CI resolves the dependency:
- weapon / ammo info access, equip method, mod id (`tacz` assumed only for the log check)
- whether a non-player entity can fire TACZ weapons via supported interfaces

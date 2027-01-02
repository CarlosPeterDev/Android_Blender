# Phase A: research report (2026-12-29)

Sections 1-8 were written before the import; section 9 corrects them.
Nothing below was built or run. Claims come from reading source on GitHub and
from project web pages.

## 1. Summary
- The port already exists. Blender has an official `android` branch, and
  community forks publish installable APKs. Do not port from scratch.
- Full desktop parity is not available today. The biggest gaps found are GPU
  rendering in Cycles, platform-specific extensions and device coverage.
- This project's useful work: a reproducible CI build, verified parity testing,
  extension compatibility and MCP setup.

## 2. Existing work
| Source | What it is | Notes |
|---|---|---|
| github.com/blender/blender, branch `android` (2ca6aa7, 2026-11-30) | Official work in progress, PR #164188 | SDL window backend, Gradle project in `release/android`, minSdk 29, targetSdk 36, release APK still debug-signed and debuggable |
| github.com/simfeo/blender, tag `v5.3.0-android.20261130` (ee5957e) | Community port: official branch plus Blender 5.3.0 and device fixes | Publishes APKs; arm64, Android 12+, Vulkan |
| github.com/Wanderson-Magalhaes/blender_for_android (741f7f7) | Fork enabling more features, tuned for Galaxy S24 Ultra | Work in progress; has on-device render regression tests worth reusing |
| github.com/YEMENI-modder/kronos3D | Fork with two GitHub Actions workflows (native, APK) | Useful CI reference; workflow success not checked |

Official plan (code.blender.org, "Blender on Tablet: Path to Release",
2026-11-18): high-end tablets first, keyboard and mouse needed at first, touch
and compact UI later. Seen through search results only.

## 3. Proposed architecture
- **Base:** import the simfeo tag (stable 5.3.0, known to produce APKs). Track
  `blender/blender` `android` as `upstream` and merge it regularly. Keep our
  changes small and offer them upstream.
  - Alternative: official branch directly. Cleaner, but it is a moving
    development branch and lacks the community device fixes.
- **Dependencies:** Blender's prebuilt `lib/android_arm64` (Git LFS on
  projects.blender.org), cached in CI. Pin its commit.
- **Toolchain:** NDK r30 (required by the prebuilt libraries according to the
  fork's BUILDING.md), arm64-v8a, Vulkan only. There is no OpenGL fallback.
- **Build:** host code generators on the runner, then cross-compile
  `libblender.so`, then package.
- **Identity:** use our own application ID and name, not `org.blender.blender`
  with Blender branding.
- **Storage:** app-private home plus shared-storage access; SAF is preferable
  for Play distribution.
- **Signing:** debug key for development builds; release keystore from Actions
  Secrets, verified with `apksigner verify`.
- **Releases:** APK plus SHA-256, clearly marked development or stable. AAB
  later: Play has size limits that need checking first.

## 4. Extensions
- The official branch already handles a key restriction: Android cannot spawn
  the bundled Python, so extension commands run in a thread
  (`bl_extension_utils.py`). Downloads do the same (`downloader.py`).
- Inference, not tested: the platform string will resolve to `android-arm64`.
  Extensions that declare only Windows, macOS or Linux, or ship native wheels
  for those, will not install or load. Each needs Android wheels.
- Add-ons that launch external programs or use `multiprocessing` need changes.
- Google Play forbids downloading native code from outside Play. Extensions with
  native wheels are therefore a risk for a Play build; sideloaded builds are not
  subject to that policy. Python-only add-ons must still obey Play policies.

## 5. Official Blender Lab MCP
- Two parts: an add-on inside Blender listening on TCP (default
  `localhost:9876`, per secondary sources) and a separate `blender-mcp` server
  that the MCP client starts over stdio.
- The PyPI package named `blender-mcp` is a different, community project. Install
  the official one from projects.blender.org/lab/blender_mcp.
- Options, to be tested in this order:
  1. MCP server and client in Termux on the same device, connecting to the
     add-on over loopback. No Blender changes expected.
  2. Server on a PC, reaching the device with `adb forward tcp:9876 tcp:9876`.
  3. Server packaged with the app. Most work; only if 1 and 2 fall short.
- Do not expose the port on the network: the add-on executes Python and one
  third-party write-up reports it has no authentication.
- Open: official dependency list (the Python MCP SDK needs native
  `pydantic-core`; check it installs on Android), and the add-on source itself.

## 6. Risks and blockers
| Risk | Detail |
|---|---|
| Cycles GPU | No Cycles backend targets mobile GPUs; build flags to be confirmed |
| Other disabled features | OSL, Hydra, XR, NDOF; the fork's common config also lists KTX, Jolt, OpenTimelineIO as off in some configurations |
| GPU drivers | Mali and older Adreno need workarounds; known Grease Pencil bug on some Mali |
| Memory | Android can kill the app; the fork caps textures and shadow memory on low-RAM devices, which differs from desktop |
| Stale docs in the fork | `build_files/android/BUILDING.md` describes a native GHOST backend, release notes say SDL. Both code paths are in the tree. Confirm which one is built |
| CI limits | Very large native build; 6 h per GitHub-hosted job. Needs ccache and dependency caching |
| Licensing | GPL: publish matching source with every APK and track dependency licenses |

## 7. Plan
1. **Baseline build:** import the base, add a workflow that builds a signed
   development APK. Done when it installs and opens on a real device.
2. **Confirm the config:** record the CMake feature flags actually built.
3. **Smoke tests:** headless tests in CI where possible; device checklist for
   open/save, modeling, EEVEE, Cycles, Python, crash recovery.
4. **Extensions:** install, enable, update, remove; test a sample list.
5. **MCP:** option 1, with real scene operations.
6. **Parity gaps:** work through the matrix; upstream the fixes.
7. **Release:** release keystore, checksums, notes, AAB decision.

## 8. Not checked
- No build, no APK install, no device test.
- projects.blender.org was not reachable from the research shell, and several
  blender.org pages refuse automated reading. The MCP source and tracking issue
  #164191 were not read.
- Feature flags of the official branch.

## Sources
- https://github.com/blender/blender/tree/android
- https://github.com/simfeo/blender
- https://github.com/Wanderson-Magalhaes/blender_for_android
- https://github.com/YEMENI-modder/kronos3D
- https://blenderandroid.github.io/
- https://code.blender.org/2026/11/tablet-path-to-release/
- https://projects.blender.org/lab/blender_mcp
- https://support.google.com/googleplay/android-developer/answer/9888379

## 9. Update 2026-12-29: import and further findings

### Status
| Item | State |
|---|---|
| Source import with history | Done (see UPSTREAM.md) |
| Build workflow | Written, **not in the repository and never run** (awaiting approval) |
| APK built by this project | None |
| Device testing | None |

### Corrections to the sections above
- The fork's published APK (SHA-256 `0ab0d845...2748e1b`, matching its site) is
  built with the official CMake + Gradle path (`make android`) and contains
  SDL3. `build_files/android/README.md`, `BUILDING.md` and its feature files
  describe an older path. Feature flags read from them (section 6) are **not
  confirmed** for the shipped build.
- That APK has no bundled Python executable, so extension commands run in a
  thread. Add-ons that start `sys.executable` should be expected to fail.

### Found by inspecting that APK
- `OpenImageIO`'s Python module is an ARM64 binary named
  `*.cpython-313-darwin.so`; MaterialX and oslquery use the same suffix.
  Android's Python is not expected to import these names. The proposed workflow
  renames them. Not tested on a device.

### Test devices (published specifications, not tested)
| Device | SoC / GPU | RAM | Android |
|---|---|---|---|
| Lenovo Yoga Tab 11 YT-J706X | Helio G90T / Mali-G76 MC4 | 4 or 8 GB | 12 |
| Galaxy A23 4G (SM-A235) | Snapdragon 680 / Adreno 610 | 4-8 GB | 12 to 14 |
| Galaxy A23 5G (SM-A236) | Snapdragon 695 / Adreno 619 | 4-8 GB | 12 to 14 |

All are arm64 and meet the fork's Android 12 minimum. The Vulkan version and
required GPU features were not confirmed for any of them. None is in the fork's
tested list, and all are below the official "high-end tablet" target. Check with
a Vulkan capability viewer before claiming support.

### MCP: can the server run natively on Android?
- The server is Python, and the MCP Python SDK (2.4.1) needs `pydantic`, whose
  native `pydantic-core` 2.50.5 has no CPython 3.13 Android wheel on PyPI. The
  same is true for `cryptography`, `cffi` and `pyyaml`; `rpds-py` has one.
  The official server may pin other versions (its pyproject was not read).
- So a native runtime looks possible but needs those wheels cross-compiled
  (for example with cibuildwheel) and shipped with the app. Then either run the
  server in a thread over a network transport, if the official server offers
  one, or package an executable interpreter in the native library directory.
- Termux stays an optional compatibility route. Nothing here is tested.

### Extensions: likely blockers (from source, untested)
- Platform-restricted extensions and native wheels need `android-arm64` builds.
- No `multiprocessing`, no spawning of Python.
- Google Play restricts downloaded native code.

## 10. Update 2026-12-30: first successful build

- Run 52648838225, commit b2554f00, about 78 minutes: success.
- APK `blender-android-debug-signed-b2554f00.apk`, about 309 MB, SHA-256
  `ada4089b4699e725283c5d9ec45ff39b23832106db89adcc2f9d2f3787c24e4b`.
- `apksigner verify`: passed (v2 scheme), certificate `CN=Android Debug`.
- Package `io.github.carlospeterdev.blenderandroid`, version 5.3.0-release,
  minSdk 29, targetSdk 36. CI checks that `libblender.so` is present and that
  no `darwin.so` module remains.
- Fixed on the way: the NDK r30 beta was not found by `sdkmanager`; the
  workflow now falls back to Google's official NDK archive.
- The debug key is generated on each runner, so a later debug build cannot
  update an installed one. Uninstall first (this removes app data), or set the
  `ANDROID_KEYSTORE_*` secrets.
- Not tested: installation, launch, any editor or feature on any device.

## 11. Update 2026-12-31: emulator smoke test

Workflow on branch `test/emulator` (x86_64 Android 14 emulator, ARM translation).
**Blender's interface never appeared. No feature is tested by this.**

- Install and asset extraction: work.
- Unmodified APK: exits, `BLENDER_ANDROID_EXTRACT_DIR is not set`. Likely the
  translation layer not passing Java's `setenv` to native code; unconfirmed on ARM.
- Test-only build (branch `test/emulator-build`, adds a fallback path):
  - SwiftShader GPU: rejected (no geometry shaders), then SIGSEGV at address 0.
    That crash on the "no suitable GPU" path needs a look.
  - Lavapipe GPU: passes that check, logs `Create SDL system`, then black screen
    for 16 minutes with the app idle. Cause unknown.
- One run restarted the activity during launch and exited. Cause unknown.
## 12. First real-device result: Samsung Galaxy A23 (SM-A235F, Android 14)

Crash report: files extract (~39 s) and Blender's main starts. The Adreno 610 is then
rejected because it lacks timeline semaphores (the only missing feature reported), followed
by a null-pointer SIGSEGV on the unsupported-GPU path.

Fix on branch `test/adreno-timeline`: ship Khronos `VK_LAYER_KHRONOS_timeline_semaphore`
(Apache-2.0, pinned commit in the workflow) and enable it only when a driver lacks the
feature. Status: Implemented. Build run 53222297554 passed signature verification.
**Not tested on the device.** The null crash when no GPU qualifies is still open.

## 13. A23 second report and GPU support across devices

With the layer enabled, the A23 got further and then hit an assertion inside the layer: it copied
the `VkDeviceCreateInfo::pNext` chain and aborted on structures missing from its size list.
`build_files/android/vel_timeline_semaphore.patch` changes the flag in place instead. Reproduced
and verified on lavapipe (device creation, 200 timeline submits/waits). **Not tested on a phone.**

Minimum requirements of the APK: Android 10, arm64, Vulkan 1.1 with geometry shaders, fragment
stores and atomics, image cube arrays, draw-indirect first instance, buffer device address and
swapchain. Missing timeline semaphores are covered by the layer. Devices missing anything else
cannot run Blender; they now get a message naming the reason instead of a null-pointer crash.

## 14. Touch UI, first version

`TouchUi.java` draws large buttons over the viewport and `assets/touchui/bridge.py` runs them in
Blender. Touch mode uses a separate "Touch" workspace with one 3D viewport; "Classic UI" returns to
the desktop layout, and Search reaches every operator, so no desktop feature is removed. Screen
resolution is now full by default (was half under 6 GB RAM), with a low memory option in Menu.
Tested: the bridge's commands in desktop Blender 4.0.2 under Xvfb, not 5.3. Not tested on a phone.

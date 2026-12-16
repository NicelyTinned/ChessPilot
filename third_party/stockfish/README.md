# Stockfish third-party engine

ChessPilot CI builds the official Stockfish 19 release for Android `arm64-v8a` and `armeabi-v7a` (ARMv7 with NEON).

- Upstream project: https://github.com/official-stockfish/Stockfish
- Source tag: `sf_19`
- Upstream license: GNU General Public License version 3 (`Copying.txt` in upstream source)
- NNUE network: the `EvalFileDefaultName` declared by the pinned `sf_19` source; network files are distributed by the official Stockfish networks repository under CC0: https://github.com/official-stockfish/networks
- Upstream compile instructions: https://official-stockfish.github.io/docs/stockfish-wiki/Compiling-from-source.html
- UCI protocol reference: https://github.com/official-stockfish/Stockfish/wiki/UCI-Protocol-and-Stockfish-Commands

The CI build places executables at `app/src/main/jniLibs/arm64-v8a/libstockfish.so` (`ARCH=armv8`) and `app/src/main/jniLibs/armeabi-v7a/libstockfish.so` (`ARCH=armv7-neon`). The 32-bit build requires an ARMv7 CPU with NEON support. Android's package installer automatically selects the matching ABI and extracts that executable to `ApplicationInfo.nativeLibraryDir`; the app launches the same `libstockfish.so` filename on either architecture. The compatible NNUE data file is shared by both builds, copied to app-private storage and passed to Stockfish through its UCI `EvalFile` option. This avoids trying to execute a binary copied into a writable app-data directory, which Android 10+ restricts.

The project uses NDK r28.2, which produces 16 KB-aligned native binaries by default.

The matching source archive, network, GPLv3 license, arm64 checksum, arm32 checksum and NNUE checksum are uploaded by the `chesspilot-stockfish-gpl-source` workflow artifact. Preserve the corresponding source materials and license with any distribution containing Stockfish. This notice is not legal advice; check the GPLv3 obligations for the way the complete app is distributed.

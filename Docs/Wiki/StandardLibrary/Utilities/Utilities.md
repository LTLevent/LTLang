# StandardLibrary / Utilities

**This is a sub-section, not a separate module.** StandardLibrary's miscellaneous utility functions (`timestamp`, `nanoTime`, `sleep`, `deepCopy`, `hashCode`, `identityEquals`, `formatDurationMs`, `base64Encode`/`base64Decode`, `jsonEncode`/`jsonDecode`) are documented in section 7, "Utility Functions" — including the important warning that `sleep()` genuinely blocks the calling thread and is dangerous on the main server thread (prefer GlobalFunctions' `wait()`, which guards against exactly that). See StandardLibrary.

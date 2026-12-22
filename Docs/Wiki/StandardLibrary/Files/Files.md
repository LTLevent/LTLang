# StandardLibrary / Files

**This is a sub-section, not a separate module.** The script-directory-scoped file functions (`read`, `write`, `append`, `exists`, `delete`, `isDirectory`, `mkdirs`, `listFiles`, `readLines`) are part of StandardLibrary, fully documented there in section 6, "Script-Directory File Functions" — including the important note that these require `context.scriptDirectory` to be available and raise an error otherwise. See StandardLibrary, and ExecutionContext for why that requirement exists.

For the plugin-data-folder-scoped equivalent that's always available, see FileAPI instead.

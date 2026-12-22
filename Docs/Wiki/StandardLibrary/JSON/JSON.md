# StandardLibrary / JSON

**This is a sub-section, not a separate module.** StandardLibrary's own `jsonEncode`/`jsonDecode` functions are documented in section 8, including a full comparison against SerializationAPI's separate `toJSON`/`parseJSON` implementation (notably: `jsonDecode` correctly parses bare top-level scalars, while SerializationAPI's `parseJSON` does not). See StandardLibrary section 8, and SerializationAPI for the fuller JSON-text-manipulation functions (`jsonGet`, `jsonSet`, `jsonMerge`, `jsonPath`, etc.) that only exist on that page.

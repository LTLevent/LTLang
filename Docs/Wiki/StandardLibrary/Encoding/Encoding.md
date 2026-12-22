# StandardLibrary / Encoding

**This is a sub-section, not a separate module.** StandardLibrary's own `base64Encode`/`base64Decode` and `jsonEncode`/`jsonDecode` functions are documented in StandardLibrary sections 7-8 — including the important note that these are **separate implementations** from HashAPI's `Hash.base64Encode`/`Hash.base64Decode` and SerializationAPI's `toJSON`/`parseJSON`, with real behavioral differences (especially around bare-scalar JSON parsing). See StandardLibrary section 8 for the full comparison table, and HashAPI / SerializationAPI for the other implementations.

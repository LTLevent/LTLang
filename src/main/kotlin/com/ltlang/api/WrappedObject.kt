package com.ltlang.api

/**
 * Wraps a host object (e.g. a Bukkit Player) with an explicit LTLang
 * type name, so extensions can expose objects whose Java class cannot
 * be pattern-matched directly by a type resolver.
 */
class WrappedObject(val typeName: String, val handle: Any)

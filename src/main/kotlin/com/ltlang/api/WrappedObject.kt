package com.ltlang.api

class WrappedObject(val typeName: String, val handle: Any) {
    override fun toString(): String {
        val handleText = try {
            handle.toString()
        } catch (e: Exception) {
            "<unprintable>"
        }
        return if (handleText.isNotBlank() && handleText != "null") handleText else "<$typeName>"
    }

    override fun equals(other: Any?): Boolean =
        other is WrappedObject && other.typeName == typeName && other.handle == handle

    override fun hashCode(): Int = 31 * typeName.hashCode() + handle.hashCode()
}

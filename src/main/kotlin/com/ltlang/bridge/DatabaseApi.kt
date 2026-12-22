package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import java.sql.Statement

object DatabaseApi {

    private class DbHandle(var connection: Connection?)

    private var defaultHandle: DbHandle? = null

    fun register(plugin: LTLangPlugin) {
        registerGlobalFunctions(plugin)
        registerType(plugin)
    }

    private fun registerGlobalFunctions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("database") { _, _ -> WrappedObject("database", DbHandle(null)) }
    }

    private fun registerType(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("database")
            .method("connect") { _, instance, args ->
                val handle = instance as DbHandle
                val path = args.getOrNull(0)?.toString() ?: "database.db"
                val file = if (File(path).isAbsolute) File(path) else File(plugin.dataFolder, path)
                file.parentFile?.mkdirs()
                Class.forName("org.sqlite.JDBC")
                handle.connection = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
                if (defaultHandle == null) defaultHandle = handle
                null
            }
            .method("disconnect") { _, instance, _ ->
                (instance as DbHandle).connection?.close()
                instance.connection = null
                null
            }
            .method("execute") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val sql = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.execute() expects a query")
                conn.createStatement().use { stmt -> stmt.execute(sql) }
                null
            }
            .method("query") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val sql = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.query() expects a query")
                conn.createStatement().use { stmt -> resultSetToArray(stmt.executeQuery(sql)) }
            }
            .method("insert") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val table = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.insert() expects a table name")
                val data = args.getOrNull(1) as? LTMap ?: throw RuntimeError("database.insert() expects a map of column values")
                val columns = data.entries.keys.map { it.toString() }
                val placeholders = columns.joinToString(", ") { "?" }
                val sql = "INSERT INTO $table (${columns.joinToString(", ")}) VALUES ($placeholders)"
                conn.prepareStatement(sql).use { stmt ->
                    columns.forEachIndexed { i, col -> stmt.setObject(i + 1, data.entries[col]) }
                    stmt.executeUpdate()
                }
                null
            }
            .method("update") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val table = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.update() expects a table name")
                val data = args.getOrNull(1) as? LTMap ?: throw RuntimeError("database.update() expects a map of column values")
                val condition = args.getOrNull(2)?.toString() ?: "1=1"
                val columns = data.entries.keys.map { it.toString() }
                val setClause = columns.joinToString(", ") { "$it = ?" }
                val sql = "UPDATE $table SET $setClause WHERE $condition"
                conn.prepareStatement(sql).use { stmt ->
                    columns.forEachIndexed { i, col -> stmt.setObject(i + 1, data.entries[col]) }
                    stmt.executeUpdate().toLong()
                }
            }
            .method("delete") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val table = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.delete() expects a table name")
                val condition = args.getOrNull(1)?.toString() ?: "1=1"
                conn.createStatement().use { stmt -> stmt.executeUpdate("DELETE FROM $table WHERE $condition").toLong() }
            }
            .method("get") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val table = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.get() expects a table name")
                val condition = args.getOrNull(1)?.toString() ?: "1=1"
                conn.createStatement().use { stmt ->
                    val rows = resultSetToArray(stmt.executeQuery("SELECT * FROM $table WHERE $condition LIMIT 1"))
                    rows.items.firstOrNull()
                }
            }
            .method("createTable") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val name = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.createTable() expects a table name")
                val schema = args.getOrNull(1)?.toString() ?: throw RuntimeError("database.createTable() expects a schema string")
                conn.createStatement().use { stmt -> stmt.execute("CREATE TABLE IF NOT EXISTS $name ($schema)") }
                null
            }
            .method("dropTable") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val name = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.dropTable() expects a table name")
                conn.createStatement().use { stmt -> stmt.execute("DROP TABLE IF EXISTS $name") }
                null
            }
            .method("tableExists") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val name = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.tableExists() expects a table name")
                conn.createStatement().use { stmt ->
                    stmt.executeQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='${name.replace("'", "''")}'").use { rs -> rs.next() }
                }
            }
            .method("count") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val table = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.count() expects a table name")
                val condition = args.getOrNull(1)?.toString() ?: "1=1"
                conn.createStatement().use { stmt ->
                    stmt.executeQuery("SELECT COUNT(*) AS c FROM $table WHERE $condition").use { rs -> if (rs.next()) rs.getLong("c") else 0L }
                }
            }
            .method("isConnected") { _, instance, _ ->
                (instance as DbHandle).connection?.let { !it.isClosed } ?: false
            }
            .method("getTables") { _, instance, _ ->
                val conn = connection(instance as DbHandle)
                conn.createStatement().use { stmt ->
                    stmt.executeQuery("SELECT name FROM sqlite_master WHERE type='table'").use { rs ->
                        val names = mutableListOf<Any?>()
                        while (rs.next()) names.add(rs.getString("name"))
                        LTArray(names)
                    }
                }
            }
            .method("getColumns") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val table = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.getColumns() expects a table name")
                conn.createStatement().use { stmt ->
                    stmt.executeQuery("PRAGMA table_info($table)").use { rs ->
                        val names = mutableListOf<Any?>()
                        while (rs.next()) names.add(rs.getString("name"))
                        LTArray(names)
                    }
                }
            }
            .method("beginTransaction") { _, instance, _ ->
                connection(instance as DbHandle).autoCommit = false
                null
            }
            .method("commit") { _, instance, _ ->
                val conn = connection(instance as DbHandle)
                conn.commit()
                conn.autoCommit = true
                null
            }
            .method("rollback") { _, instance, _ ->
                val conn = connection(instance as DbHandle)
                conn.rollback()
                conn.autoCommit = true
                null
            }
            .method("upsert") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val table = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.upsert() expects a table name")
                val data = args.getOrNull(1) as? LTMap ?: throw RuntimeError("database.upsert() expects a map of column values")
                val conflictColumn = args.getOrNull(2)?.toString() ?: throw RuntimeError("database.upsert() expects a conflict column")
                val columns = data.entries.keys.map { it.toString() }
                val placeholders = columns.joinToString(", ") { "?" }
                val updateClause = columns.filter { it != conflictColumn }.joinToString(", ") { "$it = excluded.$it" }
                val sql = "INSERT INTO $table (${columns.joinToString(", ")}) VALUES ($placeholders) " +
                    "ON CONFLICT($conflictColumn) DO UPDATE SET $updateClause"
                conn.prepareStatement(sql).use { stmt ->
                    columns.forEachIndexed { i, col -> stmt.setObject(i + 1, data.entries[col]) }
                    stmt.executeUpdate()
                }
                null
            }
            .method("exists") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val table = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.exists() expects a table name")
                val condition = args.getOrNull(1)?.toString() ?: "1=1"
                conn.createStatement().use { stmt ->
                    stmt.executeQuery("SELECT 1 FROM $table WHERE $condition LIMIT 1").use { rs -> rs.next() }
                }
            }
            .method("queryOne") { _, instance, args ->
                val conn = connection(instance as DbHandle)
                val sql = args.getOrNull(0)?.toString() ?: throw RuntimeError("database.queryOne() expects a query")
                conn.createStatement().use { stmt ->
                    resultSetToArray(stmt.executeQuery(sql)).items.firstOrNull()
                }
            }
            .method("lastInsertId") { _, instance, _ ->
                val conn = connection(instance as DbHandle)
                conn.createStatement().use { stmt ->
                    stmt.executeQuery("SELECT last_insert_rowid() AS id").use { rs -> if (rs.next()) rs.getLong("id") else 0L }
                }
            }
        r.registerType(type)
    }

    private fun connection(handle: DbHandle): Connection =
        handle.connection ?: defaultHandle?.connection
        ?: throw RuntimeError("Database is not connected; call database.connect(path) first")

    private fun resultSetToArray(rs: ResultSet): LTArray {
        val results = mutableListOf<Any?>()
        val meta = rs.metaData
        val columnCount = meta.columnCount
        while (rs.next()) {
            val row = LTMap()
            for (i in 1..columnCount) {
                val value = rs.getObject(i)
                row.entries[meta.getColumnLabel(i)] = when (value) {
                    is Int -> value.toLong()
                    else -> value
                }
            }
            results.add(row)
        }
        return LTArray(results)
    }

    fun namespaceValue(): WrappedObject = WrappedObject("database", DbHandle(null))
}

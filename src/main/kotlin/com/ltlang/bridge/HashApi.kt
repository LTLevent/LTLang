package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.RuntimeError
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object HashApi {

    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val DEFAULT_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_LENGTH_BYTES = 16

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("hashapi")
            .method("sha256") { _, _, args -> digestHex("SHA-256", textArg(args, 0, "sha256")) }
            .method("sha512") { _, _, args -> digestHex("SHA-512", textArg(args, 0, "sha512")) }
            .method("md5") { _, _, args -> digestHex("MD5", textArg(args, 0, "md5")) }
            .method("generateSalt") { _, _, args ->
                val length = (args.getOrNull(0) as? Number)?.toInt() ?: SALT_LENGTH_BYTES
                bytesToHex(randomBytes(length))
            }
            .method("hashPassword") { _, _, args ->
                val password = textArg(args, 0, "hashPassword")
                val iterations = (args.getOrNull(1) as? Number)?.toInt() ?: DEFAULT_ITERATIONS
                hashPassword(password, iterations)
            }
            .method("verifyPassword") { _, _, args ->
                val password = textArg(args, 0, "verifyPassword")
                val encoded = args.getOrNull(1)?.toString() ?: throw RuntimeError("verifyPassword() expects an encoded hash")
                verifyPassword(password, encoded)
            }
            .method("equals") { _, _, args ->
                val a = args.getOrNull(0)?.toString() ?: ""
                val b = args.getOrNull(1)?.toString() ?: ""
                constantTimeEquals(a, b)
            }
            .method("sha1") { _, _, args -> digestHex("SHA-1", textArg(args, 0, "sha1")) }
            .method("sha384") { _, _, args -> digestHex("SHA-384", textArg(args, 0, "sha384")) }
            .method("sha3_256") { _, _, args -> digestHex("SHA3-256", textArg(args, 0, "sha3_256")) }
            .method("base64Encode") { _, _, args -> Base64.getEncoder().encodeToString(textArg(args, 0, "base64Encode").toByteArray(Charsets.UTF_8)) }
            .method("base64Decode") { _, _, args ->
                try { String(Base64.getDecoder().decode(textArg(args, 0, "base64Decode")), Charsets.UTF_8) }
                catch (_: IllegalArgumentException) { throw RuntimeError("base64Decode() received invalid Base64 data") }
            }
            .method("hmacSha256") { _, _, args ->
                val key = textArg(args, 0, "hmacSha256")
                val message = textArg(args, 1, "hmacSha256")
                hmac("HmacSHA256", key, message)
            }
            .method("sha256File") { _, _, args ->
                val path = textArg(args, 0, "sha256File")
                val file = java.io.File(path)
                if (!file.isFile) throw RuntimeError("sha256File(): file not found: $path")
                val digest = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { input ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                    }
                }
                bytesToHex(digest.digest())
            }
            .method("randomHex") { _, _, args ->
                val length = (args.getOrNull(0) as? Number)?.toInt() ?: 16
                bytesToHex(randomBytes(length))
            }
            .method("crc32") { _, _, args ->
                val text = textArg(args, 0, "crc32")
                val crc = java.util.zip.CRC32()
                crc.update(text.toByteArray(Charsets.UTF_8))
                java.lang.Long.toHexString(crc.value)
            }
            .method("hmacSha512") { _, _, args ->
                val key = textArg(args, 0, "hmacSha512")
                val message = textArg(args, 1, "hmacSha512")
                hmac("HmacSHA512", key, message)
            }
            .method("hmacMd5") { _, _, args ->
                val key = textArg(args, 0, "hmacMd5")
                val message = textArg(args, 1, "hmacMd5")
                hmac("HmacMD5", key, message)
            }
            .method("sha3_512") { _, _, args -> digestHex("SHA3-512", textArg(args, 0, "sha3_512")) }
            .method("randomInt") { _, _, args ->
                val min = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                val max = (args.getOrNull(1) as? Number)?.toInt() ?: Int.MAX_VALUE
                if (max <= min) throw RuntimeError("randomInt() expects max to be greater than min")
                (min + SecureRandom().nextInt(max - min)).toLong()
            }
            .method("randomUUID") { _, _, _ -> java.util.UUID.randomUUID().toString() }
            .method("hashFile") { _, _, args ->
                val path = textArg(args, 0, "hashFile")
                val algorithm = args.getOrNull(1)?.toString() ?: "SHA-256"
                val file = java.io.File(path)
                if (!file.isFile) throw RuntimeError("hashFile(): file not found: $path")
                val digest = MessageDigest.getInstance(algorithm)
                file.inputStream().use { input ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                    }
                }
                bytesToHex(digest.digest())
            }
            .method("base64UrlEncode") { _, _, args ->
                Base64.getUrlEncoder().withoutPadding().encodeToString(textArg(args, 0, "base64UrlEncode").toByteArray(Charsets.UTF_8))
            }
            .method("base64UrlDecode") { _, _, args ->
                try { String(Base64.getUrlDecoder().decode(textArg(args, 0, "base64UrlDecode")), Charsets.UTF_8) }
                catch (_: IllegalArgumentException) { throw RuntimeError("base64UrlDecode() received invalid Base64 data") }
            }
            .method("verifyChecksum") { _, _, args ->
                val text = textArg(args, 0, "verifyChecksum")
                val expected = args.getOrNull(1)?.toString() ?: throw RuntimeError("verifyChecksum() expects an expected hash")
                val algorithm = args.getOrNull(2)?.toString() ?: "SHA-256"
                constantTimeEquals(digestHex(algorithm, text), expected)
            }
        r.registerType(type)
    }

    fun namespaceValue(): WrappedObject = WrappedObject("hashapi", Unit)

    private fun textArg(args: List<Any?>, index: Int, functionName: String): String =
        args.getOrNull(index)?.toString() ?: throw RuntimeError("$functionName() expects a text argument")

    private fun digestHex(algorithm: String, text: String): String {
        val digest = MessageDigest.getInstance(algorithm)
        return bytesToHex(digest.digest(text.toByteArray(Charsets.UTF_8)))
    }

    private fun randomBytes(length: Int): ByteArray {
        val bytes = ByteArray(length)
        SecureRandom().nextBytes(bytes)
        return bytes
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val builder = StringBuilder(bytes.size * 2)
        for (b in bytes) builder.append(String.format("%02x", b))
        return builder.toString()
    }

    private fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
        return factory.generateSecret(spec).encoded
    }

    private fun hashPassword(password: String, iterations: Int): String {
        val salt = randomBytes(SALT_LENGTH_BYTES)
        val hash = pbkdf2(password, salt, iterations)
        val encoder = Base64.getEncoder()
        return "pbkdf2-sha256\$$iterations\$${encoder.encodeToString(salt)}\$${encoder.encodeToString(hash)}"
    }

    private fun verifyPassword(password: String, encoded: String): Boolean {
        val parts = encoded.split("$")
        if (parts.size != 4 || parts[0] != "pbkdf2-sha256") return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { decoder.decode(parts[3]) }.getOrNull() ?: return false
        val actual = pbkdf2(password, salt, iterations)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))

    private fun hmac(algorithm: String, key: String, message: String): String {
        val mac = javax.crypto.Mac.getInstance(algorithm)
        mac.init(javax.crypto.spec.SecretKeySpec(key.toByteArray(Charsets.UTF_8), algorithm))
        return bytesToHex(mac.doFinal(message.toByteArray(Charsets.UTF_8)))
    }
}

# HashAPI

The HashAPI gives LTLang scripts cryptographic hashing, password hashing (PBKDF2), HMAC, Base64 encoding, checksums, and secure random generation.

«Platform: Paper
API Type: Object Namespace (`hashapi`)
Source: `bridge/HashApi.kt` (object `HashApi`)»

Every function below is a method on the `hashapi` namespace object (however your script exposes it — check your namespace bindings; examples below call it `Hash`).

---

## 1. How It Works

```
var hash = Hash.sha256("hello world")
print(hash)

var stored = Hash.hashPassword("mypassword")
print(Hash.verifyPassword("mypassword", stored))   // true
```

All digest functions return lowercase hexadecimal strings. All functions operate on UTF-8 encoded text.

---

## 2. Simple Digests

### Hash.md5(text) / Hash.sha1(text) / Hash.sha256(text) / Hash.sha384(text) / Hash.sha512(text) / Hash.sha3_256(text) / Hash.sha3_512(text)

Each computes the named digest algorithm and returns it as a lowercase hex string.

```
print(Hash.sha256("data"))
print(Hash.md5("data"))
```

MD5 and SHA-1 are included for compatibility/checksumming purposes only — neither is suitable for security-sensitive hashing (use `hashPassword` for passwords, see below).

### Hash.crc32(text)

Computes a CRC32 checksum, returned as a hex string. Useful for quick integrity checks, not for security.

```
print(Hash.crc32("data"))
```

---

## 3. Password Hashing

These use PBKDF2 with HMAC-SHA256, which is an appropriate algorithm for storing passwords (unlike the plain digests above).

### Hash.hashPassword(password, iterations)

Hashes a password with a freshly generated random salt, returning a single self-contained string that encodes the algorithm, iteration count, salt, and hash together.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `password` | String | Yes | Password to hash. |
| `iterations` | Number | No | PBKDF2 iteration count. Defaults to `120000`. Higher is slower but more resistant to brute force. |

```
var encoded = Hash.hashPassword("correct horse battery staple")
print(encoded)
// e.g. "pbkdf2-sha256$120000$<base64 salt>$<base64 hash>"
```

Store the entire returned string — it contains everything needed to verify later, including its own salt and iteration count.

### Hash.verifyPassword(password, encoded)

Checks a password against a string previously produced by `hashPassword`. Uses a constant-time comparison internally to resist timing attacks.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `password` | String | Yes | Password to check. |
| `encoded` | String | Yes | The stored string from `hashPassword`. |

```
if Hash.verifyPassword(attempt, storedHash):
    player.sendMessage("Correct password.")
else:
    player.sendMessage("Incorrect password.")
```

Returns `false` (never raises an error) if `encoded` is malformed, uses an unrecognised format, or does not match.

---

## 4. HMAC

### Hash.hmacSha256(key, message) / Hash.hmacSha512(key, message) / Hash.hmacMd5(key, message)

Computes a keyed HMAC, returned as a lowercase hex string.

```
var signature = Hash.hmacSha256("secret-key", "message to sign")
```

Use HMAC when you need to verify that a message hasn't been tampered with **and** that it came from someone who knows the shared key — a plain digest alone doesn't prove either.

---

## 5. Base64

### Hash.base64Encode(text) / Hash.base64Decode(text)

Standard Base64 encoding/decoding (with padding).

```
var encoded = Hash.base64Encode("hello")
var decoded = Hash.base64Decode(encoded)
```

`base64Decode` raises an error on invalid Base64 input.

### Hash.base64UrlEncode(text) / Hash.base64UrlDecode(text)

URL-safe Base64 (uses `-`/`_` instead of `+`/`/`, no padding). Useful for embedding in URLs or file names.

```
var token = Hash.base64UrlEncode("some data")
```

`base64UrlDecode` raises an error on invalid input.

---

## 6. Comparison and Checksums

### Hash.equals(a, b)

Compares two strings using a constant-time comparison (resistant to timing attacks), rather than a normal `==` string comparison. Use this when comparing secrets (tokens, hashes) rather than the `==` operator.

```
if Hash.equals(providedToken, expectedToken):
    print("Token matches.")
```

### Hash.verifyChecksum(text, expected, algorithm)

Hashes `text` with the given algorithm and compares the result to `expected` using a constant-time comparison.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `text` | String | Yes | Text to hash. |
| `expected` | String | Yes | Expected hash (hex string). |
| `algorithm` | String | No | Digest algorithm name (any name `MessageDigest.getInstance` accepts, e.g. `"SHA-256"`, `"MD5"`). Defaults to `"SHA-256"`. |

```
if Hash.verifyChecksum(downloadedData, expectedHash, "SHA-256"):
    print("Checksum matches.")
```

An unrecognised algorithm name raises an error.

---

## 7. File Hashing

### Hash.sha256File(path) / Hash.hashFile(path, algorithm)

Hashes a file's contents directly from disk, streaming it in chunks (safe for large files).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `path` | String | Yes | File path. |
| `algorithm` | String | No (`hashFile` only) | Digest algorithm name. Defaults to `"SHA-256"`. |

```
print(Hash.sha256File("/path/to/file.zip"))
print(Hash.hashFile("/path/to/file.zip", "SHA-512"))
```

**Both raise an error if the file does not exist.**

---

## 8. Random Values

### Hash.generateSalt(length)

Generates cryptographically random bytes, returned as a hex string.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `length` | Number | No | Number of random bytes. Defaults to `16`. |

```
var salt = Hash.generateSalt(16)
```

### Hash.randomHex(length)

Same underlying generator as `generateSalt`, with a different default.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `length` | Number | No | Number of random bytes. Defaults to `16`. |

```
var token = Hash.randomHex(32)
```

### Hash.randomInt(min, max)

Returns a cryptographically random integer in `[min, max)` (exclusive of `max`).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `min` | Number | No | Inclusive lower bound. Defaults to `0`. |
| `max` | Number | No | Exclusive upper bound. Defaults to `Int.MAX_VALUE`. |

```
var roll = Hash.randomInt(1, 7)   // 1 to 6 inclusive
```

Raises an error if `max` is not greater than `min`.

### Hash.randomUUID()

Generates a random UUID string (identical to the global `uuid()`/`randomUUID()` functions in GeneralUtilAPI).

```
var id = Hash.randomUUID()
```

---

## 9. Complete Example: Simple Token Verification

```
var apiSecret = "my-shared-secret"

function verifyWebhook(payload, providedSignature):
    var expected = Hash.hmacSha256(apiSecret, payload)
    return Hash.equals(expected, providedSignature)
```

---

## 10. Jackpot Example: Account Password System

This example combines password hashing/verification, random tokens, checksums, and HMAC-signed session tokens into a simple login flow.

```
var accounts = {}
var activeSessions = {}

// ---------- registration ----------
function registerAccount(username, password):
    if accounts.has(username):
        return false

    accounts.set(username, Hash.hashPassword(password))
    return true

// ---------- login ----------
function attemptLogin(username, password):
    if not accounts.has(username):
        return null

    var stored = accounts.get(username)

    if not Hash.verifyPassword(password, stored):
        return null

    var sessionToken = Hash.randomHex(32)
    var signature = Hash.hmacSha256("server-secret-key", sessionToken + ":" + username)

    activeSessions.set(sessionToken, {"username": username, "signature": signature})
    return sessionToken

function validateSession(token):
    var session = activeSessions.get(token)

    if session == null:
        return null

    var expected = Hash.hmacSha256("server-secret-key", token + ":" + session.get("username"))

    if not Hash.equals(expected, session.get("signature")):
        return null

    return session.get("username")

// ---------- /register ----------
function registerCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /register <username> <password>")
        return false

    var username = command.getArgument(0)
    var password = command.getArgument(1)

    if registerAccount(username, password):
        sender.sendMessage("Account registered for " + username)
        return true

    sender.sendMessage("That username is already taken.")
    return false

registerSlashCommand("register", "Registers an account", "registerCommand")
addSlashCommandArgument("register", "username", "string")
addSlashCommandArgument("register", "password", "string")

// ---------- /login ----------
function loginCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /login <username> <password>")
        return false

    var username = command.getArgument(0)
    var password = command.getArgument(1)
    var token = attemptLogin(username, password)

    if token == null:
        sender.sendMessage("Invalid username or password.")
        return false

    sender.sendMessage("Logged in. Session token: " + token)
    return true

registerSlashCommand("login", "Logs into an account", "loginCommand")
addSlashCommandArgument("login", "username", "string")
addSlashCommandArgument("login", "password", "string")

// ---------- /whoami (session check) ----------
function whoamiCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /whoami <sessionToken>")
        return false

    var token = command.getArgument(0)
    var username = validateSession(token)

    if username == null:
        sender.sendMessage("Invalid or expired session.")
        return false

    sender.sendMessage("Logged in as: " + username)
    return true

registerSlashCommand("whoami", "Checks a session token", "whoamiCommand")
addSlashCommandArgument("whoami", "sessionToken", "string")

// ---------- download integrity example ----------
function verifyDownloadCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /verifydownload <path> <expectedHash>")
        return false

    var path = command.getArgument(0)
    var expected = command.getArgument(1)

    if Hash.verifyChecksum(fileRead(path), expected, "SHA-256"):
        sender.sendMessage("Checksum verified.")
        return true

    sender.sendMessage("Checksum mismatch!")
    return false

registerSlashCommand("verifydownload", "Verifies a file's checksum", "verifyDownloadCommand")
setSlashCommandPermission("verifydownload", "ltlang.admin")
```

Things to try:

```
/register alice hunter2
/login alice hunter2
/login alice wrongpassword
/whoami <token from login>
```

---

## 11. Important Notes and Limitations

- `accounts` and `activeSessions` in the jackpot example are plain in-memory maps and are **lost on server restart** — for real persistence, store `hashPassword`'s output string in a `database` or `config` handle instead of a bare variable.
- `hashPassword`'s returned format embeds the algorithm name, iteration count, and salt in the string itself — always store the whole string, never just a hash without its salt/iteration prefix.
- `equals` and `verifyChecksum` use constant-time comparison specifically to avoid leaking information through timing — always prefer them over `==` when comparing secrets, tokens, or signatures.
- `sha256File`/`hashFile` take a **raw filesystem path**, not a path resolved relative to the plugin's data folder the way FileAPI's functions are — these two functions are not sandboxed the same way, so be careful what paths you pass to them.
- MD5, SHA-1, and CRC32 are included for compatibility and checksumming, not for anything security-sensitive (password storage, signatures, tamper detection of adversarial data) — use `hashPassword`/HMAC/SHA-256 or stronger for those.
- `randomInt`'s `max` bound is exclusive, and the function raises an error if `max <= min`, rather than swapping them or returning a fixed value.

---

## 12. Namespace Reference: Hash (`hashapi`)

| Method | Description |
|---|---|
| `md5(text)` / `sha1(text)` / `sha256(text)` / `sha384(text)` / `sha512(text)` / `sha3_256(text)` / `sha3_512(text)` | Computes a digest, returned as hex. |
| `crc32(text)` | Computes a CRC32 checksum. |
| `hashPassword(password, iterations)` | Hashes a password with PBKDF2 and a random salt. |
| `verifyPassword(password, encoded)` | Verifies a password against a `hashPassword` result. |
| `hmacSha256(key, message)` / `hmacSha512(key, message)` / `hmacMd5(key, message)` | Computes a keyed HMAC. |
| `base64Encode(text)` / `base64Decode(text)` | Standard Base64 encode/decode. |
| `base64UrlEncode(text)` / `base64UrlDecode(text)` | URL-safe Base64 encode/decode. |
| `equals(a, b)` | Constant-time string comparison. |
| `verifyChecksum(text, expected, algorithm)` | Hashes and compares against an expected value. |
| `sha256File(path)` / `hashFile(path, algorithm)` | Hashes a file's contents from an unsandboxed path. |
| `generateSalt(length)` / `randomHex(length)` | Generates random bytes as hex. |
| `randomInt(min, max)` | Generates a random integer in `[min, max)`. |
| `randomUUID()` | Generates a random UUID string. |

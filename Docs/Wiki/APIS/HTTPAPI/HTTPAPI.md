# HTTPAPI

The HTTPAPI lets LTLang scripts make outbound HTTP requests: simple one-call GET/POST/etc., a fluent request builder for more control, async requests with callbacks, file download/upload, JSON parsing, URL encoding, and a `httpapi` namespace mirroring the simple functions.

«Platform: Paper
API Type: Global Functions + Object Types (`request`, `response`) + Namespace (`httpapi`)
Source: `bridge/HttpApi.kt` (object `HttpApi`)»

All HTTP calls made with the simple functions and `httpSend` are **synchronous** (they block the calling script until the request completes, with a default 10-second timeout) unless you use the `*Async` functions.

---

## 1. How It Works

```
var response = httpGet("https://api.example.com/status")

if httpIsSuccessful(response):
    var data = httpParseJSON(response)
    print(data.get("status"))
else:
    print("Request failed: " + httpGetStatus(response))
```

Every request function returns (or eventually produces, for async calls) a `response` object with a status code, headers, and a text body. Use `httpParseJSON` or `response.json()` to parse a JSON body into an LTLang map/array.

---

## 2. Simple Requests

### httpGet(url) / httpHead(url) / httpOptions(url)

Makes a GET/HEAD/OPTIONS request with no body. Returns a `response` object.

```
var response = httpGet("https://example.com/api/data")
```

### httpPost(url, data) / httpPut(url, data) / httpPatch(url, data) / httpDelete(url, data)

Makes a request with a body.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `url` | String | Yes | Target URL. |
| `data` | Map, Array, or any value | No | Request body. A map or array is serialized to JSON automatically; anything else is converted to a string as-is. |

```
httpPost("https://example.com/api/items", {"name": "Sword", "price": 50})
```

Default content type for all of these is `"application/json"`.

### httpRequest(method, url, options)

A general-purpose version of the above, with full control via an options map.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `method` | String | No | HTTP method. Defaults to `"GET"`. |
| `url` | String | Yes | Target URL. |
| `options` | Map | No | `headers` (a map of header name → value), `body` (request body), `contentType` (defaults to `"application/json"`). |

```
var response = httpRequest("PUT", "https://example.com/api/items/5", {
    "headers": {"Authorization": "Bearer token123"},
    "body": {"price": 60},
    "contentType": "application/json"
})
```

### httpGetJSON(url) / httpPostJSON(url, data)

Shortcuts that make the request and parse the response body as JSON in one call.

```
var data = httpGetJSON("https://api.example.com/users/1")
print(data.get("name"))
```

---

## 3. Reading a Response

### httpGetStatus(response) / response.getStatus() / response.status

Returns the HTTP status code as a number.

```
print(httpGetStatus(response))
```

### httpGetBody(response) / response.getBody() / response.body

Returns the raw response body as a string.

### httpIsSuccessful(response) / response.isSuccessful()

Returns whether the status code is in the 200-299 range.

```
if httpIsSuccessful(response):
    print("OK")
```

### httpGetHeaders(response) / response.getHeaders()

Returns all response headers as a map.

### httpGetHeader(response, name) / response.getHeader(name)

Returns one header's value, or `null` if absent.

```
print(httpGetHeader(response, "content-type"))
```

### httpParseJSON(response) / response.json()

Parses the response body as JSON into an LTLang map, array, or scalar. If the body isn't valid JSON, it is returned as a plain string instead of raising an error.

```
var data = httpParseJSON(response)
```

### httpParseText(response) / httpParseXML(response) / response.text()

All three simply return the raw body text. `httpParseXML` does **not** actually parse XML into a structure — it is identical to `httpParseText`, so use a separate XML-handling approach if you need structured XML data.

---

## 4. The Request Builder

For requests needing more control than the one-call functions (custom timeout per request, headers set individually, reuse of a configured request), build one step by step.

### httpCreateRequest(method, url)

Creates a reusable `request` object.

```
var req = httpCreateRequest("POST", "https://example.com/api/items")
```

### httpSetHeader(request, name, value) / request.setHeader(name, value)

Sets a single header. The global function form returns the request object back (so it can be chained in assignments), while the method form (`request.setHeader(...)`) returns nothing useful — use whichever fits your script's style.

```
httpSetHeader(req, "Authorization", "Bearer token123")
```

### httpSetHeaders(request, headers) / request.setHeaders(headers)

Sets multiple headers from a map at once (note: as a global function only — there is no `request.setHeaders` method, only `setHeader` singular on the object).

```
httpSetHeaders(req, {"Authorization": "Bearer token123", "X-Custom": "value"})
```

### httpSetBody(request, body) / request.setBody(body)

Sets the request body. A map or array is serialized to JSON automatically.

```
httpSetBody(req, {"name": "Sword", "price": 50})
```

### httpSetTimeout(request, millis) / request.setTimeout(millis)

Sets the connect/read timeout for this specific request, in milliseconds. Defaults to `10000` (10 seconds) if never set.

```
httpSetTimeout(req, 30000)
```

### httpSetContentType(request, contentType) / request.setContentType(contentType)

Sets the `Content-Type` for the body. Defaults to `"application/json"`.

```
httpSetContentType(req, "application/x-www-form-urlencoded")
```

### httpSend(request) / request.send()

Executes the built request. Returns a `response` object. Raises an error (wrapping the underlying network exception's message) on connection failure.

```
var response = httpSend(req)
print(httpGetStatus(response))
```

---

## 5. Async Requests

### httpGetAsync(url, callback) / httpPostAsync(url, data, callback)

Runs the request on a background thread, then calls your named script function with the `response` on the **main server thread** once it completes.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `url` | String | Yes | Target URL. |
| `data` | Map or value | No (`httpPostAsync` only) | Request body. |
| `callback` | String | Yes | Name of a script function to call with the response. |

```
function handleResponse(response):
    if httpIsSuccessful(response):
        print("Got: " + httpGetBody(response))

httpGetAsync("https://example.com/api/data", "handleResponse")
```

If the request fails entirely (network error, timeout), the callback is **not** called; instead, `on_http_error` fires with `error` (the failure message) and `url`. On success, `on_http_response` also fires (in addition to the callback) with `response` and `url` — useful for logging every async call in one place regardless of which function initiated it.

```
on_http_error(error, url):
    print("HTTP request to " + url + " failed: " + error)

on_http_response(response, url):
    print("HTTP request to " + url + " completed with status " + httpGetStatus(response))
```

---

## 6. File Transfer

### httpDownload(url, path)

Downloads a URL's response body directly to a file. Returns `true` if the response was successful (2xx), `false` otherwise (still writes whatever was received either way).

```
httpDownload("https://example.com/plugin.jar", "downloads/plugin.jar")
```

### httpUpload(url, path)

Uploads a file's raw bytes as the request body of a POST, with content type `application/octet-stream`. Raises an error if the file does not exist.

```
httpUpload("https://example.com/api/upload", "exports/data.json")
```

**Both `httpDownload` and `httpUpload` resolve relative paths against the plugin's data folder, but accept absolute paths as-is** — unlike FileAPI's functions, these do **not** block a path from escaping the data folder when given an absolute path.

---

## 7. URL Utilities

### httpUrlEncode(text) / httpUrlDecode(text)

Standard URL percent-encoding/decoding.

```
var encoded = httpUrlEncode("hello world & more")
```

### httpBuildQuery(params)

Builds a URL query string from a map, with keys and values percent-encoded and joined with `&`.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `params` | Map | Yes | Key-value pairs. |

```
var query = httpBuildQuery({"q": "search term", "page": 2})
var url = "https://example.com/search?" + query
```

### httpIsReachable(url)

Makes a HEAD request and returns whether it succeeded (2xx response), or `false` for any failure (including network errors) rather than raising an error.

```
if httpIsReachable("https://example.com"):
    print("Server is reachable.")
```

---

## 8. Complete Example: Webhook Notification

```
function sendWebhook(message):
    httpPost("https://discord.com/api/webhooks/your-webhook-url", {"content": message})

on_join(player, joinMessage):
    sendWebhook(player.getName() + " joined the server.")
```

---

## 9. Jackpot Example: External API Integration

This example combines the request builder, async requests with event logging, JSON parsing, and a file download command into a small weather-lookup and status-reporting system.

```
// ---------- weather lookup (synchronous, with the builder) ----------
function getWeather(city):
    var req = httpCreateRequest("GET", "https://api.example.com/weather")
    httpSetHeader(req, "Accept", "application/json")
    httpSetTimeout(req, 5000)

    var query = httpBuildQuery({"city": city, "units": "metric"})
    req = httpCreateRequest("GET", "https://api.example.com/weather?" + query)

    var response = httpSend(req)

    if not httpIsSuccessful(response):
        return null

    return httpParseJSON(response)

function weatherCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /weather <city>")
        return false

    var city = command.getFullText().replace("weather ", "")
    var data = getWeather(city)

    if data == null:
        sender.sendMessage("Could not fetch weather for " + city)
        return false

    sender.sendMessage("Weather in " + city + ": " + data.get("description"))
    sender.sendMessage("Temperature: " + data.get("temperature") + "°C")
    return true

registerSlashCommand("weather", "Looks up the weather for a city", "weatherCommand")

// ---------- async status check ----------
function statusCheckCallback(response):
    if httpIsSuccessful(response):
        var data = httpParseJSON(response)
        broadcast("§aExternal service status: " + data.get("status"))
    else:
        broadcast("§cExternal service returned status " + httpGetStatus(response))

function checkStatusCommand(sender, command):
    sender.sendMessage("Checking service status...")
    httpGetAsync("https://status.example.com/api/health", "statusCheckCallback")
    return true

registerSlashCommand("checkstatus", "Checks an external service's status asynchronously", "checkStatusCommand")
setSlashCommandPermission("checkstatus", "ltlang.admin")

// ---------- global async logging ----------
var httpCallCount = 0
var httpErrorCount = 0

on_http_response(response, url):
    httpCallCount = httpCallCount + 1
    print("[HTTP] " + url + " -> " + httpGetStatus(response))

on_http_error(error, url):
    httpErrorCount = httpErrorCount + 1
    print("[HTTP] " + url + " failed: " + error)

function httpStatsCommand(sender, command):
    sender.sendMessage("Async HTTP calls: " + httpCallCount + " (" + httpErrorCount + " failed)")

registerSlashCommand("httpstats", "Shows async HTTP call statistics", "httpStatsCommand")
setSlashCommandPermission("httpstats", "ltlang.admin")

// ---------- download a resource pack list ----------
function downloadResourcePackCommand(sender, command):
    var success = httpDownload("https://example.com/resourcepack.zip", "resourcepacks/latest.zip")

    if success:
        sender.sendMessage("Resource pack downloaded.")
    else:
        sender.sendMessage("Download failed.")

registerSlashCommand("downloadrp", "Downloads the latest resource pack", "downloadResourcePackCommand")
setSlashCommandPermission("downloadrp", "ltlang.admin")
```

Things to try:

```
/weather London
/checkstatus
/httpstats
/downloadrp
```

---

## 10. Important Notes and Limitations

- The simple functions and `httpSend` **block the calling script's thread** until the request finishes (default 10-second timeout, adjustable with `httpSetTimeout` for builder requests). Avoid calling them inside handlers for very frequent events (like `on_move`) — use the async functions there instead.
- `httpParseXML` does not actually parse XML — it returns the raw body text, identical to `httpParseText`. There is no structured XML parsing in this API.
- `httpParseJSON`/`response.json()` silently fall back to returning the raw text if the body isn't valid JSON, rather than raising an error — always check the shape of what you get back if the server might return non-JSON on error responses.
- `httpDownload` and `httpUpload` resolve relative paths against the plugin's data folder but **do not block an absolute path from escaping it** the way FileAPI does — be careful with user-supplied paths passed to these two functions.
- `httpIsReachable` swallows all errors (network failures, timeouts, non-2xx responses) into a single `false` — it never raises an error itself.
- Async callbacks run on the main server thread, so it is safe to touch players/entities/blocks inside them, same as any other event handler.
- `httpSetHeader`/`httpSetHeaders`/etc. as *global functions* return the request object (useful for chaining or reassignment); the equivalent *methods* on the `request` object itself (`request.setHeader(...)`) return nothing meaningful — prefer the global function forms if you want to keep using the return value.

---

## 11. Function Reference

| Function | Description |
|---|---|
| `httpGet(url)` / `httpHead(url)` / `httpOptions(url)` | Bodiless requests. |
| `httpPost(url, data)` / `httpPut(url, data)` / `httpPatch(url, data)` / `httpDelete(url, data)` | Requests with a body. |
| `httpRequest(method, url, options)` | General request with headers/body/content-type options. |
| `httpGetJSON(url)` / `httpPostJSON(url, data)` | Request + JSON parse shortcut. |
| `httpGetAsync(url, callback)` / `httpPostAsync(url, data, callback)` | Async request with a callback function. |
| `httpDownload(url, path)` | Downloads a response body to a file. |
| `httpUpload(url, path)` | Uploads a file's bytes as a POST body. |
| `httpCreateRequest(method, url)` | Creates a `request` builder object. |
| `httpSetHeader(request, name, value)` / `httpSetHeaders(request, headers)` | Sets request header(s). |
| `httpSetBody(request, body)` | Sets the request body. |
| `httpSetTimeout(request, millis)` | Sets the request's timeout. |
| `httpSetContentType(request, contentType)` | Sets the request's content type. |
| `httpSend(request)` | Executes a built request. |
| `httpGetStatus(response)` / `httpGetBody(response)` | Status code / raw body. |
| `httpGetHeaders(response)` / `httpGetHeader(response, name)` | Response headers. |
| `httpIsSuccessful(response)` | Whether status is 2xx. |
| `httpParseJSON(response)` / `httpParseText(response)` / `httpParseXML(response)` | Body parsing (XML is not actually parsed). |
| `httpUrlEncode(text)` / `httpUrlDecode(text)` | URL percent-encoding. |
| `httpBuildQuery(params)` | Builds a query string from a map. |
| `httpIsReachable(url)` | HEAD request reachability check. |

## 12. Object Reference: request

| Method | Description |
|---|---|
| `setHeader(name, value)` | Sets a single header. |
| `setBody(body)` | Sets the request body. |
| `setTimeout(millis)` | Sets the request timeout. |
| `setContentType(contentType)` | Sets the content type. |
| `send()` | Executes the request, returns a `response`. |

## 13. Object Reference: response

| Property / Method | Description |
|---|---|
| `status` / `getStatus()` | HTTP status code. |
| `body` / `getBody()` / `text()` | Raw response body. |
| `getHeaders()` / `getHeader(name)` | Response headers. |
| `isSuccessful()` | Whether status is 2xx. |
| `json()` | Parses the body as JSON (falls back to raw text). |

## 14. Event Reference

| Event | Parameters | Trigger |
|---|---|---|
| `on_http_response` | `response`, `url` | An async request completes successfully. |
| `on_http_error` | `error`, `url` | An async request fails. |
